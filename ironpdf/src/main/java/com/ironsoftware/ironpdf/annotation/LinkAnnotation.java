package com.ironsoftware.ironpdf.annotation;
 
import com.ironsoftware.ironpdf.bookmark.BookmarkDestinations;
import com.ironsoftware.ironpdf.internal.staticapi.Annotation_Api;
 
import java.awt.Rectangle;
 
/**
 * Defines a clickable link annotation that navigates to a specific page within the same PDF
 * document, or that opens a web address. Useful for building custom tables of contents, cross-references, and in-document
 * navigation.
 *
 * <p>Mirrors {@code IronPdf.Annotations.LinkAnnotation} on the C# side.</p>
 *
 * <pre>{@code
 * // Add a link on page 0 that navigates to page 5:
 * LinkAnnotation link = new LinkAnnotation(0, 5);
 * link.setX(50);
 * link.setY(700);
 * link.setWidth(200);
 * link.setHeight(20);
 * pdf.getAnnotation().addLinkAnnotation(link);
 *
 * // Custom TOC link with contents text:
 * LinkAnnotation tocLink = new LinkAnnotation(0, 3, "Chapter 1 - Introduction");
 * tocLink.setX(72);
 * tocLink.setY(600);
 * tocLink.setWidth(300);
 * tocLink.setHeight(16);
 * pdf.getAnnotation().addLinkAnnotation(tocLink);
 *
 * // Web link:
 * LinkAnnotation webLink = new LinkAnnotation(0, "https://ironpdf.com");
 * webLink.setRectangle(new Rectangle(72, 560, 120, 16));
 * pdf.getAnnotation().addLinkAnnotation(webLink);
 * }</pre>
 *
 * <p>Changing a link that is already in the document with these setters does not change the PDF. Use
 * {@link AnnotationManager#setLinkAnnotationUri(int, int, String)} or
 * {@link AnnotationManager#setLinkAnnotationDestination(int, int, int)}.</p>
 *
 * <p>The link annotation creates a clickable region on the page. The region is invisible.
 * {@link #setShowBorder(boolean)} has no effect at present, because IronPdfEngine does not apply a border.</p>
 *
 * <p><b>Coordinate note:</b> {@link #setY(int)} sets the <em>bottom</em> edge of the clickable
 * area using PDF coordinates (origin at bottom-left of page).</p>
 */
public class LinkAnnotation {
 
    private int pageIndex;
    private int destinationPageIndex;
    private String uri;
    private LinkTargetType unresolvedTargetType = LinkTargetType.NONE;
    private BookmarkDestinations destinationType = BookmarkDestinations.PAGE;
    private int destinationLeft = 0;
    private int destinationRight = 0;
    private int destinationTop = 0;
    private int destinationBottom = 0;
    private int destinationZoom = 0;
 
    private int annotationIndex = -1;
 
    private Rectangle rectangle;
    private String colorCode;
    private boolean hidden = false;
    private String contents = "";
    private String title = "";
    private boolean showBorder = false;
 
    /**
     * Creates a link annotation on the specified page that navigates to a destination page.
     *
     * @param pageIndex            Zero-based index of the page where the link is placed.
     * @param destinationPageIndex Zero-based index of the page to navigate to when clicked.
     */
    public LinkAnnotation(int pageIndex, int destinationPageIndex) {
        this.pageIndex = pageIndex;
        this.destinationPageIndex = destinationPageIndex;
    }
 
    /**
     * Creates a link annotation on the specified page that navigates to a destination page,
     * with descriptive text for identification.
     *
     * @param pageIndex            Zero-based index of the page where the link is placed.
     * @param destinationPageIndex Zero-based index of the page to navigate to when clicked.
     * @param contents             Descriptive text for the link annotation.
     */
    public LinkAnnotation(int pageIndex, int destinationPageIndex, String contents) {
        this(pageIndex, destinationPageIndex);
        this.contents = contents == null ? "" : contents;
    }

    /**
     * Creates a link annotation on the specified page that opens a web address.
     *
     * @param pageIndex Zero-based index of the page where the link is placed.
     * @param uri       Web address to open. See {@link #setUri(String)} for the rules.
     * @throws IllegalArgumentException when the address is not allowed, see {@link #setUri(String)}
     */
    public LinkAnnotation(int pageIndex, String uri) {
        this.pageIndex = pageIndex;
        setUri(uri);
    }

