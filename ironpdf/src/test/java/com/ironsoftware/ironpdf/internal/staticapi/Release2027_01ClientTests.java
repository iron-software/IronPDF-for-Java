package com.ironsoftware.ironpdf.internal.staticapi;

import com.google.protobuf.ByteString;
import com.ironsoftware.ironpdf.annotation.LinkAnnotation;
import com.ironsoftware.ironpdf.annotation.LinkTargetType;
import com.ironsoftware.ironpdf.internal.proto.BytesResultStreamP;
import com.ironsoftware.ironpdf.internal.proto.EmptyP;
import com.ironsoftware.ironpdf.internal.proto.EmptyResultP;
import com.ironsoftware.ironpdf.internal.proto.IronPdfServiceGrpc;
import com.ironsoftware.ironpdf.internal.proto.PdfDocumentP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetBinaryDataRequestStreamP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetVerifiedSignatureRequestStreamP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetVerifySignatureResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfAnnotationP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfLinkAnnotationP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfTextAnnotationP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumVerifiedSignatureCollectionP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumWrappedPdfAnnotationP;
import com.ironsoftware.ironpdf.internal.proto.Rectangle;
import com.ironsoftware.ironpdf.internal.proto.RemoteExceptionP;
import com.ironsoftware.ironpdf.signature.SignatureManager;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Engine-free tests for the 2027.1 client changes: link addresses, link targets, the link list and a failed
 * signature verification.
 */
public class Release2027_01ClientTests {

