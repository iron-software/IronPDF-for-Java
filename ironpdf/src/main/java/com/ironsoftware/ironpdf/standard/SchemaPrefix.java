package com.ironsoftware.ironpdf.standard;

/**
 * Prefix of the PDF/A extension schema written to the XMP metadata for an embedded XML file.
 */
public enum SchemaPrefix {
    /** zf */
    ZF(0),
    /** fx */
    FX(1),
    /** rsm */
    RSM(2);

    private final int value;

    SchemaPrefix(int value) {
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
}