    /**
     * Creates a link that was read from a document and that has no web address and no page of the document as target.
     *
     * @param pageIndex  Zero-based index of the page where the link is placed.
     * @param targetType {@link LinkTargetType#NONE} or {@link LinkTargetType#OTHER}.
     */
    LinkAnnotation(int pageIndex, LinkTargetType targetType) {
        this.pageIndex = pageIndex;
        this.destinationPageIndex = -1;
        this.unresolvedTargetType = targetType;
    }

    /**
     * Creates a link from what IronPdfEngine read in a document. For internal use.
     *
     * <p>The address comes from the PDF, so it is not checked: it can use any scheme.</p>
     *
     * @param pageIndex            Zero-based index of the page where the link is placed.
     * @param targetType           Where the link goes.
     * @param uri                  Web address, or {@code null}.
     * @param destinationPageIndex Zero-based index of the target page, or -1.
     * @return the link
     */
    public static LinkAnnotation fromDocument(int pageIndex, LinkTargetType targetType, String uri,
                                              int destinationPageIndex) {
        // Same rules as C#: a URI target without an address, or a page target that is not a page of this
        // document, is OTHER.
        boolean isUri = targetType == LinkTargetType.URI && uri != null && !uri.isEmpty();
        boolean isPage = targetType == LinkTargetType.PAGE && destinationPageIndex >= 0;
        LinkAnnotation link = new LinkAnnotation(pageIndex,
                targetType == LinkTargetType.NONE ? LinkTargetType.NONE : LinkTargetType.OTHER);
        if (isUri) {
            link.uri = uri;
        } else if (isPage) {
            link.destinationPageIndex = destinationPageIndex;
        }
        return link;
    }

    /**
     * @return where the link goes: a page ({@link #getDestinationPageIndex()}), a web address ({@link #getUri()}),
     * something else, or nowhere
     */
    public LinkTargetType getTargetType() {
        if (uri != null) {
            return LinkTargetType.URI;
        }
        return destinationPageIndex >= 0 ? LinkTargetType.PAGE : unresolvedTargetType;
    }

    /**
     * @return the web address this link opens, or {@code null} when it is not a web link
     */
    public String getUri() {
        return uri;
    }

    /**
     * Makes this a link to a web address, for example {@code https://ironpdf.com} or
     * {@code mailto:support@example.com}. {@link #getDestinationPageIndex()} is then -1.
     *
     * <p>IronPdfEngine stores the address as a PDF URI: a non-ASCII host becomes its Punycode form, and spaces and
     * other non-ASCII characters are percent-encoded. Schemes other than the ones below are allowed, so check
     * addresses that your users give you.</p>
     *
     * @param uri the web address
     * @throws IllegalArgumentException when the address is null or blank, has no scheme (write
     *                                  {@code https://www.example.com}, not {@code www.example.com}), or uses
     *                                  {@code javascript:}, {@code vbscript:}, {@code data:} or {@code file:}
     */
    public void setUri(String uri) {
        this.uri = Annotation_Api.validateLinkUri(uri);
        this.destinationPageIndex = -1;
    }

    /**
     * @return zero-based page index where this link annotation is placed
     */
    public int getPageIndex() {
        return pageIndex;
    }
 
    /**
     * @param pageIndex zero-based page index where this link annotation is placed
     */
    public void setPageIndex(int pageIndex) {
        this.pageIndex = pageIndex;
    }
 
    /**
     * @return zero-based page index this link navigates to when clicked, or -1 when it does not go to a page of
     * the document (see {@link #getTargetType()})
     */
    public int getDestinationPageIndex() {
        return destinationPageIndex;
    }
 
    /**
     * Makes this a link to a page. It is then no longer a web link.
     *
     * @param destinationPageIndex zero-based page index this link navigates to when clicked
     */
    public void setDestinationPageIndex(int destinationPageIndex) {
        this.destinationPageIndex = destinationPageIndex;
        if (destinationPageIndex >= 0) {
            this.uri = null;
        }
    }
 
    /**
     * @return the destination type controlling how the target page is displayed
     */
    public BookmarkDestinations getDestinationType() {
        return destinationType;
    }
 
    /**
     * @param destinationType destination type controlling how the target page is displayed
     */
    public void setDestinationType(BookmarkDestinations destinationType) {
        this.destinationType = destinationType == null ? BookmarkDestinations.PAGE : destinationType;
    }
 
