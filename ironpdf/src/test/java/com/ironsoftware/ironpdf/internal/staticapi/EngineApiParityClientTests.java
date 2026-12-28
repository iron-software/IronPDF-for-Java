package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.image.ToImageOptions;
import com.ironsoftware.ironpdf.internal.proto.PdfiumEmbedFileToPdfARequestStreamP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumTextObjectP;
import com.ironsoftware.ironpdf.redaction.RedactRegionsResult;
import com.ironsoftware.ironpdf.standard.*;
import com.ironsoftware.ironpdf.text.PdfTextBlock;
import com.ironsoftware.ironpdf.text.PdfTextObject;
import com.ironsoftware.ironpdf.text.TextStructureBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tests without IronPdfEngine for redaction, text blocks, PDF/A files and image options.
 */
public class EngineApiParityClientTests {

    private static PdfTextObject text(String contents, double x, double y, double size, String color, long font) {
        return new PdfTextObject(contents, 0,
                new Rectangle2D.Double(x, y - size * 0.2, contents.length() * size * 0.5, size * 0.9),
                color, size, font, new AffineTransform(1, 0, 0, 1, x, y));
    }

    private static PdfTextObject text(String contents, double x, double y, double size) {
        return text(contents, x, y, size, "#000000", 4);
    }

    private static List<String> contents(PdfTextObject... objects) {
        return TextStructureBuilder.build(Arrays.asList(objects)).stream()
                .map(PdfTextBlock::getContents).collect(Collectors.toList());
    }

    @Test
    public void TextBlocks_LinesAndParagraphs() {
        Assertions.assertEquals(Arrays.asList("line one\nline two", "second paragraph"), contents(
                text("second paragraph", 10, 600, 12), text("line two", 10, 686, 12),
                text("one", 34, 700, 12), text("line ", 10, 700, 12)));
        Assertions.assertEquals(Collections.emptyList(), contents(text("", 10, 700, 12)));
    }

    @Test
    public void TextBlocks_SubscriptStaysOnItsLine() {
        Assertions.assertEquals(Collections.singletonList("H2O"),
                contents(text("H", 10, 700, 12), text("2", 16, 697, 8), text("O", 20, 700, 12)));
    }

    @Test
    public void TextBlocks_RotatedTextIsLast() {
        PdfTextObject side = new PdfTextObject("side", 0, new Rectangle2D.Double(1, 750, 12, 24), "#000000", 12, 4,
                new AffineTransform(0, 1, -1, 0, 5, 750));
        Assertions.assertEquals(Arrays.asList("body", "side"), contents(side, text("body", 10, 700, 12)));
    }

    @Test
    public void TextBlocks_SpansAndBoundingBox() {
        PdfTextBlock block = TextStructureBuilder.build(Arrays.asList(text("a", 10, 700, 10), text("b", 15, 700, 10),
                text("c", 20, 700, 10, "#FF0000", 4), text("d", 25, 700, 10, "#FF0000", 9))).get(0);
        Assertions.assertEquals(Arrays.asList("ab", "c", "d"), block.getLines().get(0).getSpans().stream()
                .map(s -> s.getContents()).collect(Collectors.toList()));
        Assertions.assertEquals(new Rectangle2D.Double(10, 698, 20, 9), block.getBoundingBox());
        // the caller cannot change the block
        block.getBoundingBox().x = 99;
        Assertions.assertEquals(10, block.getBoundingBox().x);
    }

    @Test
    public void ToTextObject_FontSize() {
        PdfTextObject object = Text_Api.toTextObject(PdfiumTextObjectP.newBuilder().setContents("x")
                .setLeft(10).setRight(30).setTop(20).setBottom(12).setMatrixA(0.75).setMatrixD(0.75)
                .setFontSize(16).setFontObjNum(5).build());
        Assertions.assertEquals(new Rectangle2D.Double(10, 12, 20, 8), object.getBoundingBox());
        Assertions.assertEquals(12, object.getEffectiveFontSize(), 1e-9);
        Assertions.assertEquals(5, object.getFontObjectNumber());
        // an engine that does not send the font size
        Assertions.assertEquals(12, Text_Api.toTextObject(PdfiumTextObjectP.getDefaultInstance()).getFontSize());
    }

