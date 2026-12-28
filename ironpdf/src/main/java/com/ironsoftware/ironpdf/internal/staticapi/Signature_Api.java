package com.ironsoftware.ironpdf.internal.staticapi;

import com.google.protobuf.ByteString;
import com.google.protobuf.Timestamp;
import com.ironsoftware.ironpdf.internal.proto.*;
import com.ironsoftware.ironpdf.signature.Signature;
import com.ironsoftware.ironpdf.signature.SignaturePermissions;
import com.ironsoftware.ironpdf.signature.VerifiedSignature;
import io.grpc.Metadata;
import io.grpc.stub.MetadataUtils;
import io.grpc.stub.StreamObserver;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Signature_Api {

    /**
     * Request header that asks IronPdfEngine to also detect incremental tampering. The request message has no field
     * for it. Must match {@code EngineRequestHeaders.DetectIncrementalTampering} on the C# side.
     */
    static final Metadata.Key<String> DETECT_INCREMENTAL_TAMPERING_KEY =
            Metadata.Key.of("ironpdf-detect-incremental-tampering", Metadata.ASCII_STRING_MARSHALLER);

    public static List<VerifiedSignature> getVerifiedSignatures(InternalPdfDocument internalPdfDocument) {
        return getVerifiedSignatures(internalPdfDocument, false);
    }

    public static List<VerifiedSignature> getVerifiedSignatures(InternalPdfDocument internalPdfDocument,
                                                                boolean detectIncrementalTampering) {
        RpcClient client = Access.ensureConnection();

        byte[] documentBytes = PdfDocument_Api.getBytes(internalPdfDocument, false);

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<PdfiumGetVerifySignatureResultP> resultChunks = new ArrayList<>();

        PdfiumGetVerifiedSignatureRequestStreamP.InfoP.Builder infoP = PdfiumGetVerifiedSignatureRequestStreamP.InfoP.newBuilder();
        infoP.setDocument(internalPdfDocument.remoteDocument);
        IronPdfServiceGrpc.IronPdfServiceStub stub = client.GetStub("getVerifiedSignatures");
        if (detectIncrementalTampering) {
            Access.warnIfBefore2027_1("detectIncrementalTampering", "changes made after signing may not be reported");
            Metadata headers = new Metadata();
            headers.put(DETECT_INCREMENTAL_TAMPERING_KEY, "true");
            stub = stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers));
        }
        StreamObserver<PdfiumGetVerifiedSignatureRequestStreamP> requestStream = stub.pdfiumSignatureGetVerifiedSignature(new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        requestStream.onNext(PdfiumGetVerifiedSignatureRequestStreamP.newBuilder().setInfo(infoP).build());

        for (Iterator<byte[]> it = Utils_Util.chunk(documentBytes); it.hasNext(); ) {
            requestStream.onNext(PdfiumGetVerifiedSignatureRequestStreamP.newBuilder()
                    .setDataChunk(ByteString.copyFrom(it.next())).build());
        }

        requestStream.onCompleted();

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        if (resultChunks.size() == 0) {
            throw new RuntimeException("No response from IronPdf.");
        }

        PdfiumGetVerifySignatureResultP res = resultChunks.stream().findFirst().get();

        // Without this check, a failed verification looks like a document without signatures, which counts as valid.
        if (res.getResultOrExceptionCase() == PdfiumGetVerifySignatureResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }

        return Signature_Converter.fromProto(res);
    }

    /**
     * Returns the number of signature fields already present in the document (including signature
     * placeholders and signatures from a previously signed PDF loaded via fromFile).
     */
    public static int getSignatureCount(InternalPdfDocument internalPdfDocument) {
        RpcClient client = Access.ensureConnection();

        PdfiumGetSignatureCountRequestP.Builder req = PdfiumGetSignatureCountRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);

        PdfiumGetSignatureCountResultP res = client.GetBlockingStub("getSignatureCount")
                .pdfiumSignatureGetSignatureCount(req.build());

        if (res.getResultOrExceptionCase() == PdfiumGetSignatureCountResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }

        return res.getResult();
    }

    public static int signPdfWithSignatureFile(InternalPdfDocument internalPdfDocument, Signature signature, SignaturePermissions permissions, Instant signingInstant) {
        RpcClient client = Access.ensureConnection();

        PdfiumSignRequestStreamP.InfoP.Builder info = PdfiumSignRequestStreamP.InfoP.newBuilder();
        info.setDocument(internalPdfDocument.remoteDocument);

        // The signature field requires a non-empty internal name; the engine writes it as the
        // AcroForm field name (/T entry). Without it the field name is "" and Adobe/Foxit do not
        // recognize the signature (only Edge does).
        int existingSignatureCount = getSignatureCount(internalPdfDocument);
        info.setInternalName("Signature" + (existingSignatureCount + 1));

        if (signature.getSigningContact() != null) {
            info.setSigningContact(signature.getSigningContact());
        }

        if (signature.getPassword() != null) {
            info.setPassword(signature.getPassword());
        }

        if (signature.getSigningLocation() != null) {
            info.setSigningLocation(signature.getSigningLocation());
        }

        if (signature.getSigningReason() != null) {
            info.setSigningReason(signature.getSigningReason());
        }

        // Write the resolved signing instant (supplied by the caller, defaulting to now) into /M, so
        // it matches the CMS signingTime that getBytes writes later from the same instant.
        info.setSignatureDate(Timestamp.newBuilder().setSeconds(signingInstant.getEpochSecond())
                .setNanos(signingInstant.getNano()));

        // Forward the signature digest (and timestamp imprint) algorithm so engine/Docker mode
        // honours them instead of falling back to the engine's defaults.
        info.setSignatureHashAlgorithm(signature.getSignatureHashAlgorithm().getValue());
        info.setTimestampHashAlgorithm(signature.getTimestampHashAlgorithm().getValue());

        // Sign into an existing named field. Whitespace-only is normalized to unset (append a new
        // field), matching the .NET client, rather than being sent as an unknown field name.
        String signatureFieldName = signature.getSignatureFieldName();
        if (signatureFieldName != null && !signatureFieldName.trim().isEmpty()) {
            info.setSignatureFieldName(signatureFieldName);
        }

        info.setSignaturePermission(Signature_Converter.toProto(permissions));

        // A pre-placed named field supplies its own page and rectangle, so placement is only sent when
        // appending a new field (a rectangle can be set without an image, so gate on the field name too).
        boolean signIntoExistingField = signature.getSignatureFieldName() != null
                && !signature.getSignatureFieldName().trim().isEmpty();
        if(signature.getSignatureImageRectangle() != null && !signIntoExistingField){
            info.setSignatureImageW(signature.getSignatureImageRectangle().width);
            info.setSignatureImageH(signature.getSignatureImageRectangle().height);
            info.setSignatureImageX(signature.getSignatureImageRectangle().x);
            info.setSignatureImageY(signature.getSignatureImageRectangle().y);
        }

        if (signature.getTimeStampUrl() != null) {
            info.setTimeStampUrl(signature.getTimeStampUrl());
        }
        String[] timeStampCredentials = Signature_Converter.timeStampCredentials(signature);
        if (timeStampCredentials != null) {
            info.setTimeStampUsername(timeStampCredentials[0]);
            info.setTimeStampPassword(timeStampCredentials[1]);
            // The engine calls the timestamp server, so repeat its plain-HTTP warning in this process too.
            Signature_Converter.warnIfTimeStampCredentialsInsecure(signature.getTimeStampUrl());
        }

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<PdfiumSignResultP> resultChunks = new ArrayList<>();
        io.grpc.stub.StreamObserver<PdfiumSignRequestStreamP> requestStream =
                client.GetStub("signPdfWithSignatureFile").pdfiumSignatureSign(
                        new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        PdfiumSignRequestStreamP.Builder infoMsg =
                PdfiumSignRequestStreamP.newBuilder();
        infoMsg.setInfo(info);
        requestStream.onNext(infoMsg.build());

        for (Iterator<byte[]> it = Utils_Util.chunk(signature.getCertificateRawData()); it.hasNext(); ) {
            byte[] bytes = it.next();
            PdfiumSignRequestStreamP.Builder msg = PdfiumSignRequestStreamP.newBuilder();
            msg.setCertificateFileBytesChunk(ByteString.copyFrom(bytes));
            requestStream.onNext(msg.build());
        }

        if(signature.getSignatureImage() != null){
            for (Iterator<byte[]> it = Utils_Util.chunk(signature.getSignatureImage()); it.hasNext(); ) {
                byte[] bytes = it.next();
                PdfiumSignRequestStreamP.Builder msg = PdfiumSignRequestStreamP.newBuilder();
                msg.setSignatureImageChunk(ByteString.copyFrom(bytes));
                requestStream.onNext(msg.build());
            }
        }

        requestStream.onCompleted();

        Utils_Util.waitAndCheck(finishLatch, resultChunks);



        if (resultChunks.size() == 0) {
            throw new RuntimeException("No response from IronPdf.");
        }
        PdfiumSignResultP res = resultChunks.stream().findFirst().get();

        if (res.getResultOrExceptionCase() == PdfiumSignResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        return res.getResult();
    }

    public static boolean verifyPdfSignatures(InternalPdfDocument internalPdfDocument){
        return verifyPdfSignatures(internalPdfDocument, false);
    }

    public static boolean verifyPdfSignatures(InternalPdfDocument internalPdfDocument, boolean detectIncrementalTampering){
        List<VerifiedSignature> sig = getVerifiedSignatures(internalPdfDocument, detectIncrementalTampering);
        boolean result = sig.stream().allMatch(VerifiedSignature::isValid);
        return result;
    }

    public static void removeSignature(InternalPdfDocument internalPdfDocument){
        RpcClient client = Access.ensureConnection();

        PdfiumRemoveSignaturesRequestP.Builder req = PdfiumRemoveSignaturesRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<EmptyResultP> resultChunks = new ArrayList<>();

        client.GetStub("removeSignature").pdfiumSignatureRemoveSignatures(req.build(), new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        if (resultChunks.size() == 0) {
            throw new RuntimeException("No response from IronPdf.");
        }

        EmptyResultP res = resultChunks.stream().findFirst().get();

        Utils_Util.handleEmptyResultChunks(resultChunks);
    }

}
