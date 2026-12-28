package com.ironsoftware.ironpdf.image;

/**
 * Defines options when rasterizing (converting) an PDf to image objects and files.
 * <p>See: {@link com.ironsoftware.ironpdf.PdfDocument#toImages(String, String, ToImageOptions)} and {@link com.ironsoftware.ironpdf.PdfDocument#toBufferedImages(ToImageOptions options)}
 */
public class ToImageOptions {

    /**
     * The desired resolution of the output Images. Default is 96dpi.
     */
    private int dpi = 96;
    /**
     * The target maximum height of the output images. Default is null.
     */
    private Integer imageMaxHeight = null;
    /**
     * The target maximum width of the output images. Default is null.
     */
    private Integer imageMaxWidth = null;
    /**
     * Whether form fields and annotations are flattened into the page before the page is rendered. Default is false.
     */
    private boolean flatten = false;
    /**
     * The quality of JPEG image files, from 1 to 100. Default is 75.
     */
    private int jpegQuality = 75;

    /**
     * Gets whether form fields and annotations are flattened into the page before the page is rendered. The document does not change. Default is false.
     *
     * @return the value
     */
    public boolean isFlatten() {
        return flatten;
    }

    /**
     * Sets whether form fields and annotations are flattened into the page before the page is rendered. The document does not change. Default is false.
     *
     * @param flatten the value
     */
    public void setFlatten(boolean flatten) {
        this.flatten = flatten;
    }

    /**
     * Gets the quality of JPEG image files, from 1 (smallest file) to 100 (best quality). Default is 75.
     *
     * @return the JPEG quality
     */
    public int getJpegQuality() {
        return jpegQuality;
    }

    /**
     * Sets the quality of JPEG image files, from 1 (smallest file) to 100 (best quality). Default is 75.
     * It has no effect on the other file types, and on {@code toBufferedImages}.
     *
     * @param jpegQuality the JPEG quality
     */
    public void setJpegQuality(int jpegQuality) {
        if (jpegQuality < 1 || jpegQuality > 100) {
            throw new IllegalArgumentException("The JPEG quality must be from 1 to 100: " + jpegQuality);
        }
        this.jpegQuality = jpegQuality;
    }

    /**
     * Gets dpi. The desired resolution of the output Images. Default is 96dpi.
     *
     * @return the dpi
     */
    public int getDpi() {
        return dpi;
    }

    /**
     * Sets dpi. The desired resolution of the output Images. Default is 96dpi.
     *
     * @param dpi the dpi
     */
    public void setDpi(int dpi) {
        this.dpi = dpi;
    }

    /**
     * Gets image max height. The target maximum height of the output images. Default is null.
     *
     * @return the image max height
     */
    public Integer getImageMaxHeight() {
        return imageMaxHeight;
    }

    /**
     * Sets image max height. The target maximum height of the output images. Default is null.
     *
     * @param imageMaxHeight the image max height
     */
    public void setImageMaxHeight(Integer imageMaxHeight) {
        this.imageMaxHeight = imageMaxHeight;
    }

    /**
     * Gets image max width. The target maximum width of the output images. Default is null.
     *
     * @return the image max width
     */
    public Integer getImageMaxWidth() {
        return imageMaxWidth;
    }

    /**
     * Sets image max width. The target maximum width of the output images. Default is null.
     *
     * @param imageMaxWidth the image max width
     */
    public void setImageMaxWidth(Integer imageMaxWidth) {
        this.imageMaxWidth = imageMaxWidth;
    }
}



