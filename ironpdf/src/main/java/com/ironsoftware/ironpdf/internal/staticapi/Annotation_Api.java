package com.ironsoftware.ironpdf.internal.staticapi;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
 
import com.ironsoftware.ironpdf.annotation.InkAnnotationOptions;
import com.ironsoftware.ironpdf.annotation.LinkAnnotation;
import com.ironsoftware.ironpdf.annotation.LinkTargetType;
import com.ironsoftware.ironpdf.annotation.TextAnnotation;
import com.ironsoftware.ironpdf.internal.proto.EmptyResultP;
import com.ironsoftware.ironpdf.internal.proto.IntResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumAddInkAnnotationRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumAddLinkAnnotationRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetInkAnnotationStrokesResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumInkPointP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumInkStrokeP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumAddTextAnnotationRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetAnnotationCountRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetAnnotationRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetAnnotationsRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetAnnotationsResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumGetTextAnnotationResultP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfAnnotationCollectionP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfAnnotationP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfLinkAnnotationP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumSetLinkAnnotationTargetRequestP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumTextAnnotationP;
import com.ironsoftware.ironpdf.internal.proto.PdfiumWrappedPdfAnnotationP;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/**
 * The type Annotation api.
 */
public final class Annotation_Api {

    /**
     * Adds an annotation to a page of this {@link InternalPdfDocument}
     *
     * @param internalPdfDocument the internal pdf document
     * @param textAnnotation      The annotation as a {@link TextAnnotation} object.
     * @param pageIndex           Index of the page to add the annotation. The first page has a PageIndex of 0
     * @param x                   The horizontal X position of the annotation on your page in pixels
     * @param y                   The vertical Y position of the annotation on your page in pixels. Measured from bottom upwards.
     */
    public static void addTextAnnotation(InternalPdfDocument internalPdfDocument,
                                         TextAnnotation textAnnotation,
                                         int pageIndex, int x, int y) {
        addTextAnnotation(internalPdfDocument, textAnnotation, pageIndex, new java.awt.Rectangle(x, y, 30, 30));
    }

    /**
     * Adds an annotation to a page of this {@link InternalPdfDocument}
     *
     * @param internalPdfDocument the internal pdf document
     * @param textAnnotation      The annotation as a {@link TextAnnotation} object.
     */
    public static void addTextAnnotation(InternalPdfDocument internalPdfDocument,
                                         TextAnnotation textAnnotation,
                                         int pageIndex, int x, int y, int width) {
        addTextAnnotation(internalPdfDocument, textAnnotation, pageIndex, new java.awt.Rectangle(x, y, width, 30));
    }

    /**
     * Adds an annotation to a page of this {@link InternalPdfDocument}
     *
     * @param internalPdfDocument the internal pdf document
     * @param textAnnotation      The annotation as a {@link TextAnnotation} object.
     * @param pageIndex           Index of the page to add the annotation. The first page has a PageIndex of 0
     * @param x                   The horizontal X position of the annotation on your page in pixels
     * @param y                   The vertical Y position of the annotation on your page in pixels. Measured from bottom upwards.
     * @param width               The width of your annotation's icon and interactive area in pixels
     * @param height              The height of your annotation's icon and interactive area in pixels
     */
    public static void addTextAnnotation(InternalPdfDocument internalPdfDocument,
                                         TextAnnotation textAnnotation,
                                         int pageIndex, int x, int y, int width, int height) {
        addTextAnnotation(internalPdfDocument, textAnnotation, pageIndex, new java.awt.Rectangle(x, y, width, height));
    }

    /**
     * Adds an annotation to a page of this {@link InternalPdfDocument}
     *
     * @param internalPdfDocument the internal pdf document
     * @param textAnnotation      The annotation as a {@link TextAnnotation} object.
     * @param pageIndex           Index of the page to add the annotation. The first page has a PageIndex of 0
     * @param rectangle           The rectangle defines the X and Y coordinates and the dimensions of the annotation on your page in pixels.
     */
    public static void addTextAnnotation(InternalPdfDocument internalPdfDocument,
                                         TextAnnotation textAnnotation,
                                         int pageIndex, java.awt.Rectangle rectangle) {
        textAnnotation.setPageIndex(pageIndex);
        textAnnotation.setRectangle(rectangle);
        addTextAnnotation(internalPdfDocument, textAnnotation);
    }

