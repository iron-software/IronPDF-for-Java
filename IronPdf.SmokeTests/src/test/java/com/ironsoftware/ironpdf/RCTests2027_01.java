package com.ironsoftware.ironpdf;

import com.ironsoftware.ironpdf.annotation.LinkAnnotation;
import com.ironsoftware.ironpdf.annotation.LinkTargetType;
import com.ironsoftware.ironpdf.edit.ChangeTrackingModes;
import com.ironsoftware.ironpdf.headerfooter.HtmlHeaderFooter;
import com.ironsoftware.ironpdf.render.ChromePdfRenderOptions;
import com.ironsoftware.ironpdf.signature.Signature;
import com.ironsoftware.ironpdf.signature.SignaturePermissions;
import com.ironsoftware.ironpdf.standard.PdfAVersions;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * RC tests for IronPdf Java 2027.01: HtmlHeaderFooter.setEnableJavaScript. Headers and footers added with
 * addHtmlHeader/addHtmlFooter used to run their scripts even when the page was rendered with EnableJavaScript off.
 * Also reading and changing links, and signature verification. Needs IronPdfEngine 2027.1 or later.
 */
public class RCTests2027_01 extends TestBase {

    private static final String MARKER = "SCRIPT-RAN";
    private static final String SCRIPT_FRAGMENT = "<div>Band <script>document.write('" + MARKER + "');</script></div>";

    private static PdfDocument renderBody() throws IOException {
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setEnableJavaScript(false);
        options.setMarginTop(40);
        options.setMarginBottom(40);
        return PdfDocument.renderHtmlAsPdf("<p>Body</p>", options);
    }

    private static HtmlHeaderFooter band(String fragment, Boolean enableJavaScript) {
        HtmlHeaderFooter hf = new HtmlHeaderFooter(fragment);
        hf.setMaxHeight(30);
        hf.setEnableJavaScript(enableJavaScript);
        return hf;
    }

    @Test
    public final void Test01_AddHtmlHeader_EnableJavaScriptFalse_ScriptDoesNotRun() throws IOException {
        PdfDocument pdf = renderBody();

        pdf.addHtmlHeader(band(SCRIPT_FRAGMENT, false));

        String text = pdf.extractAllText();
        Assertions.assertTrue(text.contains("Band"), text);
        Assertions.assertFalse(text.contains(MARKER), text);
    }

    @Test
    public final void Test02_AddHtmlHeader_EnableJavaScriptNotSet_ScriptRuns() throws IOException {
        // Unchanged default: headers added to an existing PDF run their scripts unless EnableJavaScript is false.
        PdfDocument pdf = renderBody();

        pdf.addHtmlHeader(band(SCRIPT_FRAGMENT, null));

        Assertions.assertTrue(pdf.extractAllText().contains(MARKER));
    }

    @Test
    public final void Test03_AddHtmlFooter_EnableJavaScriptFalse_ScriptDoesNotRun() throws IOException {
        PdfDocument pdf = renderBody();

        pdf.addHtmlFooter(band("<div>Page {page} <script>document.write('" + MARKER + "');</script></div>", false));

        String text = pdf.extractAllText();
        Assertions.assertTrue(text.contains("Page 1"), text);
        Assertions.assertFalse(text.contains(MARKER), text);
    }

