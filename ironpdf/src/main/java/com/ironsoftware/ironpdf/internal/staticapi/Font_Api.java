package com.ironsoftware.ironpdf.internal.staticapi;

import com.google.protobuf.ByteString;
import com.ironsoftware.ironpdf.font.PdfFontInfo;
import com.ironsoftware.ironpdf.font.PdfFontType;
import com.ironsoftware.ironpdf.font.StandardFont;
import com.ironsoftware.ironpdf.internal.proto.*;
import io.grpc.stub.StreamObserver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The type Font api.
 */
public final class Font_Api {

    private static PdfFontInfo fromProto(PdfiumFontInfoP font) {
        return new PdfFontInfo(Integer.toUnsignedLong(font.getObjNum()), font.getName(),
                PdfFontType.fromValue(font.getType()), font.getIsEmbedded(), font.getIsSubsetted(),
                Integer.toUnsignedLong(font.getDescendantFontObjNum()));
    }

    /** PDF object numbers start at 1. */
    static int checkObjectNumber(long objectNumber) {
        if (objectNumber < 1 || objectNumber > 0xFFFFFFFFL) {
            throw new IllegalArgumentException("The font object number is not valid: " + objectNumber);
        }
        return (int) objectNumber;
    }

    private static void checkFontData(byte[] fontData) {
        if (fontData == null || fontData.length == 0) {
            throw new IllegalArgumentException("The font file is empty.");
        }
    }