    @ParameterizedTest
    @ValueSource(strings = {"https://ironpdf.com", "mailto:support@example.com", "tel:+123", "HTTP://EXAMPLE.COM"})
    public void linkUri_Accepted(String uri) {
        LinkAnnotation link = new LinkAnnotation(0, "  " + uri + " ");
        Assertions.assertEquals(uri, link.getUri());
        Assertions.assertEquals(LinkTargetType.URI, link.getTargetType());
        Assertions.assertEquals(-1, link.getDestinationPageIndex());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "www.example.com", "//server/share", "\\\\server\\share", "C:\\file.pdf",
            "page.html", "1http://x", "javascript:alert(1)", " JavaScript:alert(1)", "vbscript:x", "data:text/html,x",
            "file:///etc/passwd", "x-ironpdf-goto-page:1,0,0,0,0,0,0,0", "java\nscript:alert(1)"})
    public void linkUri_Refused(String uri) {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new LinkAnnotation(0, uri));
    }

    @Test
    public void linkUri_NullIsRefused() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new LinkAnnotation(0, (String) null));
    }

    @Test
    public void linkTarget_LastSetterWins() {
        LinkAnnotation link = new LinkAnnotation(0, 3);
        Assertions.assertEquals(LinkTargetType.PAGE, link.getTargetType());
        Assertions.assertEquals("Link on page 0 -> page 3: ", link.toString());

        link.setUri("https://a.com");
        Assertions.assertEquals(LinkTargetType.URI, link.getTargetType());
        Assertions.assertEquals("Link on page 0 -> https://a.com: ", link.toString());

        link.setDestinationPageIndex(1);
        Assertions.assertEquals(LinkTargetType.PAGE, link.getTargetType());
        Assertions.assertNull(link.getUri());
    }

    private static PdfiumWrappedPdfAnnotationP link(PdfiumPdfLinkAnnotationP.Builder link) {
        return PdfiumWrappedPdfAnnotationP.newBuilder().setLink(link.setAnnotation(PdfiumPdfAnnotationP.newBuilder()
                .setName("t").setContents("c").setHidden(true)
                .setRectangle(Rectangle.newBuilder().setX(1).setY(2).setWidth(3).setHeight(4)))).build();
    }

    private static PdfiumPdfLinkAnnotationP.Builder target(int type) {
        return PdfiumPdfLinkAnnotationP.newBuilder().setTargetType(type);
    }

    @Test
    public void linkList_KeepsThePositionAndMapsEachTarget() {
        List<LinkAnnotation> links = Annotation_Api.toLinkAnnotations(7, Arrays.asList(
                // The address comes from the PDF, so reading it does not check the scheme.
                link(target(2).setUri("javascript:x").setDestPageIndex(-1)),
                PdfiumWrappedPdfAnnotationP.newBuilder().setText(PdfiumPdfTextAnnotationP.newBuilder()).build(),
                link(target(1).setDestPageIndex(0)),
                link(target(1).setDestPageIndex(-1)),
                link(target(2).setUri("")),
                link(target(99)),
                link(PdfiumPdfLinkAnnotationP.newBuilder()))); // an engine earlier than 2027.1

        Assertions.assertArrayEquals(new int[]{0, 2, 3, 4, 5, 6},
                links.stream().mapToInt(LinkAnnotation::getAnnotationIndex).toArray());
        Assertions.assertArrayEquals(new LinkTargetType[]{LinkTargetType.URI, LinkTargetType.PAGE, LinkTargetType.OTHER,
                        LinkTargetType.OTHER, LinkTargetType.OTHER, LinkTargetType.NONE},
                links.stream().map(LinkAnnotation::getTargetType).toArray(LinkTargetType[]::new));
        LinkAnnotation first = links.get(0);
        Assertions.assertEquals("javascript:x", first.getUri());
        Assertions.assertEquals(7, first.getPageIndex());
        Assertions.assertEquals(new java.awt.Rectangle(1, 2, 3, 4), first.getRectangle());
        Assertions.assertEquals("t", first.getTitle());
        Assertions.assertEquals("c", first.getContents());
        Assertions.assertTrue(first.isHidden());
        Assertions.assertEquals(0, links.get(1).getDestinationPageIndex());

        // Adding it to a document does check it, before the engine is used.
        Assertions.assertThrows(IllegalArgumentException.class, () -> Annotation_Api.addLinkAnnotation(null, first));
    }

    /** Before, a failed verification looked like a document without signatures, so the document counted as valid. */
    @Test
    public void signatureVerification_ThrowsWhenTheEngineFails() throws Exception {
        PdfiumGetVerifySignatureResultP failed = PdfiumGetVerifySignatureResultP.newBuilder()
                .setException(RemoteExceptionP.newBuilder()
                        .setExceptionType("System.InvalidOperationException").setMessage("cannot verify")).build();
        withVerificationResult(failed, signatures -> {
            for (boolean detectTampering : new boolean[]{false, true}) {
                Exception_RemoteException list = Assertions.assertThrows(Exception_RemoteException.class,
                        () -> signatures.getVerifiedSignature(detectTampering));
                Assertions.assertTrue(list.getMessage().contains("cannot verify"), list.getMessage());
                // The fake engine sends no stack trace. Printing the error must still work.
                Assertions.assertDoesNotThrow(() -> list.printStackTrace(new PrintWriter(new StringWriter())));
                Assertions.assertThrows(Exception_RemoteException.class,
                        () -> signatures.VerifyPdfSignatures(detectTampering));
            }
        });
    }

    @Test
    public void signatureVerification_NoSignaturesIsStillValid() throws Exception {
        PdfiumGetVerifySignatureResultP none = PdfiumGetVerifySignatureResultP.newBuilder()
                .setVerifiedSignatures(PdfiumVerifiedSignatureCollectionP.getDefaultInstance()).build();
        withVerificationResult(none, signatures -> {
            Assertions.assertTrue(signatures.getVerifiedSignature().isEmpty());
            Assertions.assertTrue(signatures.VerifyPdfSignatures());
        });
    }

    /** Before, the caller waited for the whole engine timeout and got an error without the reason. */
    @Test
    public void signatureVerification_FailedCallThrowsAtOnceWithTheCause() throws Exception {
        withVerification(response -> response.onError(
                Status.UNAVAILABLE.withDescription("engine is gone").asRuntimeException()), FAILED_CALL);
    }

    /** Before, the part of the answer that had arrived was used as the complete answer. */
    @Test
    public void signatureVerification_FailedCallAfterAnAnswerThrows() throws Exception {
        withVerification(response -> {
            response.onNext(PdfiumGetVerifySignatureResultP.newBuilder()
                    .setVerifiedSignatures(PdfiumVerifiedSignatureCollectionP.getDefaultInstance()).build());
            response.onError(Status.UNAVAILABLE.withDescription("engine is gone").asRuntimeException());
        }, FAILED_CALL);
    }

    private static final Check FAILED_CALL = signatures -> {
        RuntimeException error = Assertions.assertTimeout(Duration.ofSeconds(20),
                () -> Assertions.assertThrows(RuntimeException.class, signatures::getVerifiedSignature));
        Assertions.assertTrue(error.getMessage().contains("engine is gone"), error.getMessage());
        Assertions.assertEquals(Status.Code.UNAVAILABLE, Status.fromThrowable(error).getCode());
    };

    @Test
    public void olderEngine_WarnsOneTimeForEachIgnoredOption() throws Exception {
        String saved = Access.mismatchedEngineVersion;
        try {
            for (String old : new String[]{"2026.12.10", "2026.9.2-ci", "2025.1"}) {
                Access.setMismatchedEngineVersion(old);
                Assertions.assertTrue(Access.warnIfBefore2027_1("a", "x"), old);
                Assertions.assertFalse(Access.warnIfBefore2027_1("a", "x"), old);
                Assertions.assertTrue(Access.warnIfBefore2027_1("b", "x"), old);
            }
            for (String fine : new String[]{null, "", "2027.1.1", "2027.2", "2028.1", "unknown"}) {
                Access.setMismatchedEngineVersion(fine);
                Assertions.assertFalse(Access.warnIfBefore2027_1("a", "x"), fine);
            }

            // The verification uses it.
            Access.setMismatchedEngineVersion("2026.12.10");
            withVerificationResult(PdfiumGetVerifySignatureResultP.newBuilder()
                    .setVerifiedSignatures(PdfiumVerifiedSignatureCollectionP.getDefaultInstance()).build(), signatures -> {
                signatures.getVerifiedSignature(false);
                signatures.getVerifiedSignature(true);
            });
            Assertions.assertFalse(Access.warnIfBefore2027_1("detectIncrementalTampering", "x"), "already warned");
        } finally {
            Access.setMismatchedEngineVersion(saved);
        }
    }

    private interface Check {
        void run(SignatureManager signatures) throws Exception;
    }

    /** Runs the check against a fake engine on 127.0.0.1 that gives this answer to every verification. */
    private static void withVerificationResult(PdfiumGetVerifySignatureResultP answer, Check check) throws Exception {
        withVerification(response -> {
            response.onNext(answer);
            response.onCompleted();
        }, check);
    }

    private static void withVerification(Consumer<StreamObserver<PdfiumGetVerifySignatureResultP>> atEnd, Check check)
            throws Exception {
        IronPdfServiceGrpc.IronPdfServiceImplBase engine = new IronPdfServiceGrpc.IronPdfServiceImplBase() {
            @Override
            public StreamObserver<PdfiumGetBinaryDataRequestStreamP> pdfiumGetBinaryData(
                    StreamObserver<BytesResultStreamP> response) {
                return atEnd(() -> {
                    response.onNext(BytesResultStreamP.newBuilder()
                            .setResultChunk(ByteString.copyFromUtf8("%PDF-")).build());
                    response.onCompleted();
                });
            }

            @Override
            public StreamObserver<PdfiumGetVerifiedSignatureRequestStreamP> pdfiumSignatureGetVerifiedSignature(
                    StreamObserver<PdfiumGetVerifySignatureResultP> response) {
                return atEnd(() -> atEnd.accept(response));
            }

            @Override
            public void pdfiumDispose(PdfDocumentP request, StreamObserver<EmptyResultP> response) {
                response.onNext(EmptyResultP.newBuilder().setResult(EmptyP.getDefaultInstance()).build());
                response.onCompleted();
            }
        };
        RpcClient savedClient;
        Server server = NettyServerBuilder.forAddress(new InetSocketAddress("127.0.0.1", 0)).addService(engine)
                .build().start();
        ManagedChannel channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
        // The lock of ensureConnection: the finalizer of a document from another test can be starting a real engine,
        // and it would replace the fake one when it is done.
        synchronized (Access.class) {
            savedClient = Access.client;
            Access.client = new RpcClient(channel);
        }
        try {
            InternalPdfDocument document =
                    new InternalPdfDocument(PdfDocumentP.newBuilder().setDocumentId("fake").build());
            try {
                check.run(new SignatureManager(document));
            } finally {
                // Close it here. Else its finalizer can start a real IronPdfEngine during a later test.
                document.close();
            }
        } finally {
            Access.client = savedClient;
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private static <Q> StreamObserver<Q> atEnd(Runnable action) {
        return new StreamObserver<Q>() {
            @Override
            public void onNext(Q value) {
            }

            @Override
            public void onError(Throwable t) {
            }

            @Override
            public void onCompleted() {
                action.run();
            }
        };
    }
}