    @Test
    public void Redaction_TriesEveryPageBeforeItThrows() {
        List<Integer> done = new ArrayList<>();
        RuntimeException e = Assertions.assertThrows(RuntimeException.class, () ->
                Redaction_Api.runForEachPage(Arrays.asList(0, 1, 2), "The text", page -> {
                    if (page == 1) {
                        throw new IllegalStateException("broken page");
                    }
                    done.add(page);
                }));
        Assertions.assertEquals(Arrays.asList(0, 2), done);
        Assertions.assertTrue(e.getMessage().contains("page 1: broken page"), e.getMessage());
    }

    @Test
    public void Redaction_UnredactedImagesAreDescribed() {
        Assertions.assertNull(new RedactRegionsResult(true, 0, Collections.emptyList(), 1).describeUnredactedImages());
        Assertions.assertTrue(new RedactRegionsResult(true, 2, Arrays.asList(0, 3), 0)
                .describeUnredactedImages().contains("2 image(s) on page(s) [0, 3]"));
        Assertions.assertTrue(new RedactRegionsResult(false, 0, Collections.emptyList(), 0)
                .describeUnredactedImages().contains("too old"));
    }

    @Test
    public void WebSecurityWarning() {
        Assertions.assertNull(Access.getWebSecurityWarning(null, false));
        Assertions.assertNull(Access.getWebSecurityWarning("false", false));
        Assertions.assertNull(Access.getWebSecurityWarning("true", true));
        Assertions.assertTrue(Access.getWebSecurityWarning("True", false).contains("renders with web security off"));
        Assertions.assertTrue(Access.getWebSecurityWarning("true", null).contains("older than the setting"));
    }

    @Test
    public void Chunk_DoesNotCutAnEmoji() {
        String input = "ab\uD83D\uDE00c\r\nd";
        StringBuilder joined = new StringBuilder();
        for (Iterator<char[]> it = Utils_Util.chunk(input.toCharArray(), 3); it.hasNext(); ) {
            String part = new String(it.next());
            Assertions.assertEquals(part, new String(part.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    java.nio.charset.StandardCharsets.UTF_8));
            joined.append(part);
        }
        Assertions.assertEquals(input, joined.toString());
        Assertions.assertFalse(Utils_Util.chunk(new char[0], 3).hasNext());
    }

    // region PDF/A files

    @TempDir
    Path directory;

    private EmbedFile file(String name) throws IOException {
        return new EmbedFile(Files.write(directory.resolve(name), new byte[]{1, 2}));
    }

    @Test
    public void EmbedFiles_XmlDefaults() throws IOException {
        List<PdfAEmbed_Api.ResolvedFile> files = PdfAEmbed_Api.resolve(PdfAVersions.PdfA3b,
                Arrays.asList(file("invoice.xml"), new EmbedFile(new byte[]{7}, EmbedFileType.PNG)));

        PdfiumEmbedFileToPdfARequestStreamP.InfoP xml = files.get(0).info;
        Assertions.assertEquals("invoice.xml", xml.getEmbedFileName());
        Assertions.assertArrayEquals(new byte[]{1, 2}, files.get(0).content);
        Assertions.assertEquals(4, xml.getConformLvlIdx());
        Assertions.assertEquals(3, xml.getSchNamespaceIdx());
        Assertions.assertEquals(1, xml.getSchPrefixIdx());
        Assertions.assertEquals(0, xml.getPropVeridx());
        Assertions.assertEquals(0, xml.getAfRelIdx());

        PdfiumEmbedFileToPdfARequestStreamP.InfoP png = files.get(1).info;
        Assertions.assertEquals("untitledPNG.png", png.getEmbedFileName());
        Assertions.assertEquals(0, png.getConformLvlIdx());
        Assertions.assertEquals(4, png.getAfRelIdx());
    }

