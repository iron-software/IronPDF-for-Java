package com.ironsoftware.ironpdf.annotation;

import com.ironsoftware.ironpdf.internal.staticapi.Annotation_Api;
import com.ironsoftware.ironpdf.internal.staticapi.InternalPdfDocument;

import java.awt.geom.Point2D;
import java.util.List;

/**
 * Class used to add annotations to a {@link com.ironsoftware.ironpdf.PdfDocument}.
 * <p> See: {@link com.ironsoftware.ironpdf.PdfDocument#getAnnotation()} </p>
 */
public class AnnotationManager {

    private final InternalPdfDocument internalPdfDocument;

    /**
     * Please get AnnotationManager by {@link com.ironsoftware.ironpdf.PdfDocument#getAnnotation()} instead.
     *
     * @param internalPdfDocument the internal pdf document
     */
    public AnnotationManager(InternalPdfDocument internalPdfDocument) {
        this.internalPdfDocument = internalPdfDocument;
    }

    /**
     * Adds an annotation to a page of this {@link InternalPdfDocument}
     *
     * @param options The annotation options as a {@link AnnotationOptions} object.
     * @param pageIndex Index of the page to add the annotation. The first page has a PageIndex of 0
     */
    public void addTextAnnotation(AnnotationOptions options, int pageIndex) {

        TextAnnotation textAnnotation1 = new TextAnnotation();
        textAnnotation1.setColorCode(options.getRgbColor());
        textAnnotation1.setContents(options.getContents());
        textAnnotation1.setHidden(options.isHidden());
        textAnnotation1.setOpacity(options.getOpacity());
        textAnnotation1.setOpenByDefault(options.isOpen());
        textAnnotation1.setPrintable(options.isPrintable());
        textAnnotation1.setReadOnly(options.isReadonly());
        textAnnotation1.setRotatable(options.isRotateable());
        textAnnotation1.setSubject(options.getSubject());
        textAnnotation1.setTitle(options.getTitle());
        textAnnotation1.setIcon(options.getIcon());

        Annotation_Api.addTextAnnotation(internalPdfDocument,
                textAnnotation1, pageIndex, options.getX(), options.getY(), options.getWidth(),
                options.getHeight());
    }

    /**
     * Adds a clickable link annotation that navigates to another page within the same PDF document, or that opens
     * a web address (see {@link LinkAnnotation#LinkAnnotation(int, String)}).
     * Useful for building custom tables of contents, cross-references, and in-document navigation.
     *
     * <p>The target page and display options are configured via the {@link LinkAnnotation} fields
     * (see {@link LinkAnnotation#setDestinationPageIndex(int)},
     * {@link LinkAnnotation#setDestinationType(com.ironsoftware.ironpdf.bookmark.BookmarkDestinations)},
     * and related setters). The clickable area is set via
     * {@link LinkAnnotation#setX(int)}/{@link LinkAnnotation#setY(int)}/
     * {@link LinkAnnotation#setWidth(int)}/{@link LinkAnnotation#setHeight(int)}.</p>
     *
     * <p>On successful add, {@link LinkAnnotation#getAnnotationIndex()} is updated to the
     * zero-based index of the new annotation on its page.</p>
     *
     * @param link the link annotation to add
     */
    public void addLinkAnnotation(LinkAnnotation link) {
        Annotation_Api.addLinkAnnotation(internalPdfDocument, link);
    }

    /**
     * Reads the links of every page: their position and where they go.
     *
     * <p>Needs IronPdfEngine 2027.1 or later for the target. With an older engine, every
     * {@link LinkAnnotation#getTargetType()} is {@link LinkTargetType#NONE}.</p>
     *
     * <pre>{@code
     * // Point placeholder web links at pages, for example after a merge:
     * for (LinkAnnotation link : pdf.getAnnotation().getLinkAnnotations()) {
     *     if ("https://localhost/Page/2".equals(link.getUri())) {
     *         pdf.getAnnotation().setLinkAnnotationDestination(link.getPageIndex(), link.getAnnotationIndex(), 1);
     *     }
     * }
     * }</pre>
     *
     * @return the links, in page order. {@link LinkAnnotation#getDestinationType()} and the other
     * {@code getDestination*} values except the page index are not read; they have their default values.
     */
    public List<LinkAnnotation> getLinkAnnotations() {
        return Annotation_Api.getLinkAnnotations(internalPdfDocument);
    }

    /**
     * Reads the links of one page. See {@link #getLinkAnnotations()}.
     *
     * @param pageIndex zero-based index of the page
     * @return the links of the page
     */
    public List<LinkAnnotation> getLinkAnnotations(int pageIndex) {
        return Annotation_Api.getLinkAnnotations(internalPdfDocument, pageIndex);
    }

    /**
     * Makes an existing link open a web address. The link keeps its position, border and annotation index.
     *
     * <p>Get the indexes from {@link #getLinkAnnotations()}. Read them again after you add or remove pages or
     * annotations: IronPDF changes the link that is at the given index now. Needs IronPdfEngine 2027.1 or later.</p>
     *
     * @param pageIndex       zero-based index of the page that holds the link
     * @param annotationIndex zero-based index of the link among the annotations of the page
     * @param uri             web address, with the same rules as {@link LinkAnnotation#setUri(String)}
     * @throws IllegalArgumentException when an index is negative or the address is not allowed
     */
    public void setLinkAnnotationUri(int pageIndex, int annotationIndex, String uri) {
        Annotation_Api.setLinkAnnotationUri(internalPdfDocument, pageIndex, annotationIndex, uri);
    }

