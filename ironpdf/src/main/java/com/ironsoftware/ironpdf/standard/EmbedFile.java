package com.ironsoftware.ironpdf.standard;

import java.nio.file.Path;
import java.util.Locale;

/**
 * A file to embed in a PDF/A document as an Associated File, with its configuration.
 * <pre>{@code
 * EmbedFile invoice = new EmbedFile(Paths.get("factur-x.xml"));
 * invoice.setConformanceLevel(ConformanceLevel.EN16931);
 * pdf.convertToPdfA(PdfAVersions.PdfA3b, Collections.singletonList(invoice)).saveAs("invoice.pdf");
 * }</pre>
 */
public class EmbedFile {
    private String embedFileName = null;
    private String afDesc = "";
    private AFRelationship afRelationship = null;
    private ConformanceLevel conformanceLevel = ConformanceLevel.EN16931;
    private SchemaNamespace schemaNamespace = SchemaNamespace.FACTUR_X;
    private SchemaPrefix schemaPrefix = SchemaPrefix.FX;
    private PropertyVersion propertyVersion = PropertyVersion.V1;
    private final Path path;
    private final byte[] content;
    private final EmbedFileType type;

    /**
     * A file on disk.
     *
     * @param path the path. It must end in .xml, .pdf or .png.
     */
    public EmbedFile(Path path) {
        this.path = path;
        this.content = null;
        this.type = typeOf(path);
    }

    /**
     * The content of a file.
     *
     * @param content the content
     * @param type    the type of the file
     */
    public EmbedFile(byte[] content, EmbedFileType type) {
        if (content == null || type == null) {
            throw new IllegalArgumentException("The content and the type of an embedded file are required.");
        }
        this.path = null;
        this.content = content.clone();
        this.type = type;
    }

    private static EmbedFileType typeOf(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        for (EmbedFileType type : EmbedFileType.values()) {
            if (name.endsWith(type.getExtension())) {
                return type;
            }
        }
        throw new IllegalArgumentException("The type of the file " + path.getFileName()
                + " is not supported. Supported types are .xml, .pdf and .png.");
    }

    /**
     * Gets the path of the file.
     *
     * @return the path, or null for a byte array
     */
    public Path getPath() {
        return path;
    }

    /**
     * Gets the content of the file.
     *
     * @return the content, or null for a path
     */
    public byte[] getContent() {
        return content == null ? null : content.clone();
    }

    /**
     * Gets the type of the file.
     *
     * @return the type
     */
    public EmbedFileType getType() {
        return type;
    }

    /**
     * Gets the name of the file in the PDF. The extension is added when it is missing. Default is null: the file name of the path, or untitledXML.xml, untitledPDF.pdf or untitledPNG.png for a byte array.
     *
     * @return the value
     */
    public String getEmbedFileName() {
        return embedFileName;
    }

    /**
     * Sets the name of the file in the PDF. The extension is added when it is missing. Default is null: the file name of the path, or untitledXML.xml, untitledPDF.pdf or untitledPNG.png for a byte array.
     *
     * @param embedFileName the value
     */
    public void setEmbedFileName(String embedFileName) {
        this.embedFileName = embedFileName;
    }

    /**
     * Gets the description of the Associated File. Default is an empty string.
     *
     * @return the value
     */
    public String getAfDesc() {
        return afDesc;
    }

    /**
     * Sets the description of the Associated File. Default is an empty string.
     *
     * @param afDesc the value
     */
    public void setAfDesc(String afDesc) {
        this.afDesc = afDesc;
    }

    /**
     * Gets the relationship of the file to the document. Default is null: ALTERNATIVE for XML, UNSPECIFIED for other files.
     *
     * @return the value
     */
    public AFRelationship getAfRelationship() {
        return afRelationship;
    }

    /**
     * Sets the relationship of the file to the document. Default is null: ALTERNATIVE for XML, UNSPECIFIED for other files.
     *
     * @param afRelationship the value
     */
    public void setAfRelationship(AFRelationship afRelationship) {
        this.afRelationship = afRelationship;
    }

    /**
     * Gets the conformance level in the XMP metadata. XML files only. Default is EN16931.
     *
     * @return the value
     */
    public ConformanceLevel getConformanceLevel() {
        return conformanceLevel;
    }

    /**
     * Sets the conformance level in the XMP metadata. XML files only. Default is EN16931.
     *
     * @param conformanceLevel the value
     */
    public void setConformanceLevel(ConformanceLevel conformanceLevel) {
        this.conformanceLevel = conformanceLevel;
    }

    /**
     * Gets the namespace of the XMP extension schema. XML files only. Default is FACTUR_X.
     *
     * @return the value
     */
    public SchemaNamespace getSchemaNamespace() {
        return schemaNamespace;
    }

    /**
     * Sets the namespace of the XMP extension schema. XML files only. Default is FACTUR_X.
     *
     * @param schemaNamespace the value
     */
    public void setSchemaNamespace(SchemaNamespace schemaNamespace) {
        this.schemaNamespace = schemaNamespace;
    }

    /**
     * Gets the prefix of the XMP extension schema. XML files only. Default is FX.
     *
     * @return the value
     */
    public SchemaPrefix getSchemaPrefix() {
        return schemaPrefix;
    }

    /**
     * Sets the prefix of the XMP extension schema. XML files only. Default is FX.
     *
     * @param schemaPrefix the value
     */
    public void setSchemaPrefix(SchemaPrefix schemaPrefix) {
        this.schemaPrefix = schemaPrefix;
    }

    /**
     * Gets the version in the XMP metadata. XML files only. Default is V1.
     *
     * @return the value
     */
    public PropertyVersion getPropertyVersion() {
        return propertyVersion;
    }

    /**
     * Sets the version in the XMP metadata. XML files only. Default is V1.
     *
     * @param propertyVersion the value
     */
    public void setPropertyVersion(PropertyVersion propertyVersion) {
        this.propertyVersion = propertyVersion;
    }
}