    @Test
    public void EmbedFiles_Configuration() throws IOException {
        EmbedFile file = file("a.XML");
        file.setEmbedFileName("factur-x");
        file.setAfDesc("the invoice");
        file.setAfRelationship(AFRelationship.DATA);
        file.setConformanceLevel(ConformanceLevel.EXTENDED);
        file.setSchemaNamespace(SchemaNamespace.ZUGFERD2);
        file.setSchemaPrefix(SchemaPrefix.ZF);
        file.setPropertyVersion(PropertyVersion.V2P0);

        PdfiumEmbedFileToPdfARequestStreamP.InfoP info = PdfAEmbed_Api.resolve(
                PdfAVersions.PdfA4f, Collections.singletonList(file)).get(0).info;

        Assertions.assertEquals(PdfiumEmbedFileToPdfARequestStreamP.InfoP.newBuilder().setEmbedFileName("factur-x.xml")
                .setAfDesc("the invoice").setAfRelIdx(1).setConformLvlIdx(6).setSchNamespaceIdx(1).setSchPrefixIdx(0)
                .setPropVeridx(3).build(), info);
    }

    @Test
    public void EmbedFiles_WrongInput() throws IOException {
        EmbedFile xml = file("a.xml");
        Assertions.assertThrows(IllegalArgumentException.class, () -> file("a.txt"));
        for (PdfAVersions version : new PdfAVersions[]{PdfAVersions.PdfA1b, PdfAVersions.PdfA2b, PdfAVersions.PdfA4}) {
            Assertions.assertThrows(IllegalArgumentException.class,
                    () -> PdfAEmbed_Api.resolve(version, Collections.singletonList(xml)));
        }
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> PdfAEmbed_Api.resolve(PdfAVersions.PdfA3b, Arrays.asList(xml, xml)));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> PdfAEmbed_Api.resolve(PdfAVersions.PdfA3b, Arrays.asList(xml, file("b.xml"))));
        EmbedFile missing = new EmbedFile(directory.resolve("missing.pdf"));
        Assertions.assertThrows(IOException.class,
                () -> PdfAEmbed_Api.resolve(PdfAVersions.PdfA3b, Collections.singletonList(missing)));
        Assertions.assertTrue(PdfAEmbed_Api.resolve(PdfAVersions.PdfA1b, Collections.emptyList()).isEmpty());
    }

    // endregion

    // region image files

    @Test
    public void WriteImage_JpegQualityAndAlpha() throws IOException {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 64 * 64; i++) {
            image.setRGB(i % 64, i / 64, 0xFF000000 | (i * 7919));
        }
        File file = directory.resolve("image.jpg").toFile();
        Image_Api.writeImage(image, "jpg", file, 100);
        long best = file.length();
        // overwrites the longer file
        Image_Api.writeImage(image, "JPEG", file, 10);
        Assertions.assertTrue(file.length() < best);
        Assertions.assertEquals(64, ImageIO.read(file).getWidth());

        // transparent pixels become white, not black
        Image_Api.writeImage(new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB), "jpg", file, 75);
        Assertions.assertEquals(Color.WHITE.getRGB(), ImageIO.read(file).getRGB(4, 4));
    }

    @Test
    public void WriteImage_UnknownTypeIsAnError() {
        Assertions.assertThrows(IOException.class, () -> Image_Api.writeImage(
                new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "nope", directory.resolve("x").toFile(), 75));
    }

    @Test
    public void ToImageOptions_JpegQualityRange() {
        ToImageOptions options = new ToImageOptions();
        Assertions.assertEquals(75, options.getJpegQuality());
        Assertions.assertThrows(IllegalArgumentException.class, () -> options.setJpegQuality(0));
        Assertions.assertThrows(IllegalArgumentException.class, () -> options.setJpegQuality(101));
    }

    // endregion
}
