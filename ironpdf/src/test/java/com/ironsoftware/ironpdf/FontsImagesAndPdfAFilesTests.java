package com.ironsoftware.ironpdf;

import com.ironsoftware.ironpdf.edit.PageSelection;
import com.ironsoftware.ironpdf.font.FontTypes;
import com.ironsoftware.ironpdf.font.PdfFontInfo;
import com.ironsoftware.ironpdf.font.PdfFontType;
import com.ironsoftware.ironpdf.font.StandardFont;
import com.ironsoftware.ironpdf.headerfooter.TextHeaderFooter;
import com.ironsoftware.ironpdf.image.ToImageOptions;
import com.ironsoftware.ironpdf.render.ChromePdfRenderOptions;
import com.ironsoftware.ironpdf.security.SecurityOptions;
import com.ironsoftware.ironpdf.standard.*;
import com.ironsoftware.ironpdf.text.PdfTextBlock;
import com.ironsoftware.ironpdf.text.PdfTextSpan;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Fonts, text blocks, image options and files in PDF/A documents. Needs IronPdfEngine.
 */
public class FontsImagesAndPdfAFilesTests extends TestBase {

    @TempDir
    Path directory;

    private static PdfFontInfo first(PdfDocument pdf, PdfFontType type) {
        return pdf.getFonts().stream().filter(f -> f.getType() == type).findFirst().orElseThrow(AssertionError::new);
    }

    @Test
    public final void TextBlocks_ReferToTheFonts() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf(
                "<h1>Title</h1><p>H<sub>2</sub>O and <span style='color:#ff0000'>red</span></p>");
        List<PdfTextBlock> blocks = pdf.getTextBlocks(0);
        Assertions.assertEquals(2, blocks.size());
        Assertions.assertEquals("H2O and red", blocks.get(1).getContents().trim());
        PdfTextSpan red = blocks.get(1).getLines().get(0).getSpans().stream()
                .filter(s -> s.getContents().contains("red")).findFirst().orElseThrow(AssertionError::new);
        Assertions.assertEquals("#FF0000", red.getColor());
        Assertions.assertEquals(12, red.getFontSize(), 0.5);
        Assertions.assertTrue(pdf.getFonts().stream().anyMatch(f -> f.getObjectNumber() == red.getFontObjectNumber()));

