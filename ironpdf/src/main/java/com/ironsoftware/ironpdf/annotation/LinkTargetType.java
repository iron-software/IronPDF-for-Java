package com.ironsoftware.ironpdf.annotation;

/**
 * Where a link annotation goes when it is clicked. See {@link LinkAnnotation#getTargetType()}.
 *
 * <p>Mirrors {@code LinkTargetType} on the C# side. The ordinals are the values on the wire, so the order must
 * not change.</p>
 */
public enum LinkTargetType {
    /** The link has no target, or IronPdfEngine is earlier than 2027.1 and does not report it. */
    NONE,
    /** The link goes to a page of the same document. */
    PAGE,
    /** The link opens a web address. */
    URI,
    /** Something else: for example a JavaScript action, a launch action, or a page of another file. */
    OTHER
}
