package com.ironsoftware.ironpdf.font;

/**
 * The 14 standard PDF fonts. PDF viewers have these fonts, so they need no font file.
 */
public enum StandardFont {
    /** Courier */
    COURIER("Courier"),
    /** Courier-Bold */
    COURIER_BOLD("Courier-Bold"),
    /** Courier-BoldOblique */
    COURIER_BOLD_OBLIQUE("Courier-BoldOblique"),
    /** Courier-Oblique */
    COURIER_OBLIQUE("Courier-Oblique"),
    /** Helvetica */
    HELVETICA("Helvetica"),
    /** Helvetica-Bold */
    HELVETICA_BOLD("Helvetica-Bold"),
    /** Helvetica-BoldOblique */
    HELVETICA_BOLD_OBLIQUE("Helvetica-BoldOblique"),
    /** Helvetica-Oblique */
    HELVETICA_OBLIQUE("Helvetica-Oblique"),
    /** Times-Roman */
    TIMES_ROMAN("Times-Roman"),
    /** Times-Bold */
    TIMES_BOLD("Times-Bold"),
    /** Times-BoldItalic */
    TIMES_BOLD_ITALIC("Times-BoldItalic"),
    /** Times-Italic */
    TIMES_ITALIC("Times-Italic"),
    /** Symbol */
    SYMBOL("Symbol"),
    /** ZapfDingbats */
    ZAPF_DINGBATS("ZapfDingbats");

    private final String fontName;

    StandardFont(String fontName) {
        this.fontName = fontName;
    }

    /**
     * Gets the name of the font in a PDF.
     *
     * @return the name
     */
    public String getFontName() {
        return fontName;
    }
}