    /**
     * Adds an annotation to a page of this {@link InternalPdfDocument}
     *
     * @param internalPdfDocument the internal pdf document
     * @param textAnnotation      The annotation as a {@link TextAnnotation} object.
     */
    public static void addTextAnnotation(InternalPdfDocument internalPdfDocument,
                                         TextAnnotation textAnnotation) {
        RpcClient client = Access.ensureConnection();

        PdfiumTextAnnotationP annotation = Annotation_Converter.toProto(textAnnotation);

        PdfiumAddTextAnnotationRequestP.Builder req = PdfiumAddTextAnnotationRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setAnnotation(annotation);
        IntResultP res = client.GetBlockingStub("addTextAnnotation").pdfiumAnnotationAddTextAnnotation(
                req.build());

        if (res.getResultOrExceptionCase() == IntResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
    }

    /**
     * Retrieve the number of annotations contained on the specified page
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           Page index
     * @return Number of annotations contained on the page
     */
    public static int getAnnotationCount(InternalPdfDocument internalPdfDocument, int pageIndex) {
        RpcClient client = Access.ensureConnection();

        PdfiumGetAnnotationCountRequestP.Builder req = PdfiumGetAnnotationCountRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setPageIndex(pageIndex);

        IntResultP res = client.GetBlockingStub("getAnnotationCount").pdfiumAnnotationGetAnnotationCountRequestP(
                req.build());

        if (res.getResultOrExceptionCase() == IntResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }

        return res.getResult();
    }

    public static List<TextAnnotation> getAnnotaionList(InternalPdfDocument internalPdfDocument) {

        RpcClient client = Access.ensureConnection();

        List<TextAnnotation> annotationList = new ArrayList<>();

        for (int pageIndex = 0; pageIndex < Page_Api.getPagesInfo(internalPdfDocument).size(); pageIndex++) {
            int annotationCount = getAnnotationCount(internalPdfDocument, pageIndex);

            for (int annotationIndex = 0; annotationIndex < annotationCount; annotationIndex++) {
                PdfiumGetAnnotationRequestP.Builder req = PdfiumGetAnnotationRequestP.newBuilder();
                req.setDocument(internalPdfDocument.remoteDocument);
                req.setPageIndex(pageIndex);
                req.setAnnotIndex(annotationIndex);

                PdfiumGetTextAnnotationResultP res = client.GetBlockingStub("getAnnotaionList").pdfiumAnnotationGetTextAnnotationRequestP(req.build());

                if (res.getResultOrExceptionCase() == PdfiumGetTextAnnotationResultP.ResultOrExceptionCase.EXCEPTION) {
                    throw Exception_Converter.fromProto(res.getException());
                }

                annotationList.add(Annotation_Converter.fromProto(res.getResult()));
            }
        }
        return annotationList;
    }

    /**
     * Retrieve all heterogeneous annotations (text, free-text, link, ...) on a single page
     * via the {@code Pdfium_Annotation_GetAnnotations} RPC.
     *
     * <p>Returned wrapped annotations may carry any of the proto sub-types
     * ({@code text}, {@code freetext}, {@code link}). Callers can inspect the oneof
     * via {@link PdfiumWrappedPdfAnnotationP#getAnnotationsCase()} to dispatch.</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           zero-based page index
     * @return all annotations on the given page (never null; may be empty)
     */
    public static List<PdfiumWrappedPdfAnnotationP> getAnnotations(InternalPdfDocument internalPdfDocument, int pageIndex) {
        RpcClient client = Access.ensureConnection();
 
        PdfiumGetAnnotationsRequestP.Builder req = PdfiumGetAnnotationsRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setPageIndex(pageIndex);
 
        PdfiumGetAnnotationsResultP res = client.GetBlockingStub("getAnnotations")
                .pdfiumAnnotationGetAnnotationsRequestP(req.build());
 
        if (res.getResultOrExceptionCase() == PdfiumGetAnnotationsResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
 
        PdfiumPdfAnnotationCollectionP collection = res.getResult();
        return new ArrayList<>(collection.getAnnotationsList());
    }
 
    /**
     * URL prefix used to encode an internal hyperlink (goto-page) target inside the
     * existing {@code Pdfium_Annotation_AddLinkAnnotation} RPC. Must match the
     * {@code InternalLinkPrefix} constant in the C# {@code IronPdfServiceHandler}.
     */
    private static final String INTERNAL_LINK_PREFIX = "x-ironpdf-goto-page:";
 
    /** Schemes that run code or open files on the reader's computer instead of a web address. */
    private static final List<String> UNSAFE_LINK_SCHEMES = Arrays.asList("javascript", "vbscript", "data", "file");

    /** At least two characters: one letter before the colon is a drive, not a scheme. */
    private static final Pattern LINK_SCHEME = Pattern.compile("^([A-Za-z][A-Za-z0-9+.-]+):");

    /**
     * Checks the address of a web link and returns it without spaces at the start and the end. Mirrors
     * {@code LinkAnnotation.ValidateUri} on the C# side: IronPdfEngine does not check the scheme, so an unsafe
     * address must fail here. A viewer opens an address without a scheme relative to the PDF, which can be a local
     * or network file, so that is refused too.
     *
     * @param uri the address
     * @return the trimmed address
     * @throws IllegalArgumentException when the address is not allowed
     */
    public static String validateLinkUri(String uri) {
        if (uri == null || uri.trim().isEmpty()) {
            throw new IllegalArgumentException("The link URI must not be null, empty or white space.");
        }
        String trimmed = uri.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith(INTERNAL_LINK_PREFIX)) {
            throw new IllegalArgumentException("The link URI must not start with the reserved prefix '"
                    + INTERNAL_LINK_PREFIX + "'. Use a destination page index to link to a page.");
        }
        Matcher matcher = LINK_SCHEME.matcher(trimmed);
        if (!matcher.find()) {
            throw new IllegalArgumentException("The link URI must be a complete address that starts with a scheme, "
                    + "for example https://www.example.com or mailto:support@example.com.");
        }
        String scheme = matcher.group(1).toLowerCase(Locale.ROOT);
        if (UNSAFE_LINK_SCHEMES.contains(scheme)) {
            throw new IllegalArgumentException("The link URI must not use the '" + scheme
                    + ":' scheme. Use a web address, for example https://www.example.com.");
        }
        return trimmed;
    }

    /**
     * Reads the links of every page.
     *
     * @param internalPdfDocument the internal pdf document
     * @return the links, in page order
     */
    public static List<LinkAnnotation> getLinkAnnotations(InternalPdfDocument internalPdfDocument) {
        List<LinkAnnotation> links = new ArrayList<>();
        int pageCount = Page_Api.getPagesInfo(internalPdfDocument).size();
        for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
            links.addAll(getLinkAnnotations(internalPdfDocument, pageIndex));
        }
        return links;
    }

