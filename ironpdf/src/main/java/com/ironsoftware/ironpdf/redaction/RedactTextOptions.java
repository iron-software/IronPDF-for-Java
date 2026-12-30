package com.ironsoftware.ironpdf.redaction;

/**
 * Options for {@code PdfDocument.redactText}.
 */
public class RedactTextOptions {
    private boolean caseSensitive = false;
    private boolean onlyMatchWholeWords = true;
    private boolean drawRectangles = true;
    private String replacementText = "*";

    /**
     * Gets whether upper and lower case must match. Default is false.
     *
     * @return the value
     */
    public boolean isCaseSensitive() {
        return caseSensitive;
    }

    /**
     * Sets whether upper and lower case must match. Default is false.
     *
     * @param caseSensitive the value
     */
    public void setCaseSensitive(boolean caseSensitive) {
        this.caseSensitive = caseSensitive;
    }

    /**
     * Gets whether only complete words match. Default is true.
     *
     * @return the value
     */
    public boolean isOnlyMatchWholeWords() {
        return onlyMatchWholeWords;
    }

    /**
     * Sets whether only complete words match. Default is true.
     *
     * @param onlyMatchWholeWords the value
     */
    public void setOnlyMatchWholeWords(boolean onlyMatchWholeWords) {
        this.onlyMatchWholeWords = onlyMatchWholeWords;
    }

    /**
     * Gets whether a black rectangle covers the redacted text. Default is true.
     *
     * @return the value
     */
    public boolean isDrawRectangles() {
        return drawRectangles;
    }

    /**
     * Sets whether a black rectangle covers the redacted text. Default is true.
     *
     * @param drawRectangles the value
     */
    public void setDrawRectangles(boolean drawRectangles) {
        this.drawRectangles = drawRectangles;
    }

    /**
     * Gets the text that replaces the redacted text. One character is repeated to fill the width of the redacted text.
     * A longer text is cut off at that width, and appears more than once when the PDF stores the redacted text in
     * pieces, for example "SECRET-" and "CARD". Default is "*".
     *
     * @return the value
     */
    public String getReplacementText() {
        return replacementText;
    }

    /**
     * Sets the text that replaces the redacted text. One character is repeated to fill the width of the redacted text.
     * A longer text is cut off at that width, and appears more than once when the PDF stores the redacted text in
     * pieces, for example "SECRET-" and "CARD". Default is "*".
     *
     * @param replacementText the value
     */
    public void setReplacementText(String replacementText) {
        this.replacementText = replacementText;
    }
}
