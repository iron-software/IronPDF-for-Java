package com.ironsoftware.ironpdf.standard;

/**
 * Namespace URI of the PDF/A extension schema written to the XMP metadata for an embedded XML file.
 */
public enum SchemaNamespace {
    /** urn:zugferd:pdfa:CrossIndustryDocument:invoice:1p0# */
    ZUGFERD1(0),
    /** urn:zugferd:pdfa:CrossIndustryDocument:invoice:2p0# */
    ZUGFERD2(1),
    /** urn:ferd:pdfa:CrossIndustryDocument:invoice:1p0# */
    FERD(2),
    /** urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0# */
    FACTUR_X(3),
    /** urn:etda:uncefact:data:standard:Invoice_CrossIndustryInvoice:2# */
    ETDA(4);

    private final int value;

    SchemaNamespace(int value) {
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