    /**
     * Makes an existing link go to a page of the same document, shown as a whole page. The link keeps its position,
     * border and annotation index.
     *
     * <p>Get the indexes from {@link #getLinkAnnotations()}. Read them again after you add or remove pages or
     * annotations: IronPDF changes the link that is at the given index now. Needs IronPdfEngine 2027.1 or later.</p>
     *
     * @param pageIndex            zero-based index of the page that holds the link
     * @param annotationIndex      zero-based index of the link among the annotations of the page
     * @param destinationPageIndex zero-based index of the page to go to
     * @throws IllegalArgumentException when an index is negative or the destination page does not exist
     */
    public void setLinkAnnotationDestination(int pageIndex, int annotationIndex, int destinationPageIndex) {
        setLinkAnnotationDestination(pageIndex, annotationIndex, new LinkAnnotation(pageIndex, destinationPageIndex));
    }

    /**
     * Makes an existing link go to a page of the same document. Same as
     * {@link #setLinkAnnotationDestination(int, int, int)}, but takes how the page is shown from {@code destination}.
     *
     * @param pageIndex       zero-based index of the page that holds the link
     * @param annotationIndex zero-based index of the link among the annotations of the page
     * @param destination     only its {@code getDestination*} values are used
     * @throws IllegalArgumentException when an index is negative or the destination page does not exist
     */
    public void setLinkAnnotationDestination(int pageIndex, int annotationIndex, LinkAnnotation destination) {
        Annotation_Api.setLinkAnnotationDestination(internalPdfDocument, pageIndex, annotationIndex, destination);
    }
    
    /**
     * Retrieves the number of annotations contained on the specified page
     *
     * @param pageIndex Index of the page to get the annotation. The first page has a PageIndex of 0
     * @return Number of annotations contained on the page
     */
    public int getAnnotationCount(int pageIndex) {
        return Annotation_Api.getAnnotationCount(internalPdfDocument,
                pageIndex);
    }

    /**
     * Adds a freehand ink annotation (for example a hand-drawn signature or mark) to a page, with the default
     * color, a stroke width of 1 and visible. See {@link #addInkAnnotation(int, List, InkAnnotationOptions)}.
     *
     * @param pageIndex zero-based index of the page on which the annotation is placed
     * @param strokes   one or more strokes, each a list of points in page user-space coordinates
     * @return the number of annotations on the page after adding, not the index of the new annotation. The new
     * annotation is the last one, so its index is this value minus 1.
     */
    public int addInkAnnotation(int pageIndex, List<? extends List<? extends Point2D>> strokes) {
        return addInkAnnotation(pageIndex, strokes, null);
    }

    /**
     * Adds a freehand ink annotation (for example a hand-drawn signature or mark) to a page from one or more
     * strokes. The strokes are drawn as a visible appearance.
     *
     * <p>The bounding rectangle is computed from the stroke points. The new annotation is the last annotation on
     * the page, so its annotation index is the returned count minus 1. Points are sent as 32-bit floats.</p>
     *
     * <p>Mirrors {@code IronPdf.PdfDocument.AddInkAnnotation} on the C# side.</p>
     *
     * <pre>{@code
     * List<List<Point2D.Float>> strokes = Collections.singletonList(Arrays.asList(
     *         new Point2D.Float(100, 100), new Point2D.Float(120, 140), new Point2D.Float(140, 100)));
     * int count = pdf.getAnnotation().addInkAnnotation(0, strokes, options);
     * List<List<Point2D.Float>> read = pdf.getAnnotation().getInkAnnotationStrokes(0, count - 1);
     * }</pre>
     *
     * @param pageIndex zero-based index of the page on which the annotation is placed
     * @param strokes   one or more strokes, each a list of points in page user-space coordinates (origin at the
     *                  bottom-left of the page)
     * @param options   color, stroke width and visibility, or {@code null} for the defaults
     * @return the number of annotations on the page after adding, not the index of the new annotation. The new
     * annotation is the last one, so its index is this value minus 1.
     * @throws IllegalArgumentException when {@code pageIndex} is negative or past the last page, when
     *                                  {@code strokes} is null or empty,
     *                                  has a null or empty stroke, or has a coordinate that is not a finite number
     *                                  within +/-1,000,000,000, when the stroke width is NaN or above
     *                                  1,000,000,000, or when the color code is not 3, 6 or 8 hex digits with an
     *                                  optional leading {@code #}
     */
    public int addInkAnnotation(int pageIndex, List<? extends List<? extends Point2D>> strokes,
                                InkAnnotationOptions options) {
        return Annotation_Api.addInkAnnotation(internalPdfDocument, pageIndex, strokes, options);
    }

    /**
     * Number of strokes on an ink annotation.
     *
     * @param pageIndex       zero-based index of the page that holds the annotation
     * @param annotationIndex zero-based index of the annotation on the page
     * @return the number of strokes
     * @throws IllegalArgumentException when the page index or the annotation index is out of range
     */
    public int getInkAnnotationStrokeCount(int pageIndex, int annotationIndex) {
        return Annotation_Api.getInkAnnotationStrokeCount(internalPdfDocument, pageIndex, annotationIndex);
    }

    /**
     * The points of every stroke on an ink annotation, in page user-space coordinates.
     *
     * @param pageIndex       zero-based index of the page that holds the annotation
     * @param annotationIndex zero-based index of the annotation on the page
     * @return the strokes
     * @throws IllegalArgumentException when the page index or the annotation index is out of range
     */
    public List<List<Point2D.Float>> getInkAnnotationStrokes(int pageIndex, int annotationIndex) {
        return Annotation_Api.getInkAnnotationStrokes(internalPdfDocument, pageIndex, annotationIndex);
    }


}
