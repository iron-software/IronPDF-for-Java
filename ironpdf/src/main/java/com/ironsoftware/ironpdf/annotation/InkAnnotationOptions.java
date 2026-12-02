package com.ironsoftware.ironpdf.annotation;

/**
 * Options for {@link AnnotationManager#addInkAnnotation(int, java.util.List, InkAnnotationOptions)}: the stroke
 * color, the stroke width and whether the annotation is hidden.
 *
 * <p>Mirrors the optional parameters of {@code IronPdf.PdfDocument.AddInkAnnotation} on the C# side.</p>
 *
 * <pre>{@code
 * InkAnnotationOptions options = new InkAnnotationOptions();
 * options.setColorCode("#800000FF"); // #AARRGGBB: semi-transparent blue
 * options.setStrokeWidth(2);
 * pdf.getAnnotation().addInkAnnotation(0, strokes, options);
 * }</pre>
 */
public class InkAnnotationOptions {

    private String colorCode = null;
    private float strokeWidth = 1.0f;
    private boolean hidden = false;

    /**
     * Gets the stroke color.
     *
     * @return the color as a hex string, or {@code null} for the engine's default color
     */
    public String getColorCode() {
        return colorCode;
    }

    /**
     * Sets the stroke color as a hex string: {@code #RRGGBB}, or {@code #AARRGGBB} where {@code AA} is the
     * opacity ({@code 00} transparent, {@code FF} opaque). {@code #RGB} and the same values without {@code #} are
     * also accepted; any other value is rejected when the annotation is added. {@code null} or empty uses the
     * engine's default color.
     *
     * @param colorCode the color
     */
    public void setColorCode(String colorCode) {
        this.colorCode = colorCode;
    }

    /**
     * Gets the stroke width in user-space units (points).
     *
     * @return the stroke width; 1 by default
     */
    public float getStrokeWidth() {
        return strokeWidth;
    }

    /**
     * Sets the stroke width in user-space units (points). Values less than or equal to 0 are drawn as 1. NaN or a
     * value above 1,000,000,000 is rejected when the annotation is added.
     *
     * @param strokeWidth the stroke width
     */
    public void setStrokeWidth(float strokeWidth) {
        this.strokeWidth = strokeWidth;
    }

    /**
     * Gets whether the annotation is hidden.
     *
     * @return true if hidden; false by default
     */
    public boolean isHidden() {
        return hidden;
    }

    /**
     * Sets whether the annotation is hidden.
     *
     * @param hidden true to hide the annotation
     */
    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }
}
