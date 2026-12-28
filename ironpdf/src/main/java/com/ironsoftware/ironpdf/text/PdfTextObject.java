package com.ironsoftware.ironpdf.text;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;

/**
 * A piece of text on a PDF page, as it is stored in the PDF. It can be a word, a part of a word or a line.
 */
public final class PdfTextObject {
    private final String contents;
    private final int pageIndex;
    private final Rectangle2D.Double boundingBox;
    private final String color;
    private final double fontSize;
    private final long fontObjectNumber;
    private final AffineTransform matrix;

    /**
     * Instantiates a new text object.
     *
     * @param contents         the text
     * @param pageIndex        the page index
     * @param boundingBox      the bounding box, see {@link #getBoundingBox()}
     * @param color            the color, for example #FF0000
     * @param fontSize         the font size before the matrix is applied
     * @param fontObjectNumber the object number of the font
     * @param matrix           the text matrix
     */
    public PdfTextObject(String contents, int pageIndex, Rectangle2D boundingBox, String color, double fontSize,
                         long fontObjectNumber, AffineTransform matrix) {
        this.contents = contents;
        this.pageIndex = pageIndex;
        this.boundingBox = copy(boundingBox);
        this.color = color;
        this.fontSize = fontSize;
        this.fontObjectNumber = fontObjectNumber;
        this.matrix = new AffineTransform(matrix);
    }

    static Rectangle2D.Double copy(Rectangle2D box) {
        return new Rectangle2D.Double(box.getX(), box.getY(), box.getWidth(), box.getHeight());
    }

    /**
     * Gets the text.
     *
     * @return the text
     */
    public String getContents() {
        return contents;
    }

    /**
     * Gets the page index. The first page has index 0.
     *
     * @return the page index
     */
    public int getPageIndex() {
        return pageIndex;
    }

    /**
     * Gets the bounding box in points. X and Y are the bottom left corner, measured from the bottom left corner of
     * the page. You can give it to {@code PdfDocument.redactRegions}.
     *
     * @return the bounding box
     */
    public Rectangle2D.Double getBoundingBox() {
        return copy(boundingBox);
    }

    /**
     * Gets the color, for example #FF0000.
     *
     * @return the color
     */
    public String getColor() {
        return color;
    }

    /**
     * Gets the font size before the {@link #getMatrix() matrix} is applied.
     *
     * @return the font size
     */
    public double getFontSize() {
        return fontSize;
    }

    /**
     * Gets the font size in points as it is shown on the page.
     *
     * @return the font size
     */
    public double getEffectiveFontSize() {
        return Math.abs(fontSize) * Math.sqrt(Math.abs(matrix.getDeterminant()));
    }

    /**
     * Gets the object number of the font. See {@code PdfDocument.getFonts}. 0 means that the text has no font.
     *
     * @return the object number
     */
    public long getFontObjectNumber() {
        return fontObjectNumber;
    }

    /**
     * Gets the text matrix.
     *
     * @return the matrix
     */
    public AffineTransform getMatrix() {
        return new AffineTransform(matrix);
    }
}
