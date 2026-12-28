package com.ironsoftware.ironpdf.internal.staticapi;


import com.google.protobuf.ByteString;
import com.ironsoftware.ironpdf.NaturalLanguages;
import com.ironsoftware.ironpdf.PdfDocument;
import com.ironsoftware.ironpdf.edit.ChangeTrackingModes;
import com.ironsoftware.ironpdf.internal.proto.*;
import com.ironsoftware.ironpdf.signature.Signature;
import com.ironsoftware.ironpdf.standard.PdfAVersions;
import com.ironsoftware.ironpdf.standard.PdfUAVersions;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The type Pdf document api.
 */
public final class PdfDocument_Api {
    /**
     * The Logger.
     */
    static final Logger logger = LoggerFactory.getLogger(PdfDocument.class);

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath The PDF file path.
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException Exception thrown if it can not be opened.
     */
    public static InternalPdfDocument fromFile(String pdfFilePath) throws IOException {
        return fromFile(pdfFilePath, null, null, ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }


    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath The PDF file path.
     * @param password    Optional user password if the PDF document is encrypted.
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException Exception thrown if it can not be opened.
     */
    public static InternalPdfDocument fromFile(String pdfFilePath, String password)
            throws IOException {
        return fromFile(pdfFilePath, password, null, ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath   The PDF file path.
     * @param password      Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing,                      modifying restrictions etc..)
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException Exception thrown if it can not be opened.
     */
    public static InternalPdfDocument fromFile(String pdfFilePath, String password,
                                               String ownerPassword, ChangeTrackingModes trackChanges) throws IOException {
        if (Utils_StringHelper.isNullOrWhiteSpace(pdfFilePath)) {
            throw new IllegalArgumentException("Value 'pdfFilePath' cannot be null or empty.");
        }

        String absoluteFilePath = (new File(pdfFilePath)).getAbsolutePath();
        if (!(new File(absoluteFilePath)).isFile()) {
            throw new IOException(
                    String.format("%1$s is not a valid PDF file path. That file does not exist.",
                            absoluteFilePath));
        }

        byte[] pdfData = Files.readAllBytes(Paths.get(pdfFilePath));
        if (pdfData.length == 0) {
            throw new IOException(String.format(
                    "PdfData Stream is null or empty.  Can not create a PDF document from invalid data. %1$s",
                    pdfFilePath));
        }

        return fromBytes(pdfData, password, ownerPassword, trackChanges);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFileBytes  The PDF file data as byte array.
     * @param userPassword  Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing,                      modifying restrictions etc..)
     * @return the internal pdf document
     */
    public static InternalPdfDocument fromBytes(byte[] pdfFileBytes, String userPassword,
                                                String ownerPassword, ChangeTrackingModes trackChanges) {
        RpcClient client = Access.ensureConnection();
        logger.info("open PDF");
        //for checking that the response stream is finished
        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();

        ArrayList<PdfDocumentResultP> resultChunks = new ArrayList<>();

        io.grpc.stub.StreamObserver<PdfiumPdfDocumentConstructorStreamP> requestStream =
                client.GetStub("fromBytes").pdfiumFromBytes(
                        new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        // sending request
        PdfiumPdfDocumentConstructorStreamP.Builder pdfDocumentConstructor_info = PdfiumPdfDocumentConstructorStreamP.newBuilder();

        PdfiumPdfDocumentConstructorStreamP.InfoP.Builder info = PdfiumPdfDocumentConstructorStreamP.InfoP.newBuilder();

        if (!Utils_StringHelper.isNullOrWhiteSpace(userPassword) || !Utils_StringHelper.isNullOrWhiteSpace(ownerPassword)) {

            info.setUserPassword(!Utils_StringHelper.isNullOrWhiteSpace(userPassword) ? userPassword : "");

            info.setOwnerPassword(!Utils_StringHelper.isNullOrWhiteSpace(ownerPassword) ? ownerPassword : "");
        }
        info.setTrackChanges(trackChanges.ordinal());
        pdfDocumentConstructor_info.setInfo(info);
        requestStream.onNext(pdfDocumentConstructor_info.build());

        for (Iterator<byte[]> it = Utils_Util.chunk(pdfFileBytes); it.hasNext(); ) {
            byte[] bytes = it.next();
            PdfiumPdfDocumentConstructorStreamP.Builder pdfDocumentConstructor_data = PdfiumPdfDocumentConstructorStreamP.newBuilder();

            pdfDocumentConstructor_data.setPdfBytesChunk(ByteString.copyFrom(bytes));
            requestStream.onNext(pdfDocumentConstructor_data.build());
        }

        //finish sending
        requestStream.onCompleted();

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        InternalPdfDocument doc = Utils_Util.handlePdfDocumentChunks(resultChunks);
        doc.userPassword = userPassword;
        doc.ownerPassword = ownerPassword;
        return doc;
    }

    /**
     * Save as.
     *
     * @param internalPdfDocument the internal pdf document
     * @param filePath            the file path
     * @throws IOException the io exception
     */
    public static void saveAs(InternalPdfDocument internalPdfDocument, String filePath) throws IOException {
        byte[] data = PdfDocument_Api.getBytes(internalPdfDocument, false);
        saveAs(data, filePath);
    }

    /**
     * Save as.
     * Saves current changes as a revision and returns the revised the document, optionally also saving the document to disk
     *
     * @param internalPdfDocument the internal pdf document
     * @param filePath            the file path
     * @throws IOException the io exception
     */
    public static void saveAsRevision(InternalPdfDocument internalPdfDocument, String filePath) throws IOException {
        byte[] data = PdfDocument_Api.getBytes(internalPdfDocument, true);
        saveAs(data, filePath);
    }

    /**
     * Gets the binary data for the full PDF file as a byte array.
     *
     * @param internalPdfDocument the internal pdf document
     * @param isIncremental       isIncremental
     * @return the pdf byte array
     */
    public static byte[] getBytes(InternalPdfDocument internalPdfDocument, boolean isIncremental) {
        RpcClient client = Access.ensureConnection();

        //for checking that the response stream is finished
        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();

        List<BytesResultStreamP> resultChunks = new ArrayList<>();

        PdfiumGetBinaryDataRequestStreamP.InfoP.Builder infoP = PdfiumGetBinaryDataRequestStreamP.InfoP.newBuilder();
        infoP.setDocument(internalPdfDocument.remoteDocument);
        infoP.setIsIncremental(isIncremental);

        StreamObserver<PdfiumGetBinaryDataRequestStreamP> requestStream = client.GetStub("getBytes").pdfiumGetBinaryData(
                new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks)
        );

        requestStream.onNext(PdfiumGetBinaryDataRequestStreamP.newBuilder().setInfo(infoP).build());
        PdfiumPdfSignatureCollectionP.Builder collectionP = PdfiumPdfSignatureCollectionP.newBuilder();

        // sigObjIndex != Signature.InternalIndex. Each element pairs the signature with the signing
        // instant resolved when its placeholder was reserved, so the two cannot drift out of alignment.
        List<AppliedSignature> appliedSignatures = internalPdfDocument.getAppliedSignatures();
        for (int sigObjIndex = 0; sigObjIndex < appliedSignatures.size(); sigObjIndex++) {
            AppliedSignature applied = appliedSignatures.get(sigObjIndex);
            Signature sigObj = applied.signature;

            for (Iterator<byte[]> it = Utils_Util.chunk(sigObj.getCertificateRawData()); it.hasNext(); ) {
                byte[] chunk = it.next();
                PdfiumGetBinaryDataRequestStreamP.Builder msg = PdfiumGetBinaryDataRequestStreamP.newBuilder();
                msg.setRawSignaturesChunk(PdfiumRawSignatureChunkWithIndexP.newBuilder()
                        .setRawSignatureChunk(ByteString.copyFrom(chunk))
                        .setSignatureIndex(sigObjIndex).build());
                requestStream.onNext(msg.build());
            }

            // Signing instant re-sent so the CMS signingTime matches the /M written at sign time.
            PdfiumPdfSignatureP signatureP = Signature_Converter.toProto(sigObj, applied.signingInstant);
            collectionP.addSignature(signatureP);
        }

        requestStream.onNext(PdfiumGetBinaryDataRequestStreamP.newBuilder().setSignatures(collectionP).build());

        requestStream.onCompleted();

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        return Utils_Util.handleByteChunks(resultChunks);
    }

    /**
     * Gets the binary data for the full PDF file as a byte array.
     *
     * @param internalPdfDocument the internal pdf document
     * @param index               revision index
     * @return the internal pdf document
     */
    public static byte[] getRevision(InternalPdfDocument internalPdfDocument, int index) {
        RpcClient client = Access.ensureConnection();

        //for checking that the response stream is finished
        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();

        ArrayList<BytesResultStreamP> resultChunks = new ArrayList<>();

        PdfiumGetRevisionRequestP.Builder req = PdfiumGetRevisionRequestP.newBuilder();
        req.setIndex(index);
        req.setDocument(internalPdfDocument.remoteDocument);

        client.GetStub("getRevision").pdfiumGetRevision(req.build(),
                //response handler
                new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks)
        );

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        return Utils_Util.handleByteChunks(resultChunks);
    }

    /**
     * Save as.
     *
     * @param pdfData  the pdf data
     * @param filePath the file path
     * @throws IOException the io exception
     */
    public static void saveAs(byte[] pdfData, String filePath) throws IOException {
        logger.info("save PDF to file: " + filePath);
        File file = new File(filePath);
        if (!file.exists()) {
            File parent = file.getParentFile();
            if (parent != null) {
                Files.createDirectories(parent.toPath());
            }
        }
        try (FileOutputStream stream = new FileOutputStream(filePath)) {
            stream.write(pdfData);
        }
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFileBytes The PDF file data as byte array.
     * @param userPassword Optional user password if the PDF document is encrypted.
     * @return the internal pdf document
     */
    public static InternalPdfDocument fromBytes(byte[] pdfFileBytes, String userPassword) {
        return fromBytes(pdfFileBytes, userPassword, null, ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFileBytes The PDF file data as byte array.
     * @return the internal pdf document
     */
    public static InternalPdfDocument fromBytes(byte[] pdfFileBytes) {
        return fromBytes(pdfFileBytes, null, null, ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    public static InternalPdfDocument toPdfA(InternalPdfDocument internalPdfDocument, byte[] customICCFileBytes, PdfAVersions pdfAVersion) {
        RpcClient client = Access.ensureConnection();

        //for checking that the response stream is finished
        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();

        ArrayList<PdfDocumentResultP> resultChunks = new ArrayList<>();

        int pdfaVersionValue = 0;
        switch (pdfAVersion){
            case PdfA1b:
                pdfaVersionValue = 1;
                break;
            case PdfA2b:
                pdfaVersionValue = 2;
                break;
            case PdfA3b:
                pdfaVersionValue = 3;
                break;
            case PdfA1a:
                pdfaVersionValue = 5;
                break;
            case PdfA2a:
                pdfaVersionValue = 6;
                break;
            case PdfA3a:
                pdfaVersionValue = 7;
                break;
            case PdfA4:
                pdfaVersionValue = 8;
                break;
            case PdfA4e:
                pdfaVersionValue = 9;
                break;
            case PdfA4f:
                pdfaVersionValue = 10;
                break;
            default:
                throw new IllegalArgumentException("Unsupported PDF/A version: " + pdfAVersion);
        }

        PdfiumConvertToPdfARequestStreamP.InfoP.Builder infoP = PdfiumConvertToPdfARequestStreamP.InfoP.newBuilder();
        infoP.setDocument(internalPdfDocument.remoteDocument);
        infoP.setPdfaVersion(pdfaVersionValue);
        
        PdfiumConvertToPdfARequestStreamP.Builder req = PdfiumConvertToPdfARequestStreamP.newBuilder();
        req.setInfo(infoP);

        StreamObserver<PdfiumConvertToPdfARequestStreamP> requestStream = client.GetStub("toPdfA").pdfiumConvertToPdfA(
            //response handler
            new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks)
        );

        requestStream.onNext(req.build());

        for (Iterator<byte[]> it = Utils_Util.chunk(customICCFileBytes); it.hasNext(); ) {
            byte[] bytes = it.next();
            PdfiumConvertToPdfARequestStreamP.Builder pdfDocumentConstructor_data = PdfiumConvertToPdfARequestStreamP.newBuilder();

            pdfDocumentConstructor_data.setIccBytesChunk(ByteString.copyFrom(bytes));
            requestStream.onNext(pdfDocumentConstructor_data.build());
        }

        requestStream.onCompleted();

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        PdfDocumentResultP result = resultChunks.get(0);
        if (result.getResultOrExceptionCase() == PdfDocumentResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(result.getException());
        }
        // The engine converts in place and returns the same document id. Do not make a second InternalPdfDocument for
        // it: the finalizer of the dropped object would close the document, and the signatures would be on the old one.
        return internalPdfDocument;
    }

    public static InternalPdfDocument toPdfUA(InternalPdfDocument internalPdfDocument, int naturalLanguages) {
        return toPdfUA(internalPdfDocument, naturalLanguages, PdfUAVersions.PdfUA1);
    }

    public static InternalPdfDocument toPdfUA(InternalPdfDocument internalPdfDocument, int naturalLanguages, PdfUAVersions pdfUaVersion) {
        RpcClient client = Access.ensureConnection();

        PdfiumConvertToPdfUARequestP.Builder req = PdfiumConvertToPdfUARequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setLang(naturalLanguages);
        req.setPdfUaVersion(pdfUaVersion.getValue());

        EmptyResultP res = client.GetBlockingStub("toPdfUA").pdfiumConvertToPdfUA(req.build());

        try {
            Utils_Util.handleEmptyResult(res);
        } catch (Exception_RemoteException e) {
            throw explainNaturalLanguageFailure(e, naturalLanguages);
        }

        return internalPdfDocument;
    }

    /**
     * Converts to PDF/UA, writing a BCP-47 language tag (sent in lang_tag, which IronPdfEngine prefers over lang)
     * as the catalog /Lang entry.
     */
    public static InternalPdfDocument toPdfUA(InternalPdfDocument internalPdfDocument, String languageTag, PdfUAVersions pdfUaVersion) {
        String tag = LanguageTagValidator.validate(languageTag);
        RpcClient client = Access.ensureConnection();

        PdfiumConvertToPdfUARequestP.Builder req = PdfiumConvertToPdfUARequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setLangTag(tag);
        req.setPdfUaVersion(pdfUaVersion.getValue());

        EmptyResultP res = client.GetBlockingStub("toPdfUA").pdfiumConvertToPdfUA(req.build());

        try {
            Utils_Util.handleEmptyResult(res);
        } catch (Exception_RemoteException e) {
            throw explainLanguageTagFailure(e);
        }

        return internalPdfDocument;
    }

    /** The first IronPdfEngine with PDF/UA language tags and the NaturalLanguages values from 260 on. */
    static final String LANGUAGE_SUPPORT_ENGINE_VERSION = "2026.12.1";

    /** The first NaturalLanguages value added with language tag support (PDF-2312). */
    static final int FIRST_ADDED_NATURAL_LANGUAGE = 260;

    /**
     * An IronPdfEngine without language tag support ignores lang_tag, reads lang as 0 and fails looking it up,
     * which surfaces as "The given key '0' was not present in the dictionary". Say what actually went wrong,
     * keeping the engine's error as the cause. Any other failure is returned unchanged.
     */
    static RuntimeException explainLanguageTagFailure(Exception_RemoteException e) {
        String message = e.getMessage();
        if (message != null && message.contains("'0'") && message.contains("dictionary")) {
            return new IllegalStateException("This IronPdfEngine does not support PDF/UA language tags. They need "
                    + "IronPdfEngine " + LANGUAGE_SUPPORT_ENGINE_VERSION + " or later. Update IronPdfEngine, or pass "
                    + "a NaturalLanguages value instead.", e);
        }
        return e;
    }

    /**
     * An IronPdfEngine older than {@link #LANGUAGE_SUPPORT_ENGINE_VERSION} has no entry for the NaturalLanguages
     * values added with it, and fails with "The given key 'N' was not present in the dictionary". Say which
     * value and which engine version it needs, keeping the engine's error as the cause. Any other failure, and
     * any failure for an older value, is returned unchanged.
     */
    static RuntimeException explainNaturalLanguageFailure(Exception_RemoteException e, int naturalLanguage) {
        String message = e.getMessage();
        if (naturalLanguage >= FIRST_ADDED_NATURAL_LANGUAGE && message != null
                && message.contains("'" + naturalLanguage + "'") && message.contains("dictionary")) {
            String name = String.valueOf(naturalLanguage);
            for (NaturalLanguages member : NaturalLanguages.values()) {
                if (member.getValue() == naturalLanguage) {
                    name = "NaturalLanguages." + member.name();
                    break;
                }
            }
            return new IllegalStateException("This IronPdfEngine does not support " + name + ". It needs "
                    + "IronPdfEngine " + LANGUAGE_SUPPORT_ENGINE_VERSION + " or later. Update IronPdfEngine.", e);
        }
        return e;
    }

    /**
     * Builds the screen-reader PDF/UA request.
     * <p>The engine tags the page from a structure-tree DOM that the .NET client builds with its
     * {@code HtmlHelper.HtmlStructTreeDOM}. Java has no port of that transform, so it sends the source
     * HTML and sets {@code html_dom_is_raw_html}, and the engine builds the DOM itself. Without the flag
     * the engine would treat the raw HTML as a DOM, match nothing, and tag every text run on the page as
     * {@code /Artifact} (PDF-2302).</p>
     */
    static PdfiumConvertToPdfUAForScreenReaderRequestP buildScreenReaderRequest(PdfDocumentP document, String html, int naturalLanguages) {
        return PdfiumConvertToPdfUAForScreenReaderRequestP.newBuilder()
                .setDocument(document)
                .setHtmlDom(html)
                .setLang(naturalLanguages)
                .setHtmlDomIsRawHtml(true)
                .build();
    }

    public static InternalPdfDocument toPdfUAForScreenReader(InternalPdfDocument internalPdfDocument, String html, int naturalLanguages) {
        RpcClient client = Access.ensureConnection();

        EmptyResultP res = client.GetBlockingStub("toPdfUAForScreenReader").pdfiumConvertToPdfUAForScreenReader(
                buildScreenReaderRequest(internalPdfDocument.remoteDocument, html, naturalLanguages));

        try {
            Utils_Util.handleEmptyResult(res);
        } catch (Exception_RemoteException e) {
            throw explainNaturalLanguageFailure(e, naturalLanguages);
        }

        return internalPdfDocument;
    }

    /**
     * Screen-reader PDF/UA conversion writing a BCP-47 language tag (sent in lang_tag, which IronPdfEngine
     * prefers over lang) as the catalog /Lang entry.
     */
    public static InternalPdfDocument toPdfUAForScreenReader(InternalPdfDocument internalPdfDocument, String html, String languageTag) {
        String tag = LanguageTagValidator.validate(languageTag);
        RpcClient client = Access.ensureConnection();

        EmptyResultP res = client.GetBlockingStub("toPdfUAForScreenReader").pdfiumConvertToPdfUAForScreenReader(
                buildScreenReaderRequest(internalPdfDocument.remoteDocument, html, tag));

        try {
            Utils_Util.handleEmptyResult(res);
        } catch (Exception_RemoteException e) {
            throw explainLanguageTagFailure(e);
        }

        return internalPdfDocument;
    }

    /**
     * The screen-reader PDF/UA request for a BCP-47 language tag. Java has no port of HtmlStructTreeDOM, so it
     * sends the source HTML and sets html_dom_is_raw_html; the engine then builds the structure-tree DOM itself
     * (PDF-2302).
     */
    static PdfiumConvertToPdfUAForScreenReaderRequestP buildScreenReaderRequest(PdfDocumentP document, String html, String languageTag) {
        return PdfiumConvertToPdfUAForScreenReaderRequestP.newBuilder()
                .setDocument(document)
                .setHtmlDom(html)
                .setHtmlDomIsRawHtml(true)
                .setLangTag(languageTag)
                .build();
    }

    public static InternalPdfDocument setImageAltText(InternalPdfDocument internalPdfDocument, int pageIndex,
                                                      int imageIndex, String altText) {
        RpcClient client = Access.ensureConnection();

        PdfiumSetImageAltTextRequestP.Builder req = PdfiumSetImageAltTextRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setPageIndex(pageIndex);
        req.setImageIndex(imageIndex);
        req.setAltText(altText);

        EmptyResultP res = client.GetBlockingStub("setImageAltText").pdfiumSetImageAltText(req.build());

        Utils_Util.handleEmptyResult(res);

        return internalPdfDocument;
    }
}
