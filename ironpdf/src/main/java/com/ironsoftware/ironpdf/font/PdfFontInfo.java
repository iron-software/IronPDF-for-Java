package com.ironsoftware.ironpdf.font;

/**
 * A font in a PDF document. See {@code PdfDocument.getFonts}.
 */
public final class PdfFontInfo {
    private final long objectNumber;
    private final String name;
    private final PdfFontType type;
    private final boolean embedded;
    private final boolean subsetted;
    private final long descendantFontObjectNumber;

    /**
     * Instantiates a new font info.
     *
     * @param objectNumber               the object number
     * @param name                       the name
     * @param type                       the type
     * @param embedded                   whether the font file is in the document
     * @param subsetted                  whether only the used glyphs are in the document
     * @param descendantFontObjectNumber the object number of the descendant font, or 0
     */
    public PdfFontInfo(long objectNumber, String name, PdfFontType type, boolean embedded, boolean subsetted,
                       long descendantFontObjectNumber) {
        this.objectNumber = objectNumber;
        this.name = name;
        this.type = type;
        this.embedded = embedded;
        this.subsetted = subsetted;
        this.descendantFontObjectNumber = descendantFontObjectNumber;
    }

    /**
     * Gets the number that identifies the font in the document.
     *
     * @return the object number
     */
    public long getObjectNumber() {
        return objectNumber;
    }

    /**
     * Gets the font name. A subset has a prefix, for example BAAAAA+Arial.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the type.
     *
     * @return the type
     */
    public PdfFontType getType() {
        return type;
    }

    /**
     * Whether the font file is in the document.
     *
     * @return true when the font is embedded
     */
    public boolean isEmbedded() {
        return embedded;
    }

    /**
     * Whether only the used glyphs of the font are in the document.
     *
     * @return true when the font is a subset
     */
    public boolean isSubsetted() {
        return subsetted;
    }

    /**
     * Gets the object number of the descendant font of a {@link PdfFontType#TYPE0} font.
     *
     * @return the object number, or 0
     */
    public long getDescendantFontObjectNumber() {
        return descendantFontObjectNumber;
    }

    @Override
    public String toString() {
        return objectNumber + " " + name + " (" + type + (embedded ? ", embedded" : "") + ")";
    }
}
