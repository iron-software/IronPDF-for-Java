package com.ironsoftware.ironpdf.standard;

/**
 * Version written to the XMP metadata for an embedded XML file.
 */
public enum PropertyVersion {
    /** 1.0 */
    V1(0),
    /** 2.0 */
    V2(1),
    /** 1p0 */
    V1P0(2),
    /** 2p0 */
    V2P0(3);

    private final int value;

    PropertyVersion(int value) {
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