    /**
     * Reads the links of one page.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           zero-based page index
     * @return the links of the page
     */
    public static List<LinkAnnotation> getLinkAnnotations(InternalPdfDocument internalPdfDocument, int pageIndex) {
        if (pageIndex < 0) {
            throw new IllegalArgumentException("Invalid page index when reading link annotations");
        }
        return toLinkAnnotations(pageIndex, getAnnotations(internalPdfDocument, pageIndex));
    }

    /**
     * The engine returns every annotation of the page in order, so the position in the list is the annotation index.
     */
    static List<LinkAnnotation> toLinkAnnotations(int pageIndex, List<PdfiumWrappedPdfAnnotationP> annotations) {
        List<LinkAnnotation> links = new ArrayList<>();
        for (int i = 0; i < annotations.size(); i++) {
            if (!annotations.get(i).hasLink()) {
                continue;
            }
            PdfiumPdfLinkAnnotationP proto = annotations.get(i).getLink();
            // An engine earlier than 2027.1 sends no target_type: the target is unknown (NONE).
            LinkTargetType[] types = LinkTargetType.values();
            LinkTargetType targetType = !proto.hasTargetType() ? LinkTargetType.NONE
                    : proto.getTargetType() >= 0 && proto.getTargetType() < types.length
                    ? types[proto.getTargetType()] : LinkTargetType.OTHER;
            LinkAnnotation link = LinkAnnotation.fromDocument(pageIndex, targetType,
                    proto.hasUri() ? proto.getUri() : null, proto.hasDestPageIndex() ? proto.getDestPageIndex() : -1);
            PdfiumPdfAnnotationP annotation = proto.getAnnotation();
            link.setAnnotationIndex(i);
            link.setTitle(annotation.getName());
            link.setContents(annotation.getContents());
            link.setHidden(annotation.getHidden());
            if (!annotation.getColorCode().isEmpty()) {
                link.setColorCode(annotation.getColorCode());
            }
            if (annotation.hasRectangle()) {
                link.setRectangle(new Rectangle((int) annotation.getRectangle().getX(),
                        (int) annotation.getRectangle().getY(), (int) annotation.getRectangle().getWidth(),
                        (int) annotation.getRectangle().getHeight()));
            }
            links.add(link);
        }
        return links;
    }

