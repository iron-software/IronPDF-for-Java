package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.IronPdfEngineConnection;
import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfSignatureP;
import com.ironsoftware.ironpdf.render.ChromePdfRenderOptions;
import com.ironsoftware.ironpdf.signature.Signature;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Engine-free tests for the 2026.12 client changes: the timestamp credential rule, the console-message request
 * flag and dispatch, and the ink stroke checks.
 */
public class Release2026_12ClientTests {

    private static Signature signature(String username, String password) {
        Signature signature = new Signature(new byte[]{1}, "pw");
        signature.setTimeStampUrl("https://tsa.example.com");
        signature.setTimeStampUsername(username);
        signature.setTimeStampPassword(password);
        return signature;
    }

    @Test
    public void timestampCredentials_GoIntoTheSaveDescriptor() {
        PdfiumPdfSignatureP proto = Signature_Converter.toProto(signature("user", "secret"), Instant.EPOCH);

        Assertions.assertTrue(proto.hasTimestampUsername());
        Assertions.assertEquals("user", proto.getTimestampUsername());
        Assertions.assertEquals("secret", proto.getTimestampPassword());
    }

    @Test
    public void timestampCredentials_BlankUserNameSendsNothing_MissingPasswordSendsEmpty() {
        Assertions.assertNull(Signature_Converter.timeStampCredentials(signature("   ", "x")));
        Assertions.assertNull(Signature_Converter.timeStampCredentials(signature(null, "x")));
        Assertions.assertArrayEquals(new String[]{"user", ""},
                Signature_Converter.timeStampCredentials(signature("user", null)));

        PdfiumPdfSignatureP proto = Signature_Converter.toProto(signature("", "x"), Instant.EPOCH);
        Assertions.assertFalse(proto.hasTimestampUsername());
        Assertions.assertFalse(proto.hasTimestampPassword());
    }

    @Test
    public void timestampCredentials_WarnOncePerNonHttpsUrl() {
        String url = "http://tsa-" + System.nanoTime() + ".example.com";
        Assertions.assertTrue(Signature_Converter.warnIfTimeStampCredentialsInsecure(url));
        Assertions.assertFalse(Signature_Converter.warnIfTimeStampCredentialsInsecure(url));
        Assertions.assertFalse(Signature_Converter.warnIfTimeStampCredentialsInsecure("https://tsa.example.com"));
        // No URL: no timestamp server is called, so there is nothing to warn about.
        Assertions.assertFalse(Signature_Converter.warnIfTimeStampCredentialsInsecure(null));
        Assertions.assertFalse(Signature_Converter.warnIfTimeStampCredentialsInsecure("  "));
    }

    @Test
    public void consoleMessages_AreRequestedOnlyWithAListener() {
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        Assertions.assertFalse(Render_Converter.toProto(options).getCaptureJavascriptMessages());

        options.setJavascriptMessageListener(message -> { });
        Assertions.assertTrue(Render_Converter.toProto(options).getCaptureJavascriptMessages());
    }

    @Test
    public void consoleMessages_AreDispatchedInOrder_AndAListenerExceptionIsSwallowed() {
        List<String> received = new ArrayList<>();
        ChromePdfRenderOptions options = new ChromePdfRenderOptions();
        options.setJavascriptMessageListener(received::add);
        com.ironsoftware.ironpdf.internal.proto.PdfDocumentResultP result =
                com.ironsoftware.ironpdf.internal.proto.PdfDocumentResultP.newBuilder()
                        .addJavascriptMessages("one").addJavascriptMessages("two").build();

        Render_Api.dispatchJavascriptMessages(Collections.singletonList(result), options);
        Assertions.assertEquals(Arrays.asList("one", "two"), received);

        // A throw on one message does not drop the messages after it.
        List<String> afterFailure = new ArrayList<>();
        options.setJavascriptMessageListener(message -> {
            afterFailure.add(message);
            if (message.equals("one")) {
                throw new IllegalStateException("listener failure");
            }
        });
        Render_Api.dispatchJavascriptMessages(Collections.singletonList(result), options);
        Assertions.assertEquals(Arrays.asList("one", "two"), afterFailure);

        options.setJavascriptMessageListener(message -> {
            throw new IllegalStateException("listener failure");
        });
        Assertions.assertDoesNotThrow(() -> Render_Api.dispatchJavascriptMessages(Collections.singletonList(result), options));
        Assertions.assertDoesNotThrow(() -> Render_Api.dispatchJavascriptMessages(Collections.singletonList(result), null));
    }

