package com.ironsoftware.ironpdf.text;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A block of lines that belong together, for example a paragraph.
 * {@link #getContents()} has a line break between the lines.
 */
public final class PdfTextBlock {
    private final List<PdfTextLine> lines;
    private final String contents;
    private final Rectangle2D.Double boundingBox;

    PdfTextBlock(List<PdfTextLine> lines) {
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
        this.contents = lines.stream().map(PdfTextLine::getContents).collect(Collectors.joining("\n"));
        this.boundingBox = TextStructureBuilder.union(
                lines.stream().map(PdfTextLine::getBoundingBox).collect(Collectors.toList()));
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
     * Gets the lines of the block, from top to bottom.
     *
     * @return the list
     */
    public List<PdfTextLine> getLines() {
        return lines;
    }
}
