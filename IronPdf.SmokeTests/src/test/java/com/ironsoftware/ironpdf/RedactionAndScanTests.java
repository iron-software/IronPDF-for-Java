package com.ironsoftware.ironpdf;

import com.ironsoftware.ironpdf.edit.PageSelection;
import com.ironsoftware.ironpdf.redaction.RedactRegionsResult;
import com.ironsoftware.ironpdf.redaction.RedactTextOptions;
import com.ironsoftware.ironpdf.security.PdfScanResult;
import com.ironsoftware.ironpdf.text.PdfTextBlock;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Redaction, scanning and sanitizing. Needs IronPdfEngine.
 */
public class RedactionAndScanTests extends TestBase {

    @TempDir
    Path directory;

    private static PdfDocument threePages() throws IOException {
        StringBuilder html = new StringBuilder();
        for (String page : new String[]{"one", "two", "three"}) {
            html.append("<div style='page-break-after:always'>Page ").append(page).append(" Secret 123 secretive</div>");
        }
        return PdfDocument.renderHtmlAsPdf(html.toString());
    }

    private static int count(String text, String part) {
        return (text.length() - text.replace(part, "").length()) / part.length();
    }

    @Test
    public final void RedactText_AllPages() throws IOException {
        PdfDocument pdf = threePages();
        pdf.redactText("secret");

        String text = new PdfDocument(pdf.getBinaryData()).extractAllText();
        Assertions.assertFalse(text.contains("Secret"), text);
        Assertions.assertEquals(3, count(text, "secretive"), text);
    }

    @Test
    public final void RedactText_PagesAndOptions() throws IOException {
        PdfDocument pdf = threePages();
        RedactTextOptions options = new RedactTextOptions();
        options.setCaseSensitive(true);
        options.setReplacementText("#");
        options.setDrawRectangles(false);

        pdf.redactText("secret", PageSelection.allPages(), options);
        Assertions.assertEquals(3, count(pdf.extractAllText(), "Secret"));

        pdf.redactText("Secret", PageSelection.firstPage(), options);
        Assertions.assertEquals(2, count(pdf.extractAllText(), "Secret"));
        Assertions.assertTrue(pdf.extractAllText().contains("#"));

        options.setOnlyMatchWholeWords(false);
        pdf.redactText("secret", PageSelection.lastPage(), options);
        Assertions.assertEquals(2, count(pdf.extractAllText(), "secretive"));

        Assertions.assertThrows(IndexOutOfBoundsException.class,
                () -> pdf.redactText("Page", PageSelection.pageRange(Arrays.asList(0, 9)), options));
        Assertions.assertThrows(IllegalArgumentException.class, () -> pdf.redactText(""));
        Assertions.assertEquals(3, count(pdf.extractAllText(), "Page"));
    }

    @Test
    public final void RedactRegions_RemovesABlock() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<h1>Title</h1><p>Body text</p>");
        PdfTextBlock title = pdf.getTextBlocks(0).get(0);
        Assertions.assertEquals("Title", title.getContents());

        RedactRegionsResult result = pdf.redactRegions(
                Collections.singletonList(title.getBoundingBox()), PageSelection.firstPage(), true);

        Assertions.assertTrue(result.isImageRedactionSupported());
        String text = pdf.extractAllText();
        Assertions.assertFalse(text.contains("Title"), text);
        Assertions.assertTrue(text.contains("Body text"), text);

