package com.ironsoftware.ironpdf.font;

/**
 * Type of a font in a PDF document.
 */
public enum PdfFontType {
    /** Unknown type */
    UNKNOWN(0),
    /** A composite font. {@link PdfFontInfo#getDescendantFontObjectNumber()} is the font that has the glyphs. */
    TYPE0(1),
    /** Type 1 */
    TYPE1(2),
    /** Multiple master Type 1 */
    MM_TYPE1(3),
    /** Type 3 */
    TYPE3(4),
    /** TrueType */
    TRUE_TYPE(5),
    /** Descendant font with Type 1 (CFF) glyphs */
    CID_FONT_TYPE0(6),
    /** Descendant font with TrueType glyphs */
    CID_FONT_TYPE2(7);

    private final int value;

    PdfFontType(int value) {
        this.value = value;
    }

    /**
     * Gets the value that IronPdfEngine uses.
     *
     * @return the value
     */
    public int getValue() {
        return value;
    }

    /**
     * Gets the type of a value.
     *
     * @param value the value that IronPdfEngine uses
     * @return the type, or {@link #UNKNOWN}
     */
    public static PdfFontType fromValue(int value) {
        for (PdfFontType type : values()) {
            if (type.value == value) {
                return type;
            }
        }
        return UNKNOWN;
    }
}