    /**
     * Makes an existing link open a web address, in place.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           zero-based page index
     * @param annotationIndex     zero-based index of the link among the annotations of the page
     * @param uri                 the web address, checked with {@link #validateLinkUri(String)}
     */
    public static void setLinkAnnotationUri(InternalPdfDocument internalPdfDocument, int pageIndex,
                                            int annotationIndex, String uri) {
        String checkedUri = validateLinkUri(uri);
        setLinkAnnotationTarget(linkTargetRequest(internalPdfDocument, pageIndex, annotationIndex)
                .setUri(checkedUri)
                .setDestPageIndex(-1)
                .setDestType(0)
                .build());
    }

    /**
     * Makes an existing link go to a page of the same document, in place.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           zero-based page index
     * @param annotationIndex     zero-based index of the link among the annotations of the page
     * @param destination         only its {@code getDestination*} values are used
     */
    public static void setLinkAnnotationDestination(InternalPdfDocument internalPdfDocument, int pageIndex,
                                                    int annotationIndex, LinkAnnotation destination) {
        if (destination == null) {
            throw new IllegalArgumentException("destination cannot be null");
        }
        PdfiumSetLinkAnnotationTargetRequestP.Builder req =
                linkTargetRequest(internalPdfDocument, pageIndex, annotationIndex);
        int pageCount = Page_Api.getPagesInfo(internalPdfDocument).size();
        if (destination.getDestinationPageIndex() < 0 || destination.getDestinationPageIndex() >= pageCount) {
            throw new IllegalArgumentException(
                    "The destination page index must be between 0 and " + (pageCount - 1) + ".");
        }
        setLinkAnnotationTarget(req
                .setDestPageIndex(destination.getDestinationPageIndex())
                .setDestType(destination.getDestinationType().ordinal())
                .setDestLeft(destination.getDestinationLeft())
                .setDestRight(destination.getDestinationRight())
                .setDestTop(destination.getDestinationTop())
                .setDestBottom(destination.getDestinationBottom())
                .setDestZoom(destination.getDestinationZoom())
                .build());
    }

    private static PdfiumSetLinkAnnotationTargetRequestP.Builder linkTargetRequest(
            InternalPdfDocument internalPdfDocument, int pageIndex, int annotationIndex) {
        if (pageIndex < 0 || annotationIndex < 0) {
            throw new IllegalArgumentException("Invalid page or annotation index when changing a link annotation");
        }
        return PdfiumSetLinkAnnotationTargetRequestP.newBuilder()
                .setDocument(internalPdfDocument.remoteDocument)
                .setPageIndex(pageIndex)
                .setAnnotIndex(annotationIndex);
    }

