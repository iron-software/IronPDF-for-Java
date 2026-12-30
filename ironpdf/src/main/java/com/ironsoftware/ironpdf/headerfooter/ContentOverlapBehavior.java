package com.ironsoftware.ironpdf.headerfooter;

/**
 * What {@code addHtmlHeader} and {@code addHtmlFooter} do when the header or footer would cover text or images that are
 * already on a page. Lines and other shapes are not checked, and content is never moved.
 */
public enum ContentOverlapBehavior {
    /**
     * No check (the default).
     */
    IGNORE("Ignore"),
    /**
     * Add the header or footer, and write a warning with the page indexes to the log of your application (SLF4J).
     */
    WARN("Warn"),
    /**
     * Fail with the page indexes, and do not change the document.
     */
    THROW("Throw");

    private final String engineName;

    ContentOverlapBehavior(String engineName) {
        this.engineName = engineName;
    }

    /**
     * Gets the name that IronPdfEngine uses.
     *
     * @return the name
     */
    public String getEngineName() {
        return engineName;
    }
}
