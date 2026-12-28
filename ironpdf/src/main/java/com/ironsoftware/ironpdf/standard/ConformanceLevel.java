package com.ironsoftware.ironpdf.standard;

/**
 * Factur-X / ZUGFeRD conformance level written to the XMP metadata for an embedded XML file.
 */
public enum ConformanceLevel {
    /** MINIMUM */
    MINIMUM(0),
    /** BASICWL */
    BASICWL(1),
    /** BASIC */
    BASIC(2),
    /** COMFORT */
    COMFORT(3),
    /** EN16931 */
    EN16931(4),
    /** XRECHNUNG */
    XRECHNUNG(5),
    /** EXTENDED */
    EXTENDED(6);

    private final int value;

    ConformanceLevel(int value) {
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