    public int getDestinationLeft() {
        return destinationLeft;
    }
 
    public void setDestinationLeft(int destinationLeft) {
        this.destinationLeft = destinationLeft;
    }
 
    public int getDestinationRight() {
        return destinationRight;
    }
 
    public void setDestinationRight(int destinationRight) {
        this.destinationRight = destinationRight;
    }
 
    public int getDestinationTop() {
        return destinationTop;
    }
 
    public void setDestinationTop(int destinationTop) {
        this.destinationTop = destinationTop;
    }
 
    public int getDestinationBottom() {
        return destinationBottom;
    }
 
    public void setDestinationBottom(int destinationBottom) {
        this.destinationBottom = destinationBottom;
    }
 
    public int getDestinationZoom() {
        return destinationZoom;
    }
 
    public void setDestinationZoom(int destinationZoom) {
        this.destinationZoom = destinationZoom;
    }
 
    /**
     * @return annotation index on its page, or -1 if not yet added
     */
    public int getAnnotationIndex() {
        return annotationIndex;
    }
 
    public void setAnnotationIndex(int annotationIndex) {
        this.annotationIndex = annotationIndex;
    }
 
    /**
     * @return horizontal position from the LEFT edge of the page, in points, or -1 if not set
     */
    public int getX() {
        return rectangle == null ? -1 : rectangle.x;
    }
 
    public void setX(int x) {
        if (rectangle == null) {
            rectangle = new Rectangle();
        }
        rectangle.x = x;
    }
 
    /**
     * @return vertical position from the BOTTOM edge of the page, in points, or -1 if not set
     */
    public int getY() {
        return rectangle == null ? -1 : rectangle.y;
    }
 
    public void setY(int y) {
        if (rectangle == null) {
            rectangle = new Rectangle();
        }
        rectangle.y = y;
    }
 
    public int getWidth() {
        return rectangle == null ? -1 : rectangle.width;
    }
 
    public void setWidth(int width) {
        if (rectangle == null) {
            rectangle = new Rectangle();
        }
        rectangle.width = width;
    }
 
    public int getHeight() {
        return rectangle == null ? -1 : rectangle.height;
    }
 
    public void setHeight(int height) {
        if (rectangle == null) {
            rectangle = new Rectangle();
        }
        rectangle.height = height;
    }
 
    /**
     * @return the clickable area of the link (may be null if not set)
     */
    public Rectangle getRectangle() {
        return rectangle;
    }
 
    public void setRectangle(Rectangle rectangle) {
        this.rectangle = rectangle;
    }
 
    /**
     * @return color code for the link border (CSS {@code #RRGGBB} format) or null
     */
    public String getColorCode() {
        return colorCode;
    }
 
    /**
     * @param colorCode color code for the link border (CSS {@code #RRGGBB} format) or null
     */
    public void setColorCode(String colorCode) {
        this.colorCode = colorCode;
    }
 
    /**
     * @return whether the link annotation is hidden from users
     */
    public boolean isHidden() {
        return hidden;
    }
 
    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }
 
    /**
     * @return descriptive text content for this link annotation
     */
    public String getContents() {
        return contents;
    }
 
    public void setContents(String contents) {
        this.contents = contents == null ? "" : contents;
    }
 
    /**
     * @return title of the link annotation
     */
    public String getTitle() {
        return title;
    }
 
    public void setTitle(String title) {
        this.title = title == null ? "" : title;
    }
 
    /**
     * @return the value of {@link #setShowBorder(boolean)} (default {@code false})
     */
    public boolean isShowBorder() {
        return showBorder;
    }
 
    /**
     * Asks for a visible border.
     * <p>Has no effect at present: IronPdfEngine does not apply a border to a link that IronPDF adds.</p>
     *
     * @param showBorder {@code true} for a visible border
     */
    public void setShowBorder(boolean showBorder) {
        this.showBorder = showBorder;
    }
 
    /**
     * @return a string representation of this link annotation, e.g.
     * {@code "Link on page 2 -> page 5: My Link"}
     */
    @Override
    public String toString() {
        String target;
        switch (getTargetType()) {
            case URI:
                target = uri;
                break;
            case PAGE:
                target = "page " + destinationPageIndex;
                break;
            case OTHER:
                target = "other target";
                break;
            default:
                target = "unknown destination";
        }
        return "Link on page " + pageIndex + " -> " + target + ": " + contents;
    }
}