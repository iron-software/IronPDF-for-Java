package com.ironsoftware.ironpdf.redaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What {@code PdfDocument.redactRegions} did with the images in the regions.
 */
public final class RedactRegionsResult {
    private final boolean imageRedactionSupported;
    private final int unredactedImageCount;
    private final List<Integer> pagesWithUnredactedImages;
    private final int sharedImagesRedactedInPlace;

    /**
     * Instantiates a new result.
     *
     * @param imageRedactionSupported     see {@link #isImageRedactionSupported()}
     * @param unredactedImageCount        see {@link #getUnredactedImageCount()}
     * @param pagesWithUnredactedImages   see {@link #getPagesWithUnredactedImages()}
     * @param sharedImagesRedactedInPlace see {@link #getSharedImagesRedactedInPlace()}
     */
    public RedactRegionsResult(boolean imageRedactionSupported, int unredactedImageCount,
                               List<Integer> pagesWithUnredactedImages, int sharedImagesRedactedInPlace) {
        this.imageRedactionSupported = imageRedactionSupported;
        this.unredactedImageCount = unredactedImageCount;
        this.pagesWithUnredactedImages = Collections.unmodifiableList(new ArrayList<>(pagesWithUnredactedImages));
        this.sharedImagesRedactedInPlace = sharedImagesRedactedInPlace;
    }

    /**
     * False when the connected IronPdfEngine is too old to redact image data. Then the original data of every image in
     * a region is still in the document.
     *
     * @return whether image data can be redacted
     */
    public boolean isImageRedactionSupported() {
        return imageRedactionSupported;
    }

    /**
     * Gets the number of images that could not be redacted. Their original data is still in the document.
     *
     * @return the number of images
     */
    public int getUnredactedImageCount() {
        return unredactedImageCount;
    }

    /**
     * Gets the pages that have an image that could not be redacted.
     *
     * @return the page indexes
     */
    public List<Integer> getPagesWithUnredactedImages() {
        return pagesWithUnredactedImages;
    }

    /**
     * Gets the number of redacted images that are also shown in another place, so the redaction shows there too.
     *
     * @return the number of images
     */
    public int getSharedImagesRedactedInPlace() {
        return sharedImagesRedactedInPlace;
    }

    /**
     * Describes the image data that is still in the document.
     *
     * @return the description, or null when all image data in the regions was removed
     */
    public String describeUnredactedImages() {
        if (!imageRedactionSupported) {
            return "The connected IronPdfEngine is too old to redact image data, so any image in the redacted region(s) "
                    + "may still contain the original image data. Update IronPdfEngine.";
        }
        if (unredactedImageCount > 0) {
            return unredactedImageCount + " image(s) on page(s) " + pagesWithUnredactedImages
                    + " could not be redacted and still contain the original image data.";
        }
        return null;
    }
}