    private static void setLinkAnnotationTarget(PdfiumSetLinkAnnotationTargetRequestP request) {
        RpcClient client = Access.ensureConnection();
        EmptyResultP res;
        try {
            res = client.GetBlockingStub("setLinkAnnotationTarget")
                    .pdfiumAnnotationSetLinkAnnotationTarget(request);
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.UNIMPLEMENTED) {
                throw new UnsupportedOperationException("This IronPdfEngine cannot change the target of a link. It "
                        + "needs IronPdfEngine 2027.1 or later. Upgrade IronPdfEngine.", e);
            }
            throw e;
        }
        Utils_Util.handleEmptyResult(res);
    }

    /**
     * Adds a link annotation to the document: a web link, or a link that navigates to a
     * destination page within the same PDF when clicked.
     *
     * <p>For a page link, reuses the existing {@code Pdfium_Annotation_AddLinkAnnotation} RPC by encoding
     * the destination parameters into a special URL format:
     * {@code ironpdf-goto-page:{destPage},{destType},{left},{right},{top},{bottom},{zoom}}.
     * The engine detects this prefix and routes the request to its internal link handler.</p>
     *
     * <p>Mirrors {@code IronPdf.Engines.Pdfium.GrpcPdfClient.AddInternalLinkAnnotation}
     * on the C# side.</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param link                the link annotation to add
     */
    public static void addLinkAnnotation(InternalPdfDocument internalPdfDocument, LinkAnnotation link) {
        if (link == null) {
            throw new IllegalArgumentException("link annotation cannot be null");
        }
        if (link.getPageIndex() < 0) {
            throw new IllegalArgumentException("Invalid page index when adding link annotation");
        }
        if (link.getUri() == null && link.getDestinationPageIndex() < 0) {
            throw new IllegalArgumentException("Invalid destination page index when adding link annotation");
        }
 
        // A link that was read from a PDF can have an address that is not allowed, so check it here as well.
        String url = link.getUri() != null ? validateLinkUri(link.getUri()) : encodeInternalLink(link);

        RpcClient client = Access.ensureConnection();
 
        Rectangle rect = link.getRectangle();
        if (rect == null) {
            // Match C# default: (0, 0, 100, 20).
            rect = new Rectangle(0, 0, 100, 20);
        }
 
        PdfiumAddLinkAnnotationRequestP.Builder req = PdfiumAddLinkAnnotationRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setName(link.getTitle() == null ? "" : link.getTitle());
        req.setUrl(url);
        req.setPageIndex(link.getPageIndex());
        req.setRectangle(com.ironsoftware.ironpdf.internal.proto.Rectangle.newBuilder()
                .setX(rect.x)
                .setY(rect.y)
                .setWidth(rect.width)
                .setHeight(rect.height)
                .build());
        req.setColorCode(link.getColorCode() != null && !link.getColorCode().isEmpty()
                ? link.getColorCode()
                : "#000000");
        req.setHidden(link.isHidden());
 
        EmptyResultP res = client.GetBlockingStub("addLinkAnnotation")
                .pdfiumAnnotationAddLinkAnnotation(req.build());
 
        Utils_Util.handleEmptyResult(res);
 
        // After a successful add, the new annotation index is the old count - 1.
        int newCount = getAnnotationCount(internalPdfDocument, link.getPageIndex());
        link.setAnnotationIndex(newCount - 1);
    }

    private static String encodeInternalLink(LinkAnnotation link) {
        return INTERNAL_LINK_PREFIX
                + link.getDestinationPageIndex() + ","
                + link.getDestinationType().ordinal() + ","
                + link.getDestinationLeft() + ","
                + link.getDestinationRight() + ","
                + link.getDestinationTop() + ","
                + link.getDestinationBottom() + ","
                + link.getDestinationZoom() + ","
                + (link.isShowBorder() ? 1 : 0);
    }

    /**
     * The largest absolute coordinate or stroke width that an ink annotation accepts. The annotation's bounding
     * rectangle is stored as 32-bit integers, so a larger value would overflow it. Matches
     * {@code InkAnnotation.MaxCoordinate} on the C# side.
     */
    public static final float INK_MAX_COORDINATE = 1_000_000_000f;

    /**
     * Checks that the strokes can be drawn: at least one stroke, no {@code null} or empty stroke, and every
     * coordinate a finite number within {@link #INK_MAX_COORDINATE}. Mirrors {@code InkAnnotation.ValidateStrokes}
     * on the C# side, so bad input fails here before anything is sent to the engine.
     *
     * @param strokes the strokes
     * @throws IllegalArgumentException when a stroke cannot be drawn
     */
    public static void validateInkStrokes(List<? extends List<? extends Point2D>> strokes) {
        if (strokes == null) {
            throw new IllegalArgumentException("strokes cannot be null");
        }
        if (strokes.isEmpty()) {
            throw new IllegalArgumentException("An ink annotation needs at least one stroke.");
        }
        for (int i = 0; i < strokes.size(); i++) {
            List<? extends Point2D> stroke = strokes.get(i);
            if (stroke == null || stroke.isEmpty()) {
                throw new IllegalArgumentException("Ink stroke " + i + " has no points");
            }
            for (int p = 0; p < stroke.size(); p++) {
                Point2D point = stroke.get(p);
                if (point == null || !isUsableInkValue(point.getX()) || !isUsableInkValue(point.getY())) {
                    throw new IllegalArgumentException("Ink stroke " + i + " point " + p
                            + " has a coordinate that is not a finite number within +/-" + (long) INK_MAX_COORDINATE);
                }
            }
        }
    }

    /**
     * Checks the stroke width and returns the width sent to the engine. Values less than or equal to 0 are drawn
     * as 1, as on the C# side. NaN or a width above {@link #INK_MAX_COORDINATE} would overflow the bounding
     * rectangle, so they throw.
     *
     * @param strokeWidth the requested stroke width
     * @return the stroke width to draw
     * @throws IllegalArgumentException when the stroke width is NaN or too large
     */
    public static float effectiveInkStrokeWidth(float strokeWidth) {
        if (Float.isNaN(strokeWidth) || strokeWidth > INK_MAX_COORDINATE) {
            throw new IllegalArgumentException(
                    "The stroke width must be a number no greater than " + (long) INK_MAX_COORDINATE + ".");
        }
        return strokeWidth <= 0f ? 1.0f : strokeWidth;
    }

    private static final java.util.regex.Pattern INK_COLOR_CODE =
            java.util.regex.Pattern.compile("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$");

    /**
     * Checks an ink color code and returns the value sent to the engine, or {@code null} for the engine's default
     * color ({@code null} or blank). Spaces at the start and the end are removed. IronPdfEngine accepts 3, 6 or 8
     * hex digits with an optional leading {@code #} ({@code #RGB}, {@code #RRGGBB}, {@code #AARRGGBB}); any other
     * value would come back as a raw .NET FormatException or InvalidOperationException, so it throws here.
     *
     * @param colorCode the requested color code
     * @return the color code to send, or {@code null} for the default color
     * @throws IllegalArgumentException when the color code is not 3, 6 or 8 hex digits
     */
    public static String normalizeInkColorCode(String colorCode) {
        if (colorCode == null) {
            return null;
        }
        String trimmed = colorCode.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (!INK_COLOR_CODE.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("The ink color code '" + colorCode
                    + "' is not valid. Use #RRGGBB, #AARRGGBB (AA is the opacity) or #RGB.");
        }
        return trimmed;
    }

    /**
     * Throws when {@code index} is not between 0 and {@code count - 1}. Without this check, an index past the end
     * comes back from IronPdfEngine as raw engine error text.
     *
     * @param name      what the index selects, for the message (for example "Page index")
     * @param index     the requested index
     * @param count     the number of items
     * @param container what holds the items, for the message (for example "the document")
     * @param unit      the item name, for the message (for example "page(s)")
     * @throws IllegalArgumentException when the index is out of range
     */
    public static void checkIndexInRange(String name, int index, int count, String container, String unit) {
        if (index >= 0 && index < count) {
            return;
        }
        String range = count > 0 ? " Use 0 to " + (count - 1) + "." : "";
        throw new IllegalArgumentException(name + " " + index + " is out of range: " + container + " has " + count
                + " " + unit + "." + range);
    }

    private static void checkPageIndex(InternalPdfDocument internalPdfDocument, int pageIndex) {
        checkIndexInRange("Page index", pageIndex, Page_Api.getPagesInfo(internalPdfDocument).size(),
                "the document", "page(s)");
    }

    private static void checkAnnotationIndex(InternalPdfDocument internalPdfDocument, int pageIndex,
                                             int annotationIndex) {
        checkPageIndex(internalPdfDocument, pageIndex);
        checkIndexInRange("Annotation index", annotationIndex, getAnnotationCount(internalPdfDocument, pageIndex),
                "page " + pageIndex, "annotation(s)");
    }

    private static boolean isUsableInkValue(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value)
                && value >= -INK_MAX_COORDINATE && value <= INK_MAX_COORDINATE;
    }

    /**
     * Adds a freehand ink annotation via the {@code Pdfium_Annotation_AddInkAnnotation} RPC.
     *
     * <p>Mirrors {@code IronPdf.Engines.Pdfium.GrpcPdfClient.AddInkAnnotation} on the C# side.</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           zero-based page index
     * @param strokes             one or more strokes, each a list of points in page user-space coordinates
     * @param options             color, stroke width and visibility, or {@code null} for the defaults
     * @return the number of annotations on the page after adding (not the index of the new annotation)
     */
    public static int addInkAnnotation(InternalPdfDocument internalPdfDocument, int pageIndex,
                                       List<? extends List<? extends Point2D>> strokes,
                                       InkAnnotationOptions options) {
        if (pageIndex < 0) {
            throw new IllegalArgumentException("Invalid page index when adding ink annotation");
        }
        validateInkStrokes(strokes);
        if (options == null) {
            options = new InkAnnotationOptions();
        }
        float strokeWidth = effectiveInkStrokeWidth(options.getStrokeWidth());
        String colorCode = normalizeInkColorCode(options.getColorCode());
        checkPageIndex(internalPdfDocument, pageIndex);

        RpcClient client = Access.ensureConnection();

        PdfiumAddInkAnnotationRequestP.Builder req = PdfiumAddInkAnnotationRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setPageIndex(pageIndex);
        req.setStrokeWidth(strokeWidth);
        req.setHidden(options.isHidden());
        // color_code is optional: leave it unset for the engine's default color.
        if (colorCode != null) {
            req.setColorCode(colorCode);
        }
        for (List<? extends Point2D> stroke : strokes) {
            PdfiumInkStrokeP.Builder strokeProto = PdfiumInkStrokeP.newBuilder();
            for (Point2D point : stroke) {
                strokeProto.addPoints(PdfiumInkPointP.newBuilder()
                        .setX((float) point.getX())
                        .setY((float) point.getY()));
            }
            req.addStrokes(strokeProto);
        }

        IntResultP res = client.GetBlockingStub("addInkAnnotation").pdfiumAnnotationAddInkAnnotation(req.build());

        if (res.getResultOrExceptionCase() == IntResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        return res.getResult();
    }

    /**
     * Number of strokes on an ink annotation.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           zero-based page index
     * @param annotationIndex     zero-based index of the annotation on the page
     * @return the number of strokes
     */
    public static int getInkAnnotationStrokeCount(InternalPdfDocument internalPdfDocument, int pageIndex,
                                                  int annotationIndex) {
        checkAnnotationIndex(internalPdfDocument, pageIndex, annotationIndex);
        RpcClient client = Access.ensureConnection();

        PdfiumGetAnnotationRequestP.Builder req = PdfiumGetAnnotationRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setPageIndex(pageIndex);
        req.setAnnotIndex(annotationIndex);

        IntResultP res = client.GetBlockingStub("getInkAnnotationStrokeCount")
                .pdfiumAnnotationGetInkAnnotationStrokeCountRequestP(req.build());

        if (res.getResultOrExceptionCase() == IntResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }
        return res.getResult();
    }

    /**
     * The points of every stroke on an ink annotation, in page user-space coordinates.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndex           zero-based page index
     * @param annotationIndex     zero-based index of the annotation on the page
     * @return the strokes
     */
    public static List<List<Point2D.Float>> getInkAnnotationStrokes(InternalPdfDocument internalPdfDocument,
                                                                    int pageIndex, int annotationIndex) {
        checkAnnotationIndex(internalPdfDocument, pageIndex, annotationIndex);
        RpcClient client = Access.ensureConnection();

        PdfiumGetAnnotationRequestP.Builder req = PdfiumGetAnnotationRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);
        req.setPageIndex(pageIndex);
        req.setAnnotIndex(annotationIndex);

        PdfiumGetInkAnnotationStrokesResultP res = client.GetBlockingStub("getInkAnnotationStrokes")
                .pdfiumAnnotationGetInkAnnotationStrokesRequestP(req.build());

        if (res.getResultOrExceptionCase() == PdfiumGetInkAnnotationStrokesResultP.ResultOrExceptionCase.EXCEPTION) {
            throw Exception_Converter.fromProto(res.getException());
        }

        List<List<Point2D.Float>> strokes = new ArrayList<>();
        for (PdfiumInkStrokeP stroke : res.getResult().getStrokesList()) {
            List<Point2D.Float> points = new ArrayList<>();
            for (PdfiumInkPointP point : stroke.getPointsList()) {
                points.add(new Point2D.Float(point.getX(), point.getY()));
            }
            strokes.add(points);
        }
        return strokes;
    }
}
