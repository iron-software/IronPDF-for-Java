package com.ironsoftware.ironpdf;

import com.ironsoftware.ironpdf.annotation.InkAnnotationOptions;
import com.ironsoftware.ironpdf.render.ChromePdfRenderOptions;
import com.ironsoftware.ironpdf.signature.Signature;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * RC tests for IronPdf Java 2026.12: ink annotations (PDF-2239), JavaScript console messages through
 * IronPdfEngine (PDF-1635) and timestamp server credentials (PDF-2284, PDF-2344, PDF-2345). The PDF/UA language
 * tags (PDF-2312) are covered by NaturalLanguagesTests.
 */
public class RCTests2026_12 extends TestBase {

    private static List<Point2D.Float> stroke(float... xy) {
        List<Point2D.Float> points = new ArrayList<>();
        for (int i = 0; i < xy.length; i += 2) {
            points.add(new Point2D.Float(xy[i], xy[i + 1]));
        }
        return points;
    }

    // ==================== ink annotations ====================

    @Test
    public final void Test01_InkAnnotation_StrokesReadBack() throws IOException {
        PdfDocument pdf = PdfDocument.fromFile(getTestPath("/Data/empty.pdf"));
        int before = pdf.getAnnotation().getAnnotationCount(0);
        List<List<Point2D.Float>> strokes = Arrays.asList(
                stroke(100, 100, 120, 140, 140, 100),
                stroke(200, 300, 250.5f, 320.25f));
        InkAnnotationOptions options = new InkAnnotationOptions();
        options.setColorCode("#0000FF");
        options.setStrokeWidth(2);

        int count = pdf.getAnnotation().addInkAnnotation(0, strokes, options);

        Assertions.assertEquals(before + 1, count);
        Assertions.assertEquals(before + 1, pdf.getAnnotation().getAnnotationCount(0));
        Assertions.assertEquals(2, pdf.getAnnotation().getInkAnnotationStrokeCount(0, count - 1));
        // The points travel as 32-bit floats; these values are exact in float.
        Assertions.assertEquals(strokes, pdf.getAnnotation().getInkAnnotationStrokes(0, count - 1));

        String saved = new String(pdf.getBinaryData(), StandardCharsets.ISO_8859_1);
        Assertions.assertTrue(Pattern.compile("/Subtype\\s*/Ink").matcher(saved).find(), "No /Subtype /Ink");
        Assertions.assertTrue(saved.contains("/InkList"), "No /InkList");
    }

    @Test
    public final void Test02_InkAnnotation_SurvivesSaveAndReopen() throws IOException {
        PdfDocument pdf = PdfDocument.fromFile(getTestPath("/Data/empty.pdf"));
        List<List<Point2D.Float>> strokes = Collections.singletonList(stroke(10, 20, 30, 40, 50, 20));
        int count = pdf.getAnnotation().addInkAnnotation(0, strokes);

        PdfDocument reopened = new PdfDocument(pdf.getBinaryData());

        Assertions.assertEquals(count, reopened.getAnnotation().getAnnotationCount(0));
        Assertions.assertEquals(strokes, reopened.getAnnotation().getInkAnnotationStrokes(0, count - 1));
    }

    @Test
    public final void Test03_InkAnnotation_ArgbColorWritesOpacity() throws IOException {
        PdfDocument pdf = PdfDocument.fromFile(getTestPath("/Data/empty.pdf"));
        InkAnnotationOptions options = new InkAnnotationOptions();
        options.setColorCode("#80FF0000");
        pdf.getAnnotation().addInkAnnotation(0, Collections.singletonList(stroke(100, 100, 200, 200)), options);

        String saved = new String(pdf.getBinaryData(), StandardCharsets.ISO_8859_1);
        Matcher ca = Pattern.compile("/CA\\s+([0-9.]+)").matcher(saved);
        Assertions.assertTrue(ca.find(), "No /CA opacity entry");
        Assertions.assertEquals(128 / 255.0, Double.parseDouble(ca.group(1)), 0.01);
    }

