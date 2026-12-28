package com.ironsoftware.ironpdf;

import com.ironsoftware.ironpdf.signature.Signature;
import com.ironsoftware.ironpdf.signature.VerifiedSignature;
import com.ironsoftware.ironpdf.standard.EmbedFile;
import com.ironsoftware.ironpdf.standard.EmbedFileType;
import com.ironsoftware.ironpdf.standard.PdfAVersions;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/**
 * A PDF/A conversion changes the document in place, so the document stays open and keeps its state. Needs IronPdfEngine.
 */
public class PdfAConversionStateTests extends TestBase {

    private static PdfDocument document() throws IOException {
        return PdfDocument.renderHtmlAsPdf("<p>Invoice</p>");
    }

    private static List<EmbedFile> invoice() {
        EmbedFile file = new EmbedFile("<invoice/>".getBytes(StandardCharsets.UTF_8), EmbedFileType.XML);
        file.setEmbedFileName("factur-x.xml");
        return Collections.singletonList(file);
    }

    /** Runs the finalizers, which close the documents that nothing refers to. */
    private static void collectGarbage() throws InterruptedException {
        for (int i = 0; i < 5; i++) {
            System.gc();
            System.runFinalization();
            Thread.sleep(100);
        }
    }

    @Test
    public final void TheDocumentStaysOpenAfterASecondConversion() throws Exception {
        PdfDocument pdf = document();
        pdf.convertToPdfA(PdfAVersions.PdfA3b);
        pdf.convertToPdfA(PdfAVersions.PdfA3b, invoice());
        collectGarbage();
        Assertions.assertEquals(1, pdf.getPagesInfo().size());
    }

    @Test
    public final void TheDocumentStaysOpenAfterAFailedConversion() throws Exception {
        PdfDocument pdf = document();
        pdf.convertToPdfA(PdfAVersions.PdfA3b, invoice());
        // the document already has an invoice
        Assertions.assertThrows(RuntimeException.class, () -> pdf.convertToPdfA(PdfAVersions.PdfA3b, invoice()));
        collectGarbage();
        Assertions.assertEquals(1, pdf.getPagesInfo().size());
    }

    private void signAndVerify(PdfDocument pdf) throws IOException {
        pdf.getSignature().SignPdfWithSignature(new Signature(getTestFile("/Data/IronSoftware.pfx"), "123456"));
        verify(pdf);
    }

    private static void verify(PdfDocument pdf) throws IOException {
        List<VerifiedSignature> verified = new PdfDocument(pdf.getBinaryData(), (String) null).getSignature()
                .getVerifiedSignature();
        Assertions.assertEquals(1, verified.size());
        Assertions.assertTrue(verified.get(0).isValid());
    }

    @Test
    public final void SignAfterAConversion() throws IOException {
        signAndVerify(document().convertToPdfA(PdfAVersions.PdfA3b));
    }

    @Test
    public final void SignAfterAConversionWithAFile() throws IOException {
        signAndVerify(document().convertToPdfA(PdfAVersions.PdfA3b, invoice()));
    }

    @Test
    public final void SignBeforeAConversion() throws IOException {
        PdfDocument pdf = document();
        pdf.getSignature().SignPdfWithSignature(new Signature(getTestFile("/Data/IronSoftware.pfx"), "123456"));
        verify(pdf.convertToPdfA(PdfAVersions.PdfA3b));
    }
}