    @Test
    public void inkStrokes_ValidationAndStrokeWidthRulesMatchTheDotNetClient() {
        Assertions.assertDoesNotThrow(() -> Annotation_Api.validateInkStrokes(
                Collections.singletonList(Collections.singletonList(new Point2D.Float(0, 0)))));
        Assertions.assertDoesNotThrow(() -> Annotation_Api.validateInkStrokes(
                Collections.singletonList(Collections.singletonList(new Point2D.Float(1e9f, -1e9f)))));
        Assertions.assertThrows(IllegalArgumentException.class, () -> Annotation_Api.validateInkStrokes(
                Collections.singletonList(Collections.singletonList(new Point2D.Double(Double.POSITIVE_INFINITY, 0)))));
        IllegalArgumentException empty = Assertions.assertThrows(IllegalArgumentException.class,
                () -> Annotation_Api.validateInkStrokes(Arrays.asList(
                        Collections.singletonList(new Point2D.Float(0, 0)), Collections.<Point2D>emptyList())));
        Assertions.assertTrue(empty.getMessage().contains("stroke 1 has no points"), empty.getMessage());
        Assertions.assertThrows(IllegalArgumentException.class, () -> Annotation_Api.validateInkStrokes(null));

        Assertions.assertEquals(1f, Annotation_Api.effectiveInkStrokeWidth(0f));
        Assertions.assertEquals(1f, Annotation_Api.effectiveInkStrokeWidth(-1f));
        Assertions.assertEquals(2.5f, Annotation_Api.effectiveInkStrokeWidth(2.5f));
        Assertions.assertThrows(IllegalArgumentException.class, () -> Annotation_Api.effectiveInkStrokeWidth(2e9f));
    }

    @Test
    public void indexRangeCheck_NamesTheIndexAndTheRange() {
        Annotation_Api.checkIndexInRange("Page index", 0, 1, "the document", "page(s)");
        Annotation_Api.checkIndexInRange("Page index", 2, 3, "the document", "page(s)");
        IllegalArgumentException past = Assertions.assertThrows(IllegalArgumentException.class,
                () -> Annotation_Api.checkIndexInRange("Page index", 3, 3, "the document", "page(s)"));
        Assertions.assertEquals("Page index 3 is out of range: the document has 3 page(s). Use 0 to 2.",
                past.getMessage());
        IllegalArgumentException none = Assertions.assertThrows(IllegalArgumentException.class,
                () -> Annotation_Api.checkIndexInRange("Annotation index", 0, 0, "page 0", "annotation(s)"));
        Assertions.assertEquals("Annotation index 0 is out of range: page 0 has 0 annotation(s).", none.getMessage());
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> Annotation_Api.checkIndexInRange("Page index", -1, 3, "the document", "page(s)"));
    }

    @Test
    public void connectionErrors_NameTheConfiguredEngine_WithoutTheToken() {
        boolean deprecated = Setting_Api.useDeprecatedConnectionSettings;
        IronPdfEngineConnection mode = Setting_Api.connectionMode;
        try {
            Setting_Api.useDeprecatedConnectionSettings = false;
            Setting_Api.connectionMode = IronPdfEngineConnection.configure()
                    .withHostPort("pdf-engine.example.com", 44444).withAuthToken("secret-token");
            String target = Access.describeConnectionTarget();
            Assertions.assertTrue(target.contains("pdf-engine.example.com"), target);
            Assertions.assertTrue(target.contains("44444"), target);
            Assertions.assertFalse(target.contains("127.0.0.1"), target);
            Assertions.assertFalse(target.contains("secret-token"), target);
        } finally {
            Setting_Api.useDeprecatedConnectionSettings = deprecated;
            Setting_Api.connectionMode = mode;
        }
    }

    @Test
    public void inkColorCodes_ThreeSixOrEightHexDigits_OptionalHash_Trimmed() {
        Assertions.assertNull(Annotation_Api.normalizeInkColorCode(null));
        Assertions.assertNull(Annotation_Api.normalizeInkColorCode("   "));
        Assertions.assertEquals("#80FF0000", Annotation_Api.normalizeInkColorCode(" #80FF0000 "));
        Assertions.assertEquals("fff", Annotation_Api.normalizeInkColorCode("fff"));
        for (String bad : Arrays.asList("#FFFF", "#FFFFF", "#FFFFFFF", "#FFFFFFFFF", "red", "##0000FF", "#00 0FF",
                "#-10000")) {
            IllegalArgumentException e = Assertions.assertThrows(IllegalArgumentException.class,
                    () -> Annotation_Api.normalizeInkColorCode(bad), bad);
            Assertions.assertTrue(e.getMessage().contains("is not valid"), e.getMessage());
        }
    }
}
