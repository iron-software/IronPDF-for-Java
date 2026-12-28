package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.internal.proto.*;
import com.ironsoftware.ironpdf.security.PdfScanResult;
import io.grpc.stub.StreamObserver;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The type Cleaner api.
 */
public final class Cleaner_Api {

    /**
     * Scans a document with YARA rules.
     *
     * @param internalPdfDocument the internal pdf document
     * @param yaraRules           the contents of YARA rule files. The engine uses its built-in rules when there are none.
     * @return the scan result
     */
    public static PdfScanResult scan(InternalPdfDocument internalPdfDocument, List<String> yaraRules) {
        RpcClient client = Access.ensureConnection();

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<ScanResultP> results = new ArrayList<>();
        StreamObserver<ScanPdfRequestStreamP> requestStream = client.GetStub("scan").cleanerScanPdf(
                new Utils_ReceivingCustomStreamObserver<>(finishLatch, results));

        requestStream.onNext(ScanPdfRequestStreamP.newBuilder().setInfo(ScanPdfRequestStreamP.InfoP.newBuilder()
                .setDocument(internalPdfDocument.remoteDocument)).build());
        for (int i = 0; i < yaraRules.size(); i++) {
            for (Iterator<char[]> it = Utils_Util.chunk(yaraRules.get(i).toCharArray()); it.hasNext(); ) {
                requestStream.onNext(ScanPdfRequestStreamP.newBuilder().setRawTextFileChunk(
                        TextFileChunkWithIndexP.newBuilder().setFileIndex(i).setTextChunk(new String(it.next()))).build());
            }
        }
        requestStream.onCompleted();
        Utils_Util.waitAndCheck(finishLatch, results);

        ScanResultP result = results.get(0);
        if (result.getResultOrExceptionCase() == ScanResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(result.getException());
        }
        return new PdfScanResult(result.getRisks().getRisksList());
    }

    /**
     * Makes a clean copy with SVG.
     *
     * @param internalPdfDocument the internal pdf document
     * @return the new document
     */
    public static InternalPdfDocument sanitizeWithSvg(InternalPdfDocument internalPdfDocument) {
        RpcClient client = Access.ensureConnection();
        return Utils_Util.handlePdfDocumentResult(
                client.GetBlockingStub("sanitizeWithSvg").cleanerSanitizeWithSvg(internalPdfDocument.remoteDocument));
    }

    /**
     * Makes a clean copy with images.
     *
     * @param internalPdfDocument the internal pdf document
     * @return the new document
     */
    public static InternalPdfDocument sanitizeWithBitmap(InternalPdfDocument internalPdfDocument) {
        RpcClient client = Access.ensureConnection();
        return Utils_Util.handlePdfDocumentResult(
                client.GetBlockingStub("sanitizeWithBitmap").cleanerSanitizeWithBitmap(internalPdfDocument.remoteDocument));
    }
}