    @Test
    public final void Test04_InkAnnotation_RejectsStrokesThatCannotBeDrawn() throws IOException {
        PdfDocument pdf = PdfDocument.fromFile(getTestPath("/Data/empty.pdf"));
        int before = pdf.getAnnotation().getAnnotationCount(0);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().addInkAnnotation(0, Collections.<List<Point2D.Float>>emptyList()));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().addInkAnnotation(0, Collections.singletonList(stroke())));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().addInkAnnotation(0, Collections.singletonList(stroke(Float.NaN, 1))));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().addInkAnnotation(0, Collections.singletonList(stroke(1, 2e9f))));
        InkAnnotationOptions nanWidth = new InkAnnotationOptions();
        nanWidth.setStrokeWidth(Float.NaN);
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().addInkAnnotation(0, Collections.singletonList(stroke(1, 1)), nanWidth));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().addInkAnnotation(-1, Collections.singletonList(stroke(1, 1))));
        // Past the last page, and read-back indexes out of range: raw engine text before the client check.
        int pages = pdf.getPagesInfo().size();
        IllegalArgumentException pastLastPage = Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().addInkAnnotation(pages, Collections.singletonList(stroke(1, 1))));
        Assertions.assertTrue(pastLastPage.getMessage().contains("out of range"), pastLastPage.getMessage());
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().getInkAnnotationStrokes(0, before));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().getInkAnnotationStrokeCount(0, -1));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.getAnnotation().getInkAnnotationStrokes(pages, 0));
        // Without the client check these came back as a raw .NET FormatException / InvalidOperationException.
        for (String bad : Arrays.asList("#GG0000", "blue", "#12345", "0x0000FF")) {
            InkAnnotationOptions badColor = new InkAnnotationOptions();
            badColor.setColorCode(bad);
            IllegalArgumentException e = Assertions.assertThrows(IllegalArgumentException.class,
                    () -> pdf.getAnnotation().addInkAnnotation(0, Collections.singletonList(stroke(1, 1)), badColor));
            Assertions.assertTrue(e.getMessage().contains("is not valid"), e.getMessage());
        }

        Assertions.assertEquals(before, pdf.getAnnotation().getAnnotationCount(0));
    }

    @Test
    public final void Test10_InkAnnotation_AcceptsTheColorFormatsThatTheEngineAccepts() throws IOException {
        PdfDocument pdf = PdfDocument.fromFile(getTestPath("/Data/empty.pdf"));
        int before = pdf.getAnnotation().getAnnotationCount(0);
        List<String> colors = Arrays.asList("#0000ff", "800000FF", "#F00", " #00FF00 ");
        for (String color : colors) {
            InkAnnotationOptions options = new InkAnnotationOptions();
            options.setColorCode(color);
            pdf.getAnnotation().addInkAnnotation(0, Collections.singletonList(stroke(10, 10, 20, 20)), options);
        }
        Assertions.assertEquals(before + colors.size(), pdf.getAnnotation().getAnnotationCount(0));
    }

    // ==================== JavaScript console messages ====================

    @Test
    public final void Test05_JavascriptMessageListener_ReceivesConsoleMessages() {
        List<String> messages = new ArrayList<>();
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setJavascriptMessageListener(messages::add);

        PdfDocument.renderHtmlAsPdf(
                "<html><body><p>hi</p><script>console.log('first message'); console.log('second message');</script></body></html>",
                options);

        int first = indexOfContaining(messages, "first message");
        int second = indexOfContaining(messages, "second message");
        Assertions.assertTrue(first >= 0, "first message missing: " + messages);
        Assertions.assertTrue(second > first, "second message missing or out of order: " + messages);
    }

    @Test
    public final void Test06_JavascriptMessageListener_WorksForUrlAndHtmlFile() throws IOException {
        Path htmlFile = Files.createTempFile("rc2026_12_console", ".html");
        try {
            Files.write(htmlFile, "<html><body><script>console.log('from a file');</script></body></html>"
                    .getBytes(StandardCharsets.UTF_8));
            List<String> fileMessages = new ArrayList<>();
            ChromePdfRenderOptions fileOptions = new ChromePdfRenderOptions();
            fileOptions.setJavascriptMessageListener(fileMessages::add);
            PdfDocument.renderHtmlFileAsPdf(htmlFile.toString(), fileOptions, null);
            Assertions.assertTrue(indexOfContaining(fileMessages, "from a file") >= 0, fileMessages.toString());

            List<String> urlMessages = new ArrayList<>();
            ChromePdfRenderOptions urlOptions = new ChromePdfRenderOptions();
            urlOptions.setJavascriptMessageListener(urlMessages::add);
            PdfDocument.renderUrlAsPdf("data:text/html,<script>console.log('from a url')</script>", urlOptions);
            Assertions.assertTrue(indexOfContaining(urlMessages, "from a url") >= 0, urlMessages.toString());
        } finally {
            Files.deleteIfExists(htmlFile);
        }
    }

    @Test
    public final void Test09_JavascriptMessageListener_WorksForZip() throws IOException {
        Path zip = Files.createTempFile("rc2026_12_console", ".zip");
        try {
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
                out.putNextEntry(new ZipEntry("index.html"));
                out.write("<html><body><script>console.log('from a zip');</script></body></html>"
                        .getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
            List<String> messages = new ArrayList<>();
            ChromePdfRenderOptions options = new ChromePdfRenderOptions();
            options.setJavascriptMessageListener(messages::add);

            PdfDocument.renderZipAsPdf(zip, "index.html", options);

            Assertions.assertTrue(indexOfContaining(messages, "from a zip") >= 0, messages.toString());
        } finally {
            Files.deleteIfExists(zip);
        }
    }

    @Test
    public final void Test07_JavascriptMessageListener_ThatThrows_DoesNotFailTheRender() {
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setJavascriptMessageListener(message -> {
            throw new IllegalStateException("listener failure");
        });

        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<script>console.log('boom')</script>", options);

        Assertions.assertTrue(pdf.getPagesInfo().size() > 0);
    }

    private static int indexOfContaining(List<String> messages, String text) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).contains(text)) return i;
        }
        return -1;
    }

    // ==================== timestamp server credentials ====================

    @Test
    public final void Test08_TimestampCredentials_ReachTheTimestampServer() throws IOException {
        List<String> authorizations = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/tsa", exchange -> {
            authorizations.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
            try (InputStream body = exchange.getRequestBody()) {
                while (body.read() != -1) {
                    // drain the request
                }
            }
            // Not a timestamp response: the test only checks what the engine sent.
            exchange.getResponseHeaders().add("WWW-Authenticate", "Basic");
            exchange.sendResponseHeaders(401, -1);
            exchange.close();
        });
        server.start();
        try {
            PdfDocument pdf = PdfDocument.fromFile(getTestPath("/Data/empty.pdf"));
            Signature signature = new Signature(getTestFile("/Data/IronSoftware.pfx"), "123456");
            signature.setTimeStampUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/tsa");
            signature.setTimeStampUsername("tsa-user");
            signature.setTimeStampPassword("tsa-pass");

            // The engine calls the timestamp server while signing and again while saving. Both fail here, because
            // the server is not a timestamp server.
            RuntimeException failure = Assertions.assertThrows(RuntimeException.class, () -> {
                pdf.getSignature().SignPdfWithSignature(signature);
                pdf.getBinaryData();
            });
            Assertions.assertTrue(String.valueOf(failure.getMessage()).contains("401"), failure.getMessage());

            String expected = "Basic " + Base64.getEncoder()
                    .encodeToString("tsa-user:tsa-pass".getBytes(StandardCharsets.UTF_8));
            Assertions.assertFalse(authorizations.isEmpty(), "The engine did not call the timestamp server");
            Assertions.assertTrue(authorizations.contains(expected), authorizations.toString());
        } finally {
            server.stop(0);
        }
    }
}
