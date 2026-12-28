package com.ironsoftware.ironpdf.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The result of {@code PdfDocument.scan}.
 */
public final class PdfScanResult {
    private final List<String> risks;

    /**
     * Instantiates a new scan result.
     *
     * @param risks the names of the rules that matched
     */
    public PdfScanResult(List<String> risks) {
        this.risks = Collections.unmodifiableList(new ArrayList<>(risks));
    }

    /**
     * Whether a rule matched.
     *
     * @return true when there is at least one risk
     */
    public boolean isDetected() {
        return !risks.isEmpty();
    }

    /**
     * Gets the names of the rules that matched.
     *
     * @return the rule names
     */
    public List<String> getRisks() {
        return risks;
    }
}