        Assertions.assertTrue(PdfDocument.fromFile(getTestPath("/Data/emptyA4.pdf")).getTextBlocks(0).isEmpty());
        Assertions.assertThrows(RuntimeException.class, () -> pdf.getTextObjects(7));
    }

    @Test
    public final void UnembedFont_MakesTheDocumentSmaller() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Some text in a font</p>");
        int before = pdf.getBinaryData().length;
        PdfFontInfo font = first(pdf, PdfFontType.CID_FONT_TYPE2);
        Assertions.assertTrue(font.isEmbedded());

        Assertions.assertFalse(pdf.unembedFont(font.getObjectNumber()).isEmbedded());

        Assertions.assertTrue(pdf.getBinaryData().length < before);
        Assertions.assertThrows(IllegalArgumentException.class, () -> pdf.unembedFont(0));
        Assertions.assertThrows(RuntimeException.class, () -> pdf.unembedFont(99999));
    }

    @Test
    public final void ReplaceFont_EveryStandardFont() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Some text</p>");
        byte[] data = pdf.getBinaryData();
        for (StandardFont font : StandardFont.values()) {
            PdfDocument copy = new PdfDocument(data);
            long old = first(copy, PdfFontType.TYPE0).getObjectNumber();
            // these two fonts have no letters
            if (font == StandardFont.SYMBOL || font == StandardFont.ZAPF_DINGBATS) {
                Assertions.assertThrows(IllegalStateException.class, () -> copy.replaceFont(old, font));
            } else {
                Assertions.assertEquals(font.getFontName(), copy.replaceFont(old, font).getName());
            }
            Assertions.assertTrue(copy.extractAllText().contains("Some text"), font.getFontName());
        }
    }

    @Test
    public final void ReplaceFont_APartOfTheTextKeepsItsFont() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Some</p><p>\u0442\u0435\u043A\u0441\u0442</p>");
        PdfFontInfo font = first(pdf, PdfFontType.TYPE0);
        Assertions.assertEquals("Helvetica",
                pdf.replaceFont(font.getObjectNumber(), StandardFont.HELVETICA).getName());
        Assertions.assertTrue(pdf.getFonts().stream().anyMatch(f -> f.getName().equals(font.getName())));
        Assertions.assertTrue(pdf.extractAllText().contains("\u0442\u0435\u043A\u0441\u0442"));
    }

    /** The document already has the standard font, for a text header. */
    @Test
    public final void ReplaceFont_DoesNotReturnAFontThatWasThereBefore() throws IOException {
        for (String html : new String[]{"<p>\u0442\u0435\u043A\u0441\u0442</p>",
                "<p>Some</p><p>\u0442\u0435\u043A\u0441\u0442</p>"}) {
            PdfDocument pdf = PdfDocument.renderHtmlAsPdf(html);
            pdf.addTextHeader(new TextHeaderFooter() {{
                setCenterText("Header");
                setFont(FontTypes.getHelvetica());
            }});
            List<Long> before = pdf.getFonts().stream().map(PdfFontInfo::getObjectNumber).collect(Collectors.toList());
            Assertions.assertTrue(pdf.getFonts().stream().anyMatch(f -> f.getName().equals("Helvetica")),
                    pdf.getFonts().toString());
            long font = first(pdf, PdfFontType.TYPE0).getObjectNumber();
            if (html.contains("Some")) {
                PdfFontInfo replaced = pdf.replaceFont(font, StandardFont.HELVETICA);
                Assertions.assertEquals("Helvetica", replaced.getName());
                Assertions.assertFalse(before.contains(replaced.getObjectNumber()), replaced.toString());
            } else {
                Assertions.assertThrows(IllegalStateException.class,
                        () -> pdf.replaceFont(font, StandardFont.HELVETICA));
            }
        }
    }

    /** The second call uses the standard font that the first call added, so the document gets no new font. */
    @Test
    public final void ReplaceFont_OfTwoFontsWithTheSameStandardFont() throws IOException {
        String cyrillic = "\u0442\u0435\u043A\u0441\u0442";
        for (String latin : new String[]{"<p style='font-family:monospace'>Code</p>", ""}) {
            PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p style='font-family:serif'>Some</p><p style='font-family:serif'>"
                    + cyrillic + "</p>" + latin + "<p style='font-family:monospace'>" + cyrillic + "</p>");
            List<PdfFontInfo> fonts = pdf.getFonts().stream()
                    .filter(f -> f.getType() == PdfFontType.TYPE0).collect(Collectors.toList());
            Assertions.assertEquals(2, fonts.size(), fonts.toString());
            // the font of the text "Some" first
            long serif = pdf.getTextObjects(0).stream().filter(t -> t.getContents().contains("Some"))
                    .findFirst().orElseThrow(AssertionError::new).getFontObjectNumber();
            long mono = fonts.stream().map(PdfFontInfo::getObjectNumber).filter(n -> n != serif)
                    .findFirst().orElseThrow(AssertionError::new);

            PdfFontInfo helvetica = pdf.replaceFont(serif, StandardFont.HELVETICA);
            if (latin.isEmpty()) {
                Assertions.assertThrows(IllegalStateException.class,
                        () -> pdf.replaceFont(mono, StandardFont.HELVETICA));
            } else {
                PdfFontInfo second = pdf.replaceFont(mono, StandardFont.HELVETICA);
                Assertions.assertEquals("Helvetica", second.getName());
                Assertions.assertEquals(second.getObjectNumber(), pdf.getTextObjects(0).stream()
                        .filter(t -> t.getContents().contains("Code")).findFirst().orElseThrow(AssertionError::new)
                        .getFontObjectNumber());
                Assertions.assertEquals(helvetica.getObjectNumber(), second.getObjectNumber());
            }
        }
    }

    @Test
    public final void ReplaceFont_OfADescendantFontNamesTheCause() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Some text</p>");
        long descendant = first(pdf, PdfFontType.TYPE0).getDescendantFontObjectNumber();
        IllegalStateException e = Assertions.assertThrows(IllegalStateException.class,
                () -> pdf.replaceFont(descendant, StandardFont.HELVETICA));
        Assertions.assertTrue(e.getMessage().contains("descendant"), e.getMessage());
    }

    @Test
    public final void ReplaceAndEmbedFont_WithAFontFile() throws IOException {
        byte[] poppins = Files.readAllBytes(getTestPath("/Data/Poppins-Regular.ttf"));
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Some text</p>");

        PdfFontInfo replaced = pdf.replaceFont(first(pdf, PdfFontType.TYPE0).getObjectNumber(), poppins);

        Assertions.assertTrue(replaced.isEmbedded());
        Assertions.assertTrue(replaced.getName().contains("Poppins"), replaced.toString());
        // Poppins has another glyph order, so the text is not checked here (see the documentation of replaceFont)
        Assertions.assertTrue(pdf.embedFont(replaced.getObjectNumber(), poppins).isEmbedded());
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> pdf.embedFont(replaced.getObjectNumber(), new byte[0]));
    }

    private static PdfDocument form() throws IOException {
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setCreatePdfFormsFromHtml(true);
        return PdfDocument.renderHtmlAsPdf("<form><input type='text' name='a' value='start'></form>"
                + "<div style='background:#0000ff;height:200px'></div>", options);
    }

    @Test
    public final void Images_FlattenQualityAndColors() throws IOException {
        PdfDocument pdf = form();
        ToImageOptions options = new ToImageOptions();
        BufferedImage normal = pdf.toBufferedImages().get(0);
        options.setFlatten(true);
        BufferedImage flat = pdf.toBufferedImages(options).get(0);
        Assertions.assertEquals(normal.getWidth(), flat.getWidth());
        Assertions.assertEquals(1, pdf.getForm().getFields().getAllFields().size());

        options.setJpegQuality(100);
        File best = new File(pdf.toJpegImages(directory + "/best*.jpg", options).get(0));
        options.setJpegQuality(10);
        File small = new File(pdf.toJpegImages(directory + "/small*.jpg", options).get(0));
        Assertions.assertTrue(small.length() < best.length());

        File png = new File(pdf.toPngImages(directory + "/image*.png").get(0));
        for (BufferedImage image : Arrays.asList(normal, ImageIO.read(best), ImageIO.read(png))) {
            int blue = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                Color color = new Color(image.getRGB(image.getWidth() / 2, y));
                if (color.getBlue() > 240 && color.getRed() < 15 && color.getGreen() < 15) {
                    blue++;
                }
            }
            Assertions.assertEquals(200, blue, 4);
        }

        Path tiff = directory.resolve("pages.tiff");
        pdf.toMultiPageTiff(tiff, options);
        Assertions.assertTrue(Files.size(tiff) > 0);
    }

    @Test
    public final void Images_FlattenADocumentWithAPassword() throws IOException {
        PdfDocument pdf = form();
        SecurityOptions security = new SecurityOptions();
        security.setUserPassword("user");
        security.setOwnerPassword("owner");
        pdf.getSecurity().setSecurityOptions(security);
        ToImageOptions options = new ToImageOptions();
        options.setFlatten(true);

        PdfDocument opened = new PdfDocument(pdf.getBinaryData(), "user");

        Assertions.assertEquals(1, opened.toBufferedImages(options).size());
        opened.toMultiPageTiff(directory.resolve("pages.tiff"), options, PageSelection.allPages());
    }

    @Test
    public final void PdfA_WithFiles() throws IOException {
        String xml = "<?xml version='1.0' encoding='UTF-8'?><invoice>R\u00E9f 1</invoice>";
        EmbedFile invoice = new EmbedFile(xml.getBytes(StandardCharsets.UTF_8), EmbedFileType.XML);
        invoice.setEmbedFileName("factur-x.xml");
        invoice.setConformanceLevel(ConformanceLevel.BASIC);
        EmbedFile attachment = new EmbedFile(getTestPath("/Data/twoPages.pdf"));
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Invoice</p>");

        byte[] saved = pdf.convertToPdfA(PdfAVersions.PdfA3b, Arrays.asList(invoice, attachment)).getBinaryData();

        PdfDocument opened = new PdfDocument(saved);
        List<String> names = opened.getAttachment().getAttachments();
        Assertions.assertTrue(names.containsAll(Arrays.asList("factur-x.xml", "twoPages.pdf")), names.toString());
        Assertions.assertArrayEquals(xml.getBytes(StandardCharsets.UTF_8),
                opened.getAttachment().getAttachmentData("factur-x.xml"));
        String raw = new String(saved, StandardCharsets.ISO_8859_1);
        Assertions.assertTrue(raw.contains("<pdfaid:part>3</pdfaid:part>"));
        Assertions.assertTrue(raw.contains("urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#"));
        Assertions.assertTrue(raw.contains("BASIC"));
        Assertions.assertTrue(raw.contains("/AFRelationship"));
    }

    @Test
    public final void PdfA_AWrongFileDoesNotConvertTheDocument() throws IOException {
        PdfDocument pdf = PdfDocument.renderHtmlAsPdf("<p>Invoice</p>");
        List<EmbedFile> missing = Collections.singletonList(new EmbedFile(directory.resolve("missing.xml")));
        Assertions.assertThrows(IOException.class, () -> pdf.convertToPdfA(PdfAVersions.PdfA3b, missing));
        Assertions.assertFalse(new String(pdf.getBinaryData(), StandardCharsets.ISO_8859_1).contains("pdfaid:part"));
    }
}
