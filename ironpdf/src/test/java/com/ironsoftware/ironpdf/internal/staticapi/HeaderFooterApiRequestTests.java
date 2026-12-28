package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.headerfooter.HtmlHeaderFooter;
import com.ironsoftware.ironpdf.internal.proto.ChromeAddHtmlHeaderFooterRequestP;
import com.ironsoftware.ironpdf.internal.proto.ChromeHtmlHeaderFooterP;
import com.ironsoftware.ironpdf.internal.proto.PdfDocumentP;
import com.ironsoftware.ironpdf.render.CssMediaType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Collections;
import java.util.stream.Stream;

/**
 * HtmlHeaderFooter.setEnableJavaScript reaches the engine request (ChromeHtmlHeaderFooterP.enable_java_script).
 * Builds the request only, so it needs no engine.
 */
public class HeaderFooterApiRequestTests {

    static Stream<Arguments> values() {
        return Stream.of(Arguments.of((Boolean) null), Arguments.of(true), Arguments.of(false));
    }

    private static ChromeHtmlHeaderFooterP build(Boolean enableJavaScript, boolean isHeader) {
        InternalPdfDocument doc = new InternalPdfDocument(PdfDocumentP.newBuilder().setDocumentId("doc").build());
        HtmlHeaderFooter hf = new HtmlHeaderFooter("<p>x</p>");
        hf.setEnableJavaScript(enableJavaScript);
        ChromeAddHtmlHeaderFooterRequestP req = HeaderFooter_Api.setAddHtmlHeaderFooterRequest(doc, hf, 1,
                Collections.singletonList(0), 0, 0, 0, 0, CssMediaType.PRINT, "", "", isHeader);
        return isHeader ? req.getOptions().getHtmlHeader() : req.getOptions().getHtmlFooter();
    }

    @ParameterizedTest
    @MethodSource("values")
    public void header_EnableJavaScript_IsSentOnlyWhenSet(Boolean enableJavaScript) {
        ChromeHtmlHeaderFooterP header = build(enableJavaScript, true);

        Assertions.assertEquals(enableJavaScript != null, header.hasEnableJavaScript());
        if (enableJavaScript != null)
            Assertions.assertEquals(enableJavaScript, header.getEnableJavaScript());
    }

    @ParameterizedTest
    @MethodSource("values")
    public void footer_EnableJavaScript_IsSentOnlyWhenSet(Boolean enableJavaScript) {
        ChromeHtmlHeaderFooterP footer = build(enableJavaScript, false);

        Assertions.assertEquals(enableJavaScript != null, footer.hasEnableJavaScript());
        if (enableJavaScript != null)
            Assertions.assertEquals(enableJavaScript, footer.getEnableJavaScript());
    }

    @org.junit.jupiter.api.Test
    public void htmlHeaderFooter_EnableJavaScript_DefaultsToNull() {
        Assertions.assertNull(new HtmlHeaderFooter().getEnableJavaScript());
    }
}
