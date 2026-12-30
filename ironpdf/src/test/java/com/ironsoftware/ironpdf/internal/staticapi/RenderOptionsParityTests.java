package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.PdfDocument;
import com.ironsoftware.ironpdf.TestBase;
import com.ironsoftware.ironpdf.edit.PageSelection;
import com.ironsoftware.ironpdf.headerfooter.ContentOverlapBehavior;
import com.ironsoftware.ironpdf.headerfooter.HeaderFooterOptions;
import com.ironsoftware.ironpdf.headerfooter.HtmlHeaderFooter;
import com.ironsoftware.ironpdf.internal.proto.ChromePdfRenderOptionsP;
import com.ironsoftware.ironpdf.render.ChromePdfRenderOptions;
import com.ironsoftware.ironpdf.render.PaperSize;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The options forcePaperSize, httpRequestHeaders and customCookies.
 */
public class RenderOptionsParityTests extends TestBase {

    private static ChromePdfRenderOptions headers(String name, String value) {
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setHttpRequestHeaders(Collections.singletonMap(name, value));
        return options;
    }

    private static ChromePdfRenderOptions cookies(String name, String value) {
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setCustomCookies(Collections.singletonMap(name, value));
        return options;
    }

    @Test
    public final void Options_AreSentOnlyWhenSet() {
        ChromePdfRenderOptionsP unset = Render_Converter.toProto(new ChromePdfRenderOptions());
        Assertions.assertFalse(unset.hasForcePaperSize());
        Assertions.assertFalse(unset.hasCustomRequestHeaders());
        Assertions.assertFalse(unset.hasCustomCookies());

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-One", "1");
        headers.put("X-Two", "a:b, c");
        ChromePdfRenderOptions options = cookies("session", "abc");
        options.setHttpRequestHeaders(headers);
        options.setForcePaperSize(true);
        ChromePdfRenderOptionsP set = Render_Converter.toProto(options);
        Assertions.assertTrue(set.getForcePaperSize());
        Assertions.assertEquals("X-One(:IRON)1(,IRON)X-Two(:IRON)a:b, c", set.getCustomRequestHeaders());
        Assertions.assertEquals("session", set.getCustomCookies().getItems(0).getKey());
        Assertions.assertEquals("abc", set.getCustomCookies().getItems(0).getValue());
    }

    @Test
    public final void InvalidHeadersAndCookies_AreRefusedWithoutTheValue() {
        for (ChromePdfRenderOptions options : new ChromePdfRenderOptions[]{
                headers("X-One", "secret\r\nX-Two: 2"), headers("X-One", "secret(,IRON)X-Two(:IRON)2"),
                headers("X One", "secret"), headers("", "secret"), headers("X-One", null),
                cookies("a", "secret(,IRON)b(:IRON)2"), cookies("", "secret"), cookies("a", null)}) {
            IllegalArgumentException e = Assertions.assertThrows(IllegalArgumentException.class,
                    () -> Render_Converter.toProto(options));
            Assertions.assertFalse(e.getMessage().contains("secret"), e.getMessage());
        }
    }

    @Test
    public final void Url_IsRequestedWithTheHeadersAndCookies() throws IOException {
        List<Headers> requests = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/page", exchange -> {
            Headers copy = new Headers();
            copy.putAll(exchange.getRequestHeaders());
            requests.add(copy);
            byte[] body = "<p>Hello</p>".getBytes();
            exchange.getResponseHeaders().add("Content-Type", "text/html");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/page";
            ChromePdfRenderOptions options = headers("X-One", "a:b, c");
            options.setCustomCookies(Collections.singletonMap("session", "abc"));
            PdfDocument.renderUrlAsPdf(url, options);
            Assertions.assertEquals("a:b, c", requests.get(0).getFirst("X-One"));
            Assertions.assertTrue(requests.get(0).getFirst("Cookie").contains("session=abc"));

            // the next render does not get them
            requests.clear();
            PdfDocument.renderUrlAsPdf(url);
            Assertions.assertNull(requests.get(0).getFirst("X-One"));
            Assertions.assertNull(requests.get(0).getFirst("Cookie"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public final void ForcePaperSize_GivesTheExactSize() throws IOException {
        String html = "<style>@page { size: A4 landscape; }</style><p>Hello</p>";
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setPaperSize(PaperSize.A4);
        Assertions.assertEquals(297,
                PdfDocument.renderHtmlAsPdf(html, options).getPagesInfo().get(0).getWidth(), 0.5);
        options.setForcePaperSize(true);
        Assertions.assertEquals(210,
                PdfDocument.renderHtmlAsPdf(html, options).getPagesInfo().get(0).getWidth(), 0.001);
    }

    /** What slf4j-simple, the logger of the tests, writes while the action runs. */
    private static String logOf(Runnable action) {
        java.io.PrintStream original = System.err;
        java.io.ByteArrayOutputStream captured = new java.io.ByteArrayOutputStream();
        System.setErr(new java.io.PrintStream(captured, true));
        try {
            action.run();
        } finally {
            System.setErr(original);
        }
        return captured.toString();
    }

    @Test
    public final void OverlapBehavior_FindsContentUnderAHeaderOrFooter() throws IOException {
        HtmlHeaderFooter affix = new HtmlHeaderFooter();
        affix.setHtmlFragment("<b>AFFIX</b>");
        HeaderFooterOptions options = new HeaderFooterOptions();
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Body text</p>");

        // the text starts 25 mm from the top
        affix.setMaxHeight(60);
        RuntimeException e = Assertions.assertThrows(RuntimeException.class, () -> pdf.addHtmlHeader(affix, options,
                PageSelection.allPages(), ContentOverlapBehavior.THROW));
        Assertions.assertTrue(e.toString().contains("overlaps existing content on page index(es): 0"), e.toString());
        Assertions.assertFalse(pdf.extractAllText().contains("AFFIX"));

        String log = logOf(() -> pdf.addHtmlHeader(affix, options, PageSelection.allPages(), ContentOverlapBehavior.WARN));
        Assertions.assertTrue(log.contains("overlaps existing content on page index(es): 0"), log);
        Assertions.assertEquals(2, pdf.extractAllText().split("AFFIX", -1).length);

        PdfDocument noOverlap = PdfDocument.renderHtmlAsPdf("<p>Body text</p>");
        affix.setMaxHeight(10);
        log = logOf(() -> noOverlap.addHtmlHeader(affix, options, PageSelection.allPages(), ContentOverlapBehavior.WARN));
        Assertions.assertFalse(log.contains("content-overlap detected"), log);
        Assertions.assertEquals(2, noOverlap.extractAllText().split("AFFIX", -1).length);

        PdfDocument free = PdfDocument.renderHtmlAsPdf("<p>Body text</p>");
        affix.setMaxHeight(10);
        free.addHtmlHeader(affix, options, PageSelection.allPages(), ContentOverlapBehavior.THROW);
        free.addHtmlFooter(affix, options, PageSelection.allPages(), ContentOverlapBehavior.THROW);
        Assertions.assertEquals(3, free.extractAllText().split("AFFIX", -1).length);

        affix.setMaxHeight(280);
        Assertions.assertThrows(RuntimeException.class, () -> free.addHtmlFooter(affix, options,
                PageSelection.allPages(), ContentOverlapBehavior.THROW));
    }
}
