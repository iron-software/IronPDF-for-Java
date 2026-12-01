package com.ironsoftware.ironpdf;

import com.ironsoftware.ironpdf.standard.PdfUAVersions;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;

public class PdfATests extends TestBase {

    @Test
    public final void PdfATest() throws IOException {
        PdfDocument doc = PdfDocument.fromFile(getTestPath("/Data/google.pdf"));

        int originalBytesSize = doc.getBinaryData().length;

        int pdfAByteSize = doc.convertToPdfA().getBinaryData().length;

        Assertions.assertTrue(originalBytesSize != pdfAByteSize);
    }

    @Test
    public final void PdfATest_PDF_1825() throws IOException {
        //PDF-1825
        PdfDocument doc = PdfDocument.fromFile(getTestPath("/Data/google.pdf"));

        byte[] pdfAByte = doc.convertToPdfA().getBinaryData();
        String rawString = new String(pdfAByte, StandardCharsets.UTF_8);
        Assertions.assertTrue(rawString.toString().contains("<pdfaid:part>3</pdfaid:part>"));
    }


    @Test
    public final void PdfUATest() throws IOException {
        PdfDocument doc = PdfDocument.fromFile(getTestPath("/Data/google.pdf"));

        int originalBytesSize = doc.getBinaryData().length;

        int pdfUAByteSize = doc.convertToPdfUA(NaturalLanguages.English).getBinaryData().length;

        Assertions.assertTrue(originalBytesSize != pdfUAByteSize);
    }

    @Test
    public final void PdfUA1WithVersionTest() throws IOException {
        PdfDocument doc = PdfDocument.fromFile(getTestPath("/Data/google.pdf"));

        int originalBytesSize = doc.getBinaryData().length;

        int pdfUAByteSize = doc.convertToPdfUA(NaturalLanguages.English, PdfUAVersions.PdfUA1).getBinaryData().length;

        Assertions.assertTrue(originalBytesSize != pdfUAByteSize);
    }

    @Test
    public final void PdfUA2WithVersionTest() throws IOException {
        PdfDocument doc = PdfDocument.fromFile(getTestPath("/Data/google.pdf"));

        int originalBytesSize = doc.getBinaryData().length;

        int pdfUAByteSize = doc.convertToPdfUA(NaturalLanguages.English, PdfUAVersions.PdfUA2).getBinaryData().length;

        Assertions.assertTrue(originalBytesSize != pdfUAByteSize);
    }

    // PDF-2312 / PDF-1531: the document language written to the catalog /Lang entry.

    private static final String LANG_HTML = "<h1>Vedtak om barnehageplass</h1><p>Soknaden er mottatt.</p>";

    // Reads /Lang from the object the trailer's /Root points at, so a /Lang on a structure element (or anywhere
    // else in the file) cannot stand in for the catalog entry.
    private static String catalogLang(byte[] pdfBytes) {
        String text = new String(pdfBytes, StandardCharsets.ISO_8859_1);
        java.util.regex.Matcher root = java.util.regex.Pattern.compile("/Root\\s+(\\d+)\\s+(\\d+)\\s+R").matcher(text);
        String num = null, gen = null;
        while (root.find()) {
            num = root.group(1);
            gen = root.group(2);
        }
        Assertions.assertNotNull(num, "The saved PDF has no /Root reference.");
        java.util.regex.Matcher catalog = java.util.regex.Pattern.compile(
                "(?<![0-9])" + num + "\\s+" + gen + "\\s+obj\\b(.*?)\\bendobj", java.util.regex.Pattern.DOTALL).matcher(text);
        String body = null;
        while (catalog.find()) {
            body = catalog.group(1);
        }
        Assertions.assertNotNull(body, "The catalog object was not found as a plain object (is it in an object stream?).");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/Lang\\s*\\(([^)]*)\\)").matcher(body);
        return m.find() ? m.group(1) : null;
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"NorwegianBokmal_Norway,nb-NO", "Polish,pl", "Hebrew_Israel,he-IL"})
    public final void PdfUA_NewNaturalLanguage_WritesCatalogLang(NaturalLanguages language, String expected) throws IOException {
        PdfDocument doc = PdfDocument.renderHtmlAsPdf(LANG_HTML);

        doc.convertToPdfUA(language);

        Assertions.assertEquals(expected, catalogLang(doc.getBinaryData()));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource(value = {"PdfUA1|nb-NO|nb-NO", "PdfUA2|sr-Latn-RS|sr-Latn-RS", "PdfUA1|' fi '|fi"},
            delimiter = '|')
    public final void PdfUA_LanguageTag_WritesCatalogLang(PdfUAVersions version, String tag, String expected) throws IOException {
        PdfDocument doc = PdfDocument.renderHtmlAsPdf(LANG_HTML);

        doc.convertToPdfUA(tag, version);

        Assertions.assertEquals(expected, catalogLang(doc.getBinaryData()));
    }

    @Test
    public final void PdfUA_SaveAsPdfUA_LanguageTag_WritesCatalogLang() throws IOException {
        Path path = Paths.get("TestOutput", "PdfATests.PdfUA_SaveAsPdfUA_LanguageTag_WritesCatalogLang.pdf");
        java.nio.file.Files.createDirectories(path.getParent());
        PdfDocument.renderHtmlAsPdf(LANG_HTML).saveAsPdfUA(path.toString(), "nb-NO");

        Assertions.assertEquals("nb-NO", catalogLang(java.nio.file.Files.readAllBytes(path)));
    }

    @Test
    public final void PdfUA_MalformedLanguageTag_ThrowsAndLeavesDocumentUntouched() throws IOException {
        PdfDocument doc = PdfDocument.renderHtmlAsPdf(LANG_HTML);

        Assertions.assertThrows(IllegalArgumentException.class, () -> doc.convertToPdfUA("nb_NO"));
        Assertions.assertNull(catalogLang(doc.getBinaryData()));
    }

    @Test
    public final void RenderHtmlAsPdfUA_NewNaturalLanguage_WritesCatalogLangAndTagsContent() {
        PdfDocument doc = PdfDocument.renderHtmlAsPdfUA(LANG_HTML, NaturalLanguages.NorwegianNynorsk);
        byte[] bytes = doc.getBinaryData();

        Assertions.assertEquals("nn", catalogLang(bytes));
        // The heading and paragraph must be tagged, not left as /Artifact (PDF-2302, IronPolyglot#85).
        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        Assertions.assertTrue(java.util.regex.Pattern.compile("/S\\s*/H1\\b").matcher(text).find(), "H1 not tagged");
        Assertions.assertTrue(java.util.regex.Pattern.compile("/S\\s*/P\\b").matcher(text).find(), "P not tagged");
    }

    @Test
    public final void RenderHtmlAsPdfUA_LanguageTag_WritesCatalogLangAndTagsContent() {
        PdfDocument doc = PdfDocument.renderHtmlAsPdfUA(LANG_HTML, "nn-NO");
        byte[] bytes = doc.getBinaryData();

        Assertions.assertEquals("nn-NO", catalogLang(bytes));
        // The heading and paragraph must be tagged, not left as /Artifact (PDF-2302).
        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        Assertions.assertTrue(java.util.regex.Pattern.compile("/S\\s*/H1\\b").matcher(text).find(), "H1 not tagged");
        Assertions.assertTrue(java.util.regex.Pattern.compile("/S\\s*/P\\b").matcher(text).find(), "P not tagged");
    }

    @Test
    public final void RenderHtmlAsPdfUA_MalformedLanguageTag_Throws() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> PdfDocument.renderHtmlAsPdfUA(LANG_HTML, ""));
    }
}
