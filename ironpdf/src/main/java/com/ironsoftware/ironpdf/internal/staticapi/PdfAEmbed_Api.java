package com.ironsoftware.ironpdf.internal.staticapi;

import com.google.protobuf.ByteString;
import com.ironsoftware.ironpdf.internal.proto.PdfDocumentResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumEmbedFileToPdfARequestStreamP;
import com.ironsoftware.ironpdf.standard.AFRelationship;
import com.ironsoftware.ironpdf.standard.EmbedFile;
import com.ironsoftware.ironpdf.standard.EmbedFileType;
import com.ironsoftware.ironpdf.standard.PdfAVersions;
import io.grpc.stub.StreamObserver;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Embeds files in a PDF/A document.
 */
public final class PdfAEmbed_Api {

    private static final Set<PdfAVersions> VERSIONS_WITH_EMBEDDING =
            EnumSet.of(PdfAVersions.PdfA3a, PdfAVersions.PdfA3b, PdfAVersions.PdfA4e, PdfAVersions.PdfA4f);

    private PdfAEmbed_Api() {
    }

    /** A file that is checked and read, ready to embed. */
    static final class ResolvedFile {
        final PdfiumEmbedFileToPdfARequestStreamP.InfoP info;
        final byte[] content;

        ResolvedFile(PdfiumEmbedFileToPdfARequestStreamP.InfoP info, byte[] content) {
            this.info = info;
            this.content = content;
        }
    }

    /**
     * Converts a document to PDF/A and embeds files. The files are checked and read before the conversion, so a wrong
     * file does not leave a converted document.
     *
     * @param internalPdfDocument the internal pdf document
     * @param customICCFileBytes  the color profile, or an empty array
     * @param pdfAVersion         the PDF/A version
     * @param embedFiles          the files
     * @return the converted document
     * @throws IOException when a file cannot be read
     */
    public static InternalPdfDocument toPdfA(InternalPdfDocument internalPdfDocument, byte[] customICCFileBytes,
                                             PdfAVersions pdfAVersion, List<EmbedFile> embedFiles) throws IOException {
        List<ResolvedFile> files = resolve(pdfAVersion, embedFiles);
        InternalPdfDocument converted = PdfDocument_Api.toPdfA(internalPdfDocument, customICCFileBytes, pdfAVersion);
        for (ResolvedFile file : files) {
            embed(converted, file);
        }
        return converted;
    }

    static List<ResolvedFile> resolve(PdfAVersions pdfAVersion, List<EmbedFile> embedFiles) throws IOException {
        List<ResolvedFile> resolved = new ArrayList<>();
        if (embedFiles == null || embedFiles.isEmpty()) {
            return resolved;
        }
        if (!VERSIONS_WITH_EMBEDDING.contains(pdfAVersion)) {
            throw new IllegalArgumentException("The PDF/A version " + pdfAVersion + " does not support embedded files. "
                    + "Use PdfA3b, PdfA3a, PdfA4e or PdfA4f.");
        }
        Map<String, EmbedFile> byName = new TreeMap<>();
        for (EmbedFile file : embedFiles) {
            String name = nameOf(file);
            if (byName.put(name, file) != null) {
                throw new IllegalArgumentException("Two embedded files have the same name: " + name
                        + ". Use setEmbedFileName to make them different.");
            }
        }
        // the engine embeds only one XML invoice, and would refuse the second one after the conversion
        if (byName.values().stream().filter(file -> file.getType() == EmbedFileType.XML).count() > 1) {
            throw new IllegalArgumentException("A PDF/A document can have only one XML file (the invoice).");
        }
        for (Map.Entry<String, EmbedFile> entry : byName.entrySet()) {
            EmbedFile file = entry.getValue();
            byte[] content = file.getPath() == null ? file.getContent() : Files.readAllBytes(file.getPath());
            resolved.add(new ResolvedFile(toInfo(entry.getKey(), file), content));
        }
        return resolved;
    }

    private static String nameOf(EmbedFile file) {
        String extension = file.getType().getExtension();
        String name = file.getEmbedFileName();
        if (name == null) {
            return file.getPath() != null ? file.getPath().getFileName().toString()
                    : "untitled" + file.getType().name() + extension;
        }
        return name.toLowerCase(Locale.ROOT).endsWith(extension) ? name : name + extension;
    }

    private static PdfiumEmbedFileToPdfARequestStreamP.InfoP toInfo(String name, EmbedFile file) {
        boolean isXml = file.getType() == EmbedFileType.XML;
        AFRelationship relationship = file.getAfRelationship() != null ? file.getAfRelationship()
                : isXml ? AFRelationship.ALTERNATIVE : AFRelationship.UNSPECIFIED;
        PdfiumEmbedFileToPdfARequestStreamP.InfoP.Builder info = PdfiumEmbedFileToPdfARequestStreamP.InfoP.newBuilder()
                .setEmbedFileName(name)
                .setAfDesc(Utils_Util.nullGuard(file.getAfDesc()))
                .setDocTypeIdx(0) // INVOICE, the only document type
                .setAfRelIdx(relationship.getValue());
        // the engine writes the Factur-X XMP for XML files only
        if (isXml) {
            info.setConformLvlIdx(file.getConformanceLevel().getValue())
                    .setPropVeridx(file.getPropertyVersion().getValue())
                    .setSchNamespaceIdx(file.getSchemaNamespace().getValue())
                    .setSchPrefixIdx(file.getSchemaPrefix().getValue());
        }
        return info.build();
    }

    private static void embed(InternalPdfDocument internalPdfDocument, ResolvedFile file) {
        RpcClient client = Access.ensureConnection();
        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<PdfDocumentResultP> results = new ArrayList<>();
        StreamObserver<PdfiumEmbedFileToPdfARequestStreamP> requestStream = client.GetStub("embedFileToPdfA")
                .pdfiumEmbedFileToPdfA(new Utils_ReceivingCustomStreamObserver<>(finishLatch, results));
        requestStream.onNext(PdfiumEmbedFileToPdfARequestStreamP.newBuilder()
                .setInfo(file.info.toBuilder().setDocument(internalPdfDocument.remoteDocument)).build());
        for (Iterator<byte[]> it = Utils_Util.chunk(file.content); it.hasNext(); ) {
            requestStream.onNext(PdfiumEmbedFileToPdfARequestStreamP.newBuilder()
                    .setEmbedFileBytesChunk(ByteString.copyFrom(it.next())).build());
        }
        requestStream.onCompleted();
        Utils_Util.waitAndCheck(finishLatch, results);

        // the file is embedded in the same document. Do not make an InternalPdfDocument of the result: when the garbage
        // collector closes it, the document of the caller is closed too.
        if (results.get(0).getResultOrExceptionCase() == PdfDocumentResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(results.get(0).getException());
        }
    }
}