        BufferedImage image = pdf.toBufferedImages().get(0);
        double scale = 96 / 72.0;
        Rectangle2D box = title.getBoundingBox();
        Assertions.assertEquals(Color.BLACK.getRGB(), image.getRGB((int) (box.getCenterX() * scale),
                image.getHeight() - (int) (box.getCenterY() * scale)));
    }

    @Test
    public final void RedactRegions_RemovesImageData() throws IOException {
        PdfDocument pdf = PdfDocument.fromImage(Collections.singletonList(getTestPath("/Data/iron.jpg")));
        List<byte[]> before = pdf.extractAllRawImages();
        pdf.redactRegions(Collections.singletonList(new Rectangle2D.Double(0, 0, 3000, 3000)),
                PageSelection.allPages(), true);
        for (byte[] image : pdf.extractAllRawImages()) {
            Assertions.assertTrue(before.stream().noneMatch(original -> Arrays.equals(original, image)));
        }
        Assertions.assertFalse(before.isEmpty());
        Assertions.assertThrows(IllegalArgumentException.class, () -> pdf.redactRegions(
                Collections.singletonList(new Rectangle2D.Double(0, 0, 0, 10)), PageSelection.allPages()));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.redactRegions(Collections.emptyList(), PageSelection.allPages()));
    }

    /** A one-page PDF that runs JavaScript when it is opened. */
    private static byte[] pdfWithJavaScript() {
        String[] objects = {
                "<</Type/Catalog/Pages 2 0 R/OpenAction<</S/JavaScript/JS(app.alert\\('hi'\\);)>>>>",
                "<</Type/Pages/Kids[3 0 R]/Count 1>>",
                "<</Type/Page/Parent 2 0 R/MediaBox[0 0 300 300]/Contents 4 0 R"
                        + "/Resources<</Font<</F1<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>>>>>>>",
                "<</Length 41>>stream\nBT /F1 18 Tf 50 200 Td (Harmless) Tj ET   \nendstream"};
        StringBuilder pdf = new StringBuilder("%PDF-1.7\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.length; i++) {
            offsets.add(pdf.length());
            pdf.append(i + 1).append(" 0 obj").append(objects[i]).append("endobj\n");
        }
        int xref = pdf.length();
        pdf.append("xref\n0 5\n0000000000 65535 f \n");
        offsets.forEach(offset -> pdf.append(String.format("%010d 00000 n \n", offset)));
        pdf.append("trailer<</Size 5/Root 1 0 R>>\nstartxref\n").append(xref).append("\n%%EOF");
        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    public final void Scan_FindsJavaScript_AndSanitizersRemoveIt() throws IOException {
        PdfDocument pdf = new PdfDocument(pdfWithJavaScript());
        PdfScanResult found = pdf.scan();
        Assertions.assertTrue(found.isDetected());
        Assertions.assertTrue(found.getRisks().toString().toLowerCase().contains("javascript"), found.getRisks().toString());

        PdfDocument svg = pdf.sanitizeWithSvg();
        Assertions.assertFalse(svg.scan().isDetected());
        Assertions.assertTrue(svg.extractAllText().contains("Harmless"));

        PdfDocument bitmap = pdf.sanitizeWithBitmap();
        Assertions.assertFalse(bitmap.scan().isDetected());
        Assertions.assertEquals(1, bitmap.getPagesInfo().size());
        Assertions.assertFalse(bitmap.extractAllText().contains("Harmless"));
        // the document itself does not change
        Assertions.assertTrue(pdf.scan().isDetected());
    }

    @Test
    public final void Scan_WithYaraFiles() throws IOException {
        Path match = Files.write(directory.resolve("match.yar"),
                "// finds every PDF\nrule IsPdf\n{\n strings:\n  $a = \"%PDF\"\n condition:\n  $a\n}\n"
                        .getBytes(StandardCharsets.UTF_8));
        Path other = Files.write(directory.resolve("other.yar"),
                "\uFEFFrule NeverFound { strings: $a = \"zz-not-there-zz\" condition: $a }".getBytes(StandardCharsets.UTF_8));
        Path empty = Files.write(directory.resolve("empty.yar"), " \n".getBytes(StandardCharsets.UTF_8));
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>x</p>");

        Assertions.assertEquals(Collections.singletonList("IsPdf"), pdf.scan(Arrays.asList(match, other)).getRisks());
        Assertions.assertFalse(pdf.scan(Collections.singletonList(other)).isDetected());
        Assertions.assertThrows(IllegalArgumentException.class, () -> pdf.scan(Collections.singletonList(empty)));
        Assertions.assertThrows(IllegalArgumentException.class, () -> pdf.scan(Collections.emptyList()));
    }
}
