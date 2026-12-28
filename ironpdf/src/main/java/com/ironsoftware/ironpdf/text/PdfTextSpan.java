package com.ironsoftware.ironpdf.text;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Text of one line that has the same font, font size and color.
 */
public final class PdfTextSpan {
    private final List<PdfTextObject> textObjects;
    private final String contents;
    private final Rectangle2D.Double boundingBox;
    private final double fontSize;
    private final long fontObjectNumber;
    private final String color;

    PdfTextSpan(List<PdfTextObject> textObjects) {
        this.textObjects = Collections.unmodifiableList(new ArrayList<>(textObjects));
        this.contents = textObjects.stream().map(PdfTextObject::getContents).collect(Collectors.joining(""));
        this.boundingBox = TextStructureBuilder.union(
                textObjects.stream().map(PdfTextObject::getBoundingBox).collect(Collectors.toList()));
        PdfTextObject first = textObjects.get(0);
        this.fontSize = first.getEffectiveFontSize();
        this.fontObjectNumber = first.getFontObjectNumber();
        this.color = first.getColor();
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
     * Gets the bounding box in points. X and Y are the bottom left corner, measured from the bottom left corner of
     * the page. You can give it to {@code PdfDocument.redactRegions}.
     *
     * @return the bounding box
     */
    public Rectangle2D.Double getBoundingBox() {
        return PdfTextObject.copy(boundingBox);
    }

    /**
     * Gets the font size in points as it is shown on the page.
     *
     * @return the font size
     */
    public double getFontSize() {
        return fontSize;
    }

    /**
     * Gets the object number of the font. See {@code PdfDocument.getFonts}.
     *
     * @return the object number
     */
    public long getFontObjectNumber() {
        return fontObjectNumber;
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
     * Gets the text objects of the span, from left to right.
     *
     * @return the list
     */
    public List<PdfTextObject> getTextObjects() {
        return textObjects;
    }
}
