package com.ironsoftware.ironpdf.standard;

/**
 * Relationship of an embedded file (Associated File) to the PDF/A document.
 */
public enum AFRelationship {
    /** Alternative representation of the document content, for example the XML of a Factur-X invoice */
    ALTERNATIVE(0),
    /** Data used to create the document */
    DATA(1),
    /** Original source of the document */
    SOURCE(2),
    /** Supplementary material */
    SUPPLEMENT(3),
    /** Relationship not known */
    UNSPECIFIED(4);

    private final int value;

    AFRelationship(int value) {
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
