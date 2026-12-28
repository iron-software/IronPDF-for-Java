package com.ironsoftware.ironpdf.text;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A line of text. A superscript or subscript is a part of its line.
 */
public final class PdfTextLine {
    private final List<PdfTextSpan> spans;
    private final String contents;
    private final Rectangle2D.Double boundingBox;

    PdfTextLine(List<PdfTextSpan> spans) {
        this.spans = Collections.unmodifiableList(new ArrayList<>(spans));
        this.contents = spans.stream().map(PdfTextSpan::getContents).collect(Collectors.joining(""));
        this.boundingBox = TextStructureBuilder.union(
                spans.stream().map(PdfTextSpan::getBoundingBox).collect(Collectors.toList()));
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
     * Gets the spans of the line, from left to right.
     *
     * @return the list
     */
    public List<PdfTextSpan> getSpans() {
        return spans;
    }
}
