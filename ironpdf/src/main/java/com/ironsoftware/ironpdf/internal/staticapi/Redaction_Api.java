package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.edit.PageSelection;
import com.ironsoftware.ironpdf.internal.proto.*;
import com.ironsoftware.ironpdf.redaction.RedactRegionsResult;
import com.ironsoftware.ironpdf.redaction.RedactTextOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * The type Redaction api.
 */
public final class Redaction_Api {

    static final Logger logger = LoggerFactory.getLogger(Redaction_Api.class);

    /**
     * Redacts text.
     *
     * @param internalPdfDocument the internal pdf document
     * @param text                the text to remove
     * @param pageSelection       the pages
     * @param options             the options
     */
    public static void redactText(InternalPdfDocument internalPdfDocument, String text, PageSelection pageSelection,
                                  RedactTextOptions options) {
        if (Utils_StringHelper.isNullOrEmpty(text)) {
            throw new IllegalArgumentException("The text to redact is empty.");
        }
        RpcClient client = Access.ensureConnection();
        forEachPage(internalPdfDocument, pageSelection, "The text", pageIndex ->
                Utils_Util.handleEmptyResult(client.GetBlockingStub("redactText").pdfiumTextRedactText(
                        PdfiumRedactTextRequestP.newBuilder()
                                .setDocument(internalPdfDocument.remoteDocument)
                                .setPageIndex(pageIndex)
                                .setReplaceText(text)
                                .setIsDrawBoxes(options.isDrawRectangles())
                                .setMatchWholeWords(options.isOnlyMatchWholeWords())
                                .setReplacementText(Utils_Util.nullGuard(options.getReplacementText()))
                                .setCaseSensitive(options.isCaseSensitive())
                                .build())));
    }

    /**
     * Redacts regions.
     *
     * @param internalPdfDocument     the internal pdf document
     * @param regions                 the regions. X and Y are the bottom left corner.
     * @param pageSelection           the pages
     * @param throwOnUnredactedImages whether image data that is still in the document is an error
     * @return what happened with the images
     */
    public static RedactRegionsResult redactRegions(InternalPdfDocument internalPdfDocument,
                                                    List<? extends Rectangle2D> regions, PageSelection pageSelection,
                                                    boolean throwOnUnredactedImages) {
        if (regions.isEmpty()) {
            throw new IllegalArgumentException("There is no region to redact.");
        }
        List<Rectangle> protoRegions = new ArrayList<>();
        for (Rectangle2D region : regions) {
            // !(x > 0) also refuses NaN
            if (!(region.getWidth() > 0) || !(region.getHeight() > 0)) {
                throw new IllegalArgumentException("The width and the height of a region must be more than 0: " + region);
            }
            protoRegions.add(Rectangle.newBuilder().setX(region.getX()).setY(region.getY())
                    .setWidth(region.getWidth()).setHeight(region.getHeight()).build());
        }
        RpcClient client = Access.ensureConnection();
        boolean[] supported = {true};
        List<Integer> skippedPages = new ArrayList<>();
        int[] counts = new int[2];
        forEachPage(internalPdfDocument, pageSelection, "The region(s)", pageIndex -> {
            PdfiumRedactRegionsResultP res = client.GetBlockingStub("redactRegions").pdfiumTextRedactRegions(
                    PdfiumRedactRegionsRequestP.newBuilder()
                            .setDocument(internalPdfDocument.remoteDocument)
                            .setPageIndex(pageIndex)
                            .addAllRegions(protoRegions)
                            .setIsDrawBoxes(true)
                            .build());
            switch (res.getResultOrExceptionCase()) {
                case EXCEPTION:
                    throw Exception_Converter.fromProto(res.getException());
                case RESULT:
                    if (res.getResult().getSkippedImageCount() > 0) {
                        counts[0] += res.getResult().getSkippedImageCount();
                        skippedPages.add(pageIndex);
                    }
                    counts[1] += res.getResult().getSharedImagesRedactedInPlace();
                    break;
                default:
                    // an older engine sends no result, and does not redact image data
                    supported[0] = false;
            }
        });
        RedactRegionsResult result = new RedactRegionsResult(supported[0], counts[0], skippedPages, counts[1]);
        String problem = result.describeUnredactedImages();
        if (problem != null) {
            if (throwOnUnredactedImages) {
                throw new IllegalStateException(problem);
            }
            logger.warn(problem);
        }
        return result;
    }

    /**
     * Runs an action for each page. Tries every page before it reports an error, so a page that fails does not leave
     * the pages after it unredacted.
     */
    static void forEachPage(InternalPdfDocument internalPdfDocument, PageSelection pageSelection, String subject,
                            IntConsumer action) {
        List<Integer> pages = new ArrayList<>(new LinkedHashSet<>(internalPdfDocument.getPageList(pageSelection)));
        checkPages(pages, Page_Api.getPagesInfo(internalPdfDocument).size());
        runForEachPage(pages, subject, action);
    }

    static void checkPages(List<Integer> pages, int pageCount) {
        for (int page : pages) {
            if (page < 0 || page >= pageCount) {
                throw new IndexOutOfBoundsException(
                        "Page index " + page + " is not in the document, which has " + pageCount + " page(s).");
            }
        }
    }

    static void runForEachPage(List<Integer> pages, String subject, IntConsumer action) {
        List<String> failures = new ArrayList<>();
        RuntimeException first = null;
        for (int page : pages) {
            try {
                action.accept(page);
            } catch (RuntimeException e) {
                failures.add("page " + page + ": " + e.getMessage());
                first = first == null ? e : first;
            }
        }
        if (first != null) {
            throw new RuntimeException(subject + " was not redacted on " + failures.size()
                    + " page(s), and is still in the document. " + String.join("; ", failures), first);
        }
    }
}
