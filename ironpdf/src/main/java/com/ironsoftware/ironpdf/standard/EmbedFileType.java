package com.ironsoftware.ironpdf.standard;

/**
 * Types of file that can be embedded in a PDF/A document (PDF/A-3 or PDF/A-4e/4f).
 */
public enum EmbedFileType {
    /** XML file, for example a Factur-X / ZUGFeRD invoice. Only XML files get the Factur-X XMP metadata. */
    XML(".xml"),
    /** PDF file */
    PDF(".pdf"),
    /** PNG image */
    PNG(".png");

    private final String extension;

    EmbedFileType(String extension) {
        this.extension = extension;
    }

    /**
     * Gets the file extension, with the dot.
     *
     * @return the extension
     */
    public String getExtension() {
        return extension;
    }
}
