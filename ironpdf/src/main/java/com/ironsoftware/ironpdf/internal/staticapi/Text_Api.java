package com.ironsoftware.ironpdf.internal.staticapi;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.stream.Collectors;

import com.ironsoftware.ironpdf.edit.PageSelection;
import com.ironsoftware.ironpdf.font.FontTypes;
import com.ironsoftware.ironpdf.internal.proto.EmptyResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumExtractAllTextRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumFontInfoP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetTextObjectCollectionRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetTextObjectCollectionResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumReplaceTextRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumTextObjectP;
import com.ironsoftware.ironpdf.internal.proto.StringResultP;
import com.ironsoftware.ironpdf.page.PageInfo;
import com.ironsoftware.ironpdf.text.PdfTextObject;

/**
 * The type Text api.
 */
public final class Text_Api {

    /**
     * Gets the text objects of a page.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           the page index
     * @return the text objects
     */
    public static List<PdfTextObject> getTextObjects(InternalPdfDocument internalPdfDocument, int pageIndex) {
        RpcClient client = Access.ensureConnection();
        PdfiumGetTextObjectCollectionResultP res = client.GetBlockingStub("getTextObjects")
                .pdfiumFormGetTextObjectCollection(PdfiumGetTextObjectCollectionRequestP.newBuilder()
                        .setDocument(internalPdfDocument.remoteDocument).setPageIndex(pageIndex).build());
        if (res.getResultOrExceptionCase() == PdfiumGetTextObjectCollectionResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        return res.getResult().getValueList().stream().map(Text_Api::toTextObject).collect(Collectors.toList());
    }

    static PdfTextObject toTextObject(PdfiumTextObjectP proto) {
        return new PdfTextObject(proto.getContents(), proto.getPageIndex(),
                new Rectangle2D.Double(proto.getLeft(), proto.getBottom(),
                        proto.getRight() - proto.getLeft(), proto.getTop() - proto.getBottom()),
                proto.getColor(),
                // an engine that does not send the font size: the default of IronPDF for .NET
                proto.hasFontSize() ? proto.getFontSize() : 12,
                Integer.toUnsignedLong(proto.getFontObjNum()),
                new AffineTransform(proto.getMatrixA(), proto.getMatrixB(), proto.getMatrixC(),
                        proto.getMatrixD(), proto.getMatrixE(), proto.getMatrixF()));
    }

    /**
     * Extracts the written text content from the PDF and returns it as a string. <p>Pages are
     * separated by 4 consecutive Environment.NewLines</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @return All text in the PDF as a string.
     */
    public static String extractAllText(InternalPdfDocument internalPdfDocument) {
        return extractAllText(internalPdfDocument, internalPdfDocument.getPageList(PageSelection.allPages()));
    }


    /**
     * Extracts the written text content from the PDF and returns it as a string. <p>Pages are
     * separated by 4 consecutive Environment.NewLines</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         page indexes to extract text (defaults to all pages)
     * @return All text in the PDF as a string.
     */
    public static String extractAllText(InternalPdfDocument internalPdfDocument,
                                        List<Integer> pageIndexes) {
        RpcClient client = Access.ensureConnection();

        PdfiumExtractAllTextRequestP.Builder req = PdfiumExtractAllTextRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);

        if(pageIndexes == null || pageIndexes.isEmpty()){
            pageIndexes = Page_Api.getPagesInfo(internalPdfDocument).stream().map(PageInfo::getPageIndex).collect(Collectors.toList());
        }
        req.addAllPageIndexes(pageIndexes);

        StringResultP res = client.GetBlockingStub("extractAllText").pdfiumTextExtractAllText(req.build());

        if (res.getResultOrExceptionCase() == StringResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }

        return res.getResult();
    }

    /**
     * Replace the specified old text with new text on a given page
     *
     * @param internalPdfDocument   The internal pdf document
     * @param pageIndex             Page index to search for old text to replace
     * @param oldText               Old text to remove
     * @param newText               New text to add
     * @param customFont            The font to use for the new text
     * @param customFontSize        The font size to use for the new text
     */
    public static void replaceTextOnPage(InternalPdfDocument internalPdfDocument, int pageIndex,
    String oldText, String newText, FontTypes customFont, Float customFontSize) {
        RpcClient client = Access.ensureConnection();

        PdfiumReplaceTextRequestP.Builder req = PdfiumReplaceTextRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setPageIndex(pageIndex);
        req.setCurrentText(oldText);
        req.setNewText(newText);

        PdfiumFontInfoP fontProto = FontTypes_Converter.toProto(FontTypes.getTimesNewRoman());;
        if (customFont != null) {
            fontProto = FontTypes_Converter.toProto(customFont);
        }
        req.setCustomFont(fontProto);

        if (customFontSize != null) {
            req.setCustomFontSize(customFontSize);
        }

        EmptyResultP res = client.GetBlockingStub("replaceTextOnPage").pdfiumTextReplaceText(req.build());
        Utils_Util.handleEmptyResult(res);
    }
}