    /**
     * Gets the fonts of a document.
     *
     * @param internalPdfDocument the internal pdf document
     * @return the fonts
     */
    public static List<PdfFontInfo> getFonts(InternalPdfDocument internalPdfDocument) {
        RpcClient client = Access.ensureConnection();
        PdfiumGetFontInfoCollectionResultP res = client.GetBlockingStub("getFonts").pdfiumFormGetFontInfoCollection(
                PdfiumGetFontInfoCollectionRequestP.newBuilder().setDocument(internalPdfDocument.remoteDocument).build());
        if (res.getResultOrExceptionCase() == PdfiumGetFontInfoCollectionResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        return res.getResult().getValueList().stream().map(Font_Api::fromProto).collect(Collectors.toList());
    }

    /**
     * Gets one font.
     *
     * @param internalPdfDocument the internal pdf document
     * @param objectNumber        the object number of the font
     * @return the font
     */
    public static PdfFontInfo getFont(InternalPdfDocument internalPdfDocument, long objectNumber) {
        RpcClient client = Access.ensureConnection();
        PdfiumGetFontInfoAtResultP res = client.GetBlockingStub("getFont").pdfiumFontGetFontInfoAt(
                PdfiumGetFontInfoAtRequestP.newBuilder().setDocument(internalPdfDocument.remoteDocument)
                        .setFontObjNum(checkObjectNumber(objectNumber)).build());
        if (res.getResultOrExceptionCase() == PdfiumGetFontInfoAtResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        return fromProto(res.getResult());
    }

    /**
     * Embeds a font file.
     *
     * @param internalPdfDocument the internal pdf document
     * @param objectNumber        the object number of the font
     * @param fontData            the content of the font file
     * @return the font after the change
     */
    public static PdfFontInfo embedFont(InternalPdfDocument internalPdfDocument, long objectNumber, byte[] fontData) {
        checkFontData(fontData);
        PdfFontInfo font = getFont(internalPdfDocument, objectNumber);
        RpcClient client = Access.ensureConnection();

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<PdfiumEmbedFontViaByteArrayResultP> results = new ArrayList<>();
        StreamObserver<PdfiumEmbedFontViaByteArrayRequestStreamP> requestStream = client.GetStub("embedFont")
                .pdfiumFontEmbedViaByteArray(new Utils_ReceivingCustomStreamObserver<>(finishLatch, results));
        requestStream.onNext(PdfiumEmbedFontViaByteArrayRequestStreamP.newBuilder().setInfo(
                PdfiumEmbedFontViaByteArrayRequestStreamP.InfoP.newBuilder()
                        .setDocument(internalPdfDocument.remoteDocument)
                        .setFontObjNum((int) objectNumber)
                        .setEmbedAsType(font.getType().getValue())
                        .setFontBytesSize(fontData.length)).build());
        for (Iterator<byte[]> it = Utils_Util.chunk(fontData); it.hasNext(); ) {
            requestStream.onNext(PdfiumEmbedFontViaByteArrayRequestStreamP.newBuilder()
                    .setFontBytesChunk(ByteString.copyFrom(it.next())).build());
        }
        requestStream.onCompleted();
        Utils_Util.waitAndCheck(finishLatch, results);

        PdfiumEmbedFontViaByteArrayResultP result = results.get(0);
        if (result.getResultOrExceptionCase() == PdfiumEmbedFontViaByteArrayResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(result.getException());
        }
        if (!result.getSuccess()) {
            throw new RuntimeException("IronPdfEngine could not embed the font " + font + ".");
        }
        return getFont(internalPdfDocument, objectNumber);
    }

    /**
     * Removes the font file of a font.
     *
     * @param internalPdfDocument the internal pdf document
     * @param objectNumber        the object number of the font
     * @return the font after the change
     */
    public static PdfFontInfo unembedFont(InternalPdfDocument internalPdfDocument, long objectNumber) {
        RpcClient client = Access.ensureConnection();
        PdfiumUnEmbedFontViaObjNumResultP res = client.GetBlockingStub("unembedFont").pdfiumFontUnEmbedFontViaObjNum(
                PdfiumUnEmbedFontViaObjNumRequestP.newBuilder().setDocument(internalPdfDocument.remoteDocument)
                        .setObjNum(checkObjectNumber(objectNumber)).build());
        if (res.getResultOrExceptionCase() == PdfiumUnEmbedFontViaObjNumResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        return getFont(internalPdfDocument, objectNumber);
    }

    /** The font (object number) of each text object of the document. A replacement does not change their order. */
    private static List<Long> textFonts(InternalPdfDocument internalPdfDocument) {
        List<Long> fonts = new ArrayList<>();
        int pageCount = Page_Api.getPagesInfo(internalPdfDocument).size();
        for (int page = 0; page < pageCount; page++) {
            Text_Api.getTextObjects(internalPdfDocument, page).forEach(text -> fonts.add(text.getFontObjectNumber()));
        }
        return fonts;
    }

    /**
     * Replaces a font with a standard font.
     *
     * @param internalPdfDocument the internal pdf document
     * @param objectNumber        the object number of the font
     * @param replacement         the new font
     * @return the new font
     */
    public static PdfFontInfo replaceFont(InternalPdfDocument internalPdfDocument, long objectNumber,
                                          StandardFont replacement) {
        RpcClient client = Access.ensureConnection();
        List<PdfFontInfo> fontsBefore = getFonts(internalPdfDocument);
        List<Long> oldFonts = fontsBefore.stream().map(PdfFontInfo::getObjectNumber).collect(Collectors.toList());
        // The engine can use a standard font again that an earlier call added. Only then, compare the text objects.
        boolean canReuse = fontsBefore.stream().anyMatch(f -> f.getName().equals(replacement.getFontName()));
        List<Long> textBefore = canReuse ? textFonts(internalPdfDocument) : Collections.emptyList();
        PdfiumReplaceFontViaStandardFontNameResultP res = client.GetBlockingStub("replaceFont")
                .pdfiumFontReplaceViaStandardFontName(PdfiumReplaceFontViaStandardFontNameRequestP.newBuilder()
                        .setDocument(internalPdfDocument.remoteDocument)
                        .setFontObjNum(checkObjectNumber(objectNumber))
                        .setStandardFontName(replacement.getFontName()).build());
        if (res.getResultOrExceptionCase()
                == PdfiumReplaceFontViaStandardFontNameResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        PdfFontInfo font = getFont(internalPdfDocument, Integer.toUnsignedLong(res.getResult()));
        // The engine returns the old font, and no error, when a part of the text (or all text) keeps the old font.
        if (!font.getName().equals(replacement.getFontName())) {
            List<Long> textAfter = canReuse ? textFonts(internalPdfDocument) : Collections.emptyList();
            Set<Long> fontsOfChangedText = new HashSet<>();
            for (int i = 0; i < Math.min(textBefore.size(), textAfter.size()); i++) {
                if (textBefore.get(i) == objectNumber) {
                    fontsOfChangedText.add(textAfter.get(i));
                }
            }
            for (PdfFontInfo candidate : getFonts(internalPdfDocument)) {
                long number = candidate.getObjectNumber();
                // a standard font that was there before is the result only when text of the old font uses it now
                if (candidate.getName().equals(replacement.getFontName())
                        && (!oldFonts.contains(number) || fontsOfChangedText.contains(number))) {
                    return candidate;
                }
            }
            if (fontsBefore.stream().anyMatch(f -> f.getDescendantFontObjectNumber() == objectNumber)) {
                throw new IllegalStateException("The font " + font + " was not replaced: it is the descendant font of "
                        + "a TYPE0 font. Replace the TYPE0 font.");
            }
            throw new IllegalStateException("The font " + font + " was not replaced: " + replacement.getFontName()
                    + " does not have the characters of the text.");
        }
        return font;
    }

    /**
     * Replaces a font with a font file.
     *
     * @param internalPdfDocument the internal pdf document
     * @param objectNumber        the object number of the font
     * @param fontData            the content of the font file
     * @return the new font
     */
    public static PdfFontInfo replaceFont(InternalPdfDocument internalPdfDocument, long objectNumber, byte[] fontData) {
        checkFontData(fontData);
        int fontObjNum = checkObjectNumber(objectNumber);
        RpcClient client = Access.ensureConnection();

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<PdfiumReplaceFontViaByteArrayResultP> results = new ArrayList<>();
        StreamObserver<PdfiumReplaceFontViaByteArrayRequestStreamP> requestStream = client.GetStub("replaceFont")
                .pdfiumFontReplaceViaByteArray(new Utils_ReceivingCustomStreamObserver<>(finishLatch, results));
        requestStream.onNext(PdfiumReplaceFontViaByteArrayRequestStreamP.newBuilder().setInfo(
                PdfiumReplaceFontViaByteArrayRequestStreamP.InfoP.newBuilder()
                        .setDocument(internalPdfDocument.remoteDocument)
                        .setFontObjNum(fontObjNum)
                        .setFontBytesSize(fontData.length)
                        // the same type that IronPDF for .NET sends for every font file
                        .setReplaceAsType(PdfFontType.TRUE_TYPE.getValue())).build());
        for (Iterator<byte[]> it = Utils_Util.chunk(fontData); it.hasNext(); ) {
            requestStream.onNext(PdfiumReplaceFontViaByteArrayRequestStreamP.newBuilder()
                    .setFontBytesChunk(ByteString.copyFrom(it.next())).build());
        }
        requestStream.onCompleted();
        Utils_Util.waitAndCheck(finishLatch, results);

        PdfiumReplaceFontViaByteArrayResultP result = results.get(0);
        if (result.getResultOrExceptionCase() == PdfiumReplaceFontViaByteArrayResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(result.getException());
        }
        return getFont(internalPdfDocument, Integer.toUnsignedLong(result.getResult()));
    }
}
