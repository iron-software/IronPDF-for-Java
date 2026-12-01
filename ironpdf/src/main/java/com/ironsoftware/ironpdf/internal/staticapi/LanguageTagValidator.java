package com.ironsoftware.ironpdf.internal.staticapi;

import java.util.regex.Pattern;

/**
 * Checks BCP-47 (RFC 5646) language tags given for the PDF/UA catalog /Lang entry.
 * <p>Only the syntax is checked, not the IANA registry, so any well-formed tag (including ones with no
 * NaturalLanguages member, such as "nb-NO" or "sr-Latn-RS") passes. Kept identical to IronSoftware.Pdfium's
 * LanguageTag check, which IronPdfEngine applies again.</p>
 * <p>The primary language subtag must be 2 or 3 letters. RFC 5646 syntax also allows 4 (reserved) and 5-8
 * letters, but the IANA registry has none, and allowing them would let language names such as "Polish" or
 * "English" through as if they were tags.</p>
 */
public final class LanguageTagValidator {

    // RFC 5646 section 2.1: langtag / privateuse.
    private static final Pattern WELL_FORMED = Pattern.compile(
            "(?:"
                    + "[A-Za-z]{2,3}(?:-[A-Za-z]{3}){0,3}"                   // language, extlang
                    + "(?:-[A-Za-z]{4})?"                                     // script
                    + "(?:-(?:[A-Za-z]{2}|[0-9]{3}))?"                        // region
                    + "(?:-(?:[A-Za-z0-9]{5,8}|[0-9][A-Za-z0-9]{3}))*"       // variant
                    + "(?:-[0-9A-WY-Za-wy-z](?:-[A-Za-z0-9]{2,8})+)*"         // extension
                    + "(?:-[Xx](?:-[A-Za-z0-9]{1,8})+)?"                      // privateuse
                    + "|[Xx](?:-[A-Za-z0-9]{1,8})+"
                    + ")");

    private LanguageTagValidator() {
    }

    /**
     * @param tag the language tag
     * @return true when {@code tag}, ignoring surrounding white space, is a well-formed BCP-47 tag
     */
    public static boolean isWellFormed(String tag) {
        return tag != null && WELL_FORMED.matcher(tag.trim()).matches();
    }

    /**
     * @param tag the language tag
     * @return {@code tag} without surrounding white space
     * @throws IllegalArgumentException when the tag is null, empty or not a well-formed BCP-47 tag
     */
    public static String validate(String tag) {
        if (tag == null || tag.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "The language tag must not be null or empty. Use a BCP-47 tag such as \"en\" or \"nb-NO\".");
        }
        String trimmed = tag.trim();
        if (!WELL_FORMED.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("'" + tag
                    + "' is not a well-formed BCP-47 language tag. Use a tag such as \"en\", \"pl-PL\" or \"zh-Hant-TW\".");
        }
        return trimmed;
    }
}