    @Test
    public final void Test04_AddHtmlHeader_EnableJavaScriptFalse_ScriptCannotReachInternalAddress() throws IOException {
        // A loopback server stands in for an internal-only host.
        List<String> hits = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            hits.add(ex.getRequestURI().getPath());
            byte[] body = "INTERNAL-SECRET".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/header";
            String fragment = "<div>Band <script>try{var x=new XMLHttpRequest();x.open('GET','" + url
                    + "',false);x.send();document.write('XHR:'+x.responseText);}catch(e){}</script></div>";
            PdfDocument pdf = renderBody();

            pdf.addHtmlHeader(band(fragment, false));

            String text = pdf.extractAllText();
            Assertions.assertTrue(hits.isEmpty(), "server hits: " + hits);
            Assertions.assertFalse(text.contains("INTERNAL-SECRET"), text);
        } finally {
            server.stop(0);
        }
    }

    // ---- Links: read, add a web link, change the target ----

    private static final String TWO_PAGES = "<p><a href=\"https://localhost/Page/2\">to page 2</a></p>"
            + "<p style=\"page-break-before:always\">Two</p>";

    private static PdfDocument reopen(PdfDocument pdf) throws IOException {
        return new PdfDocument(pdf.getBinaryData());
    }

    @Test
    public final void Links_FromHtmlAndAdded_ReadBackWithTheirTarget() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf(TWO_PAGES);
        LinkAnnotation web = new LinkAnnotation(1, "https://ironpdf.com/a b");
        web.setRectangle(new Rectangle(72, 600, 120, 16));
        pdf.getAnnotation().addLinkAnnotation(web);
        pdf.getAnnotation().addLinkAnnotation(new LinkAnnotation(1, 0));

        List<LinkAnnotation> links = reopen(pdf).getAnnotation().getLinkAnnotations();

        Assertions.assertEquals(3, links.size());
        Assertions.assertEquals("https://localhost/Page/2", links.get(0).getUri());
        // The engine stores a PDF URI, so the space is percent-encoded.
        Assertions.assertEquals("https://ironpdf.com/a%20b", links.get(1).getUri());
        Assertions.assertEquals(new Rectangle(72, 600, 120, 16), links.get(1).getRectangle());
        Assertions.assertEquals(LinkTargetType.PAGE, links.get(2).getTargetType());
        Assertions.assertEquals(0, links.get(2).getDestinationPageIndex());
    }

    @Test
    public final void Links_TargetChangesInPlace_InBothDirections() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf(TWO_PAGES);
        LinkAnnotation before = pdf.getAnnotation().getLinkAnnotations(0).get(0);

        pdf.getAnnotation().setLinkAnnotationDestination(0, before.getAnnotationIndex(), 1);
        PdfDocument reopened = reopen(pdf);
        LinkAnnotation asPage = reopened.getAnnotation().getLinkAnnotations(0).get(0);
        Assertions.assertEquals(LinkTargetType.PAGE, asPage.getTargetType());
        Assertions.assertEquals(1, asPage.getDestinationPageIndex());
        Assertions.assertEquals(before.getRectangle(), asPage.getRectangle());
        Assertions.assertEquals(before.getAnnotationIndex(), asPage.getAnnotationIndex());

        reopened.getAnnotation().setLinkAnnotationUri(0, asPage.getAnnotationIndex(), "https://ironpdf.com/");
        Assertions.assertEquals("https://ironpdf.com/",
                reopen(reopened).getAnnotation().getLinkAnnotations(0).get(0).getUri());
    }

    @Test
    public final void Links_TargetChange_RefusesAMissingPageAndAnUnsafeAddress() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf(TWO_PAGES);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().setLinkAnnotationDestination(0, 0, 2));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().setLinkAnnotationUri(0, 0, "javascript:alert(1)"));
    }

    // ---- Signature verification ----

    @Test
    public final void Signature_ChangeAfterSigning_IsInvalid() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf(TWO_PAGES);
        pdf.getSignature().SignPdfWithSignature(new Signature(getTestFile("/Data/IronSoftware.pfx"), "123456"));
        byte[] signedBytes = pdf.getBinaryData();

        PdfDocument untouched = new PdfDocument(signedBytes);
        Assertions.assertTrue(untouched.getSignature().VerifyPdfSignatures());
        Assertions.assertTrue(untouched.getSignature().VerifyPdfSignatures(true));

        PdfDocument changed = new PdfDocument(signedBytes, ChangeTrackingModes.ENABLE_CHANGE_TRACKING);
        changed.addHtmlFooter(new HtmlHeaderFooter("<b>changed</b>"));
        PdfDocument reopened = reopen(changed);
        Assertions.assertEquals(1, reopened.getSignature().getVerifiedSignature().size());
        Assertions.assertFalse(reopened.getSignature().VerifyPdfSignatures());
        Assertions.assertFalse(reopened.getSignature().VerifyPdfSignatures(true));
    }

    @Test
    public final void Signature_AllowedFormFilling_IsValidUnlessTamperingIsDetected() throws IOException {
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setCreatePdfFormsFromHtml(true);
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<form><input type='text' name='city' value='a'></form>", options);
        pdf.getSignature().SignPdfWithSignature(new Signature(getTestFile("/Data/IronSoftware.pfx"), "123456"),
                SignaturePermissions.FormFillingAllowed);

        PdfDocument filled = new PdfDocument(pdf.getBinaryData(), ChangeTrackingModes.ENABLE_CHANGE_TRACKING);
        filled.getForm().setFieldValue("city", "Dhaka");
        PdfDocument reopened = reopen(filled);

        Assertions.assertEquals(1, reopened.getSignature().getVerifiedSignature().size());
        Assertions.assertTrue(reopened.getSignature().VerifyPdfSignatures());
        Assertions.assertFalse(reopened.getSignature().VerifyPdfSignatures(true));
    }

    @Test
    public final void PdfA4_IsSavedAsPdf20() throws IOException {
        for (PdfAVersions version : new PdfAVersions[]{PdfAVersions.PdfA4, PdfAVersions.PdfA4e, PdfAVersions.PdfA4f}) {
            byte[] bytes = PdfDocument.renderHtmlAsPdf("<p>Body</p>").convertToPdfA(version).getBinaryData();
            Assertions.assertEquals("%PDF-2.0", new String(bytes, 0, 8, StandardCharsets.ISO_8859_1), version.toString());
        }
    }
}
