package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.TestBase;
import com.ironsoftware.ironpdf.edit.ChangeTrackingModes;
import com.ironsoftware.ironpdf.internal.proto.PdfDocumentP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumConvertToPdfUAForScreenReaderRequestP;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class PdfDocumentApiTests extends TestBase {

    @Test
    public final void BuildScreenReaderRequest_LanguageTag_SendsSourceHtmlAsRawHtml() {
        // PDF-2302: Java sends the source HTML, so the request must say so or the engine tags everything /Artifact.
        com.ironsoftware.ironpdf.internal.proto.PdfDocumentP document =
                com.ironsoftware.ironpdf.internal.proto.PdfDocumentP.newBuilder().setDocumentId("doc-1").build();

        com.ironsoftware.ironpdf.internal.proto.PdfiumConvertToPdfUAForScreenReaderRequestP request =
                PdfDocument_Api.buildScreenReaderRequest(document, "<h1>Hei</h1>", "nb-NO");

        Assertions.assertTrue(request.getHtmlDomIsRawHtml());
        Assertions.assertTrue(request.hasLangTag());
        Assertions.assertEquals("nb-NO", request.getLangTag());
        Assertions.assertEquals("<h1>Hei</h1>", request.getHtmlDom());
        Assertions.assertEquals("doc-1", request.getDocument().getDocumentId());
    }

    @Test
    public final void ExplainLanguageTagFailure_OldEngineKeyZero_SaysEngineLacksLanguageTags() {
        // What an engine without lang_tag support returns for a language tag request.
        Exception_RemoteException old = new Exception_RemoteException(
                "The given key '0' was not present in the dictionary.", "System.Collections.Generic.KeyNotFoundException");

        RuntimeException explained = PdfDocument_Api.explainLanguageTagFailure(old);

        Assertions.assertTrue(explained instanceof IllegalStateException);
        Assertions.assertTrue(explained.getMessage().contains("does not support PDF/UA language tags"));
        Assertions.assertSame(old, explained.getCause());
    }

    @Test
    public final void ExplainNaturalLanguageFailure_OldEngineMissingNewMember_SaysWhichEngineItNeeds() {
        // What an engine without the PDF-2312 rows returns for NaturalLanguages.NorwegianBokmal_Norway (273).
        Exception_RemoteException old = new Exception_RemoteException(
                "The given key '273' was not present in the dictionary.", "System.Collections.Generic.KeyNotFoundException");

        RuntimeException explained = PdfDocument_Api.explainNaturalLanguageFailure(old, 273);

        Assertions.assertTrue(explained instanceof IllegalStateException);
        Assertions.assertTrue(explained.getMessage().contains("NaturalLanguages.NorwegianBokmal_Norway"));
        Assertions.assertTrue(explained.getMessage().contains(PdfDocument_Api.LANGUAGE_SUPPORT_ENGINE_VERSION));
        Assertions.assertSame(old, explained.getCause());
    }

    @Test
    public final void ExplainNaturalLanguageFailure_OlderMemberOrOtherError_IsUnchanged() {
        Exception_RemoteException olderMember = new Exception_RemoteException(
                "The given key '7' was not present in the dictionary.", "System.Collections.Generic.KeyNotFoundException");
        Exception_RemoteException otherError = new Exception_RemoteException(
                "Error while converting to PDF/UA version PDF/UA-1", "IronSoftware.Exceptions.IronSoftwareNativeException");

        Assertions.assertSame(olderMember, PdfDocument_Api.explainNaturalLanguageFailure(olderMember, 7));
        Assertions.assertSame(otherError, PdfDocument_Api.explainNaturalLanguageFailure(otherError, 273));
    }

    @Test
    public final void ExplainLanguageTagFailure_OtherError_IsUnchanged() {
        Exception_RemoteException other = new Exception_RemoteException("'nb_NO' is not a well-formed BCP-47 language tag.",
                "System.ArgumentException");

        Assertions.assertSame(other, PdfDocument_Api.explainLanguageTagFailure(other));
    }

    @Test
    public final void FromFileTest() throws IOException {
        InternalPdfDocument doc = PdfDocument_Api.fromFile(getTestFile("/Data/empty.pdf"));
    }

    @Test
    public final void FromBytesTest() throws IOException {
        InternalPdfDocument doc = PdfDocument_Api.fromBytes(
                Files.readAllBytes(Paths.get(getTestFile("/Data/empty.pdf"))));
    }


    @Test
    public final void GetBytesTest() throws IOException {
        InternalPdfDocument doc = PdfDocument_Api.fromFile(getTestFile("/Data/empty.pdf"));
        AssertNotNullOrEmpty(PdfDocument_Api.getBytes(doc,false));
    }

    @Test
    public final void GetBytesIncrementalTest() throws IOException {
        InternalPdfDocument doc = PdfDocument_Api.fromFile(getTestFile("/Data/empty.pdf"),"","", ChangeTrackingModes.ENABLE_CHANGE_TRACKING);
        AssertNotNullOrEmpty(PdfDocument_Api.getBytes(doc,true));
    }

    @Test
    public final void SaveAsTest() throws IOException {
        InternalPdfDocument doc = PdfDocument_Api.fromFile(getTestFile("/Data/empty.pdf"));
        PdfDocument_Api.saveAs(doc, "TestOutput/SaveAsTest.pdf");
    }

    @Test
    public final void ScreenReaderRequestFlagsSourceHtmlAsRawHtmlTest() {
        // PDF-2302: the engine tags renderHtmlAsPdfUA output from a structure-tree DOM. Java has no port of
        // the .NET HtmlStructTreeDOM transform, so it must send the source HTML flagged as raw HTML for the
        // engine to build the DOM. Unflagged, the engine reads the HTML as a DOM and tags all text as /Artifact.
        String html = "<html><body><h1>Title</h1><p>Body</p></body></html>";
        PdfDocumentP document = PdfDocumentP.newBuilder().setDocumentId("doc-1").build();

        PdfiumConvertToPdfUAForScreenReaderRequestP request =
                PdfDocument_Api.buildScreenReaderRequest(document, html, 0);

        Assertions.assertEquals("doc-1", request.getDocument().getDocumentId());
        Assertions.assertEquals(html, request.getHtmlDom());
        Assertions.assertEquals(0, request.getLang());
        Assertions.assertTrue(request.getHtmlDomIsRawHtml());
    }
}
