package com.ironsoftware.ironpdf.signature;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;

/**
 * A class that represents a PDF signing certificate (.PFX or .p12) format which can be used to digitally sign a
 * PDF. This protecting it from alteration.
 */
public class Signature {

    int internalIndex = -1;

    private byte[] certificateRawData;

    /**
     * The date and time of the digital signature. If left null, the current time is captured when the
     * signature is applied (via {@code SignatureManager.SignPdfWithSignature}) and used as the signing
     * date; the same instant is written to both the signature dictionary and the CMS signing time.
     */
    private Instant signatureDate = null;

    /**
     * The hashing algorithm used to compute the PKCS#7/CMS signature digest. Defaults to
     * {@link SignatureHashAlgorithms#SHA256}.
     */
    private SignatureHashAlgorithms signatureHashAlgorithm = SignatureHashAlgorithms.SHA256;

    /**
     * The algorithm requested from the RFC 3161 time-stamping server for the message imprint.
     * Defaults to {@link TimestampHashAlgorithms#SHA256}.
     */
    private TimestampHashAlgorithms timestampHashAlgorithm = TimestampHashAlgorithms.SHA256;

    /**
     * A visual image for the sign, often a PNG of a human signature or company stamp (optional). <p>This
     * appends a visual signature in addition to  cryptographic signing.</p>
     */
    private byte[] signatureImage = null;

    private Rectangle signatureImageRectangle = null;

    /**
     * The contact person or email address for signing related inquiries (optional).
     */
    private String signingContact = null;

    /**
     * The physical location the PDF was signed (optional).
     */
    private String signingLocation = null;

    /**
     * The reason the PDF was signed (optional).
     */
    private String signingReason = null;

    private String password = null;

    /**
     * Url to be used when time-stamping the signature
     */
    private String timeStampUrl = null;

    /**
     * User name for a timestamp server that requires a login (HTTP Basic authentication).
     */
    private String timeStampUsername = null;

    /**
     * Password for {@link #timeStampUsername}.
     */
    private String timeStampPassword = null;

    /**
     * Name (/T) of an existing, unsigned signature field to sign into, instead of appending a new one.
     */
    private String signatureFieldName = null;

    /**
     * Initializes a new instance of the {@link Signature} class using a .pfx or .p12 digital signature
     * file.
     *
     * @param filePathToCertificate The file path to certificate.
     * @param password              The certificate's password.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public Signature(String filePathToCertificate, String password) throws IOException {
        this(Files.readAllBytes(Paths.get(filePathToCertificate)), password);
    }

    /**
     * Initializes a new instance of the {@link Signature} class using a .pfx or .p12 digital signature
     * file.
     *
     * @param filePathToCertificate The file path to certificate.
     * @param password              The certificate's password.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public Signature(Path filePathToCertificate, String password) throws IOException {
        this(Files.readAllBytes(filePathToCertificate), password);
    }

    /**
     * Initializes a new instance of the {@link Signature} class.
     *
     * @param certificateRawData The certificate as a binary data (byte array).
     * @param password           The certificate's password.
     */
    public Signature(byte[] certificateRawData, String password) {

        this.certificateRawData = certificateRawData;
        this.password = password;
    }

    /**
     * Initializes a new instance of the {@link Signature} class.
     *
     * @param certificateRawData the certificate as a binary data (byte array).
     * @param password           the certificate's password.
     * @param signatureDate      the date and time of the digital signature. If left null, the current time is captured
     *                           when the signature is applied and used as the signing date.
     * @param signatureImage     a visual image for the sign, often a PNG of a human signature or company stamp (optional). <p>This
     *                           appends a visual signature in addition to  cryptographic signing.</p>
     * @param signingContact     the contact person or email address for signing related inquiries (optional).
     * @param signingLocation    the physical location the PDF was signed (optional).
     * @param signingReason      the reason the PDF was signed (optional).
     */
    public Signature(byte[] certificateRawData, String password, Instant signatureDate, byte[] signatureImage,
                     String signingContact, String signingLocation, String signingReason, Rectangle signatureImageRectangle) {

        this.certificateRawData = certificateRawData;
        this.password = password;
        this.signatureDate = signatureDate;
        this.signatureImage = signatureImage;
        this.signingContact = signingContact;
        this.signingLocation = signingLocation;
        this.signingReason = signingReason;
        this.signatureImageRectangle = signatureImageRectangle;
    }

    /**
     * Get certificate raw data byte [ ].
     *
     * @return the byte [ ]
     */
    public byte[] getCertificateRawData() {
        return certificateRawData;
    }

    /**
     * Sets certificate raw data.
     *
     * @param certificateRawData the certificate raw data
     */
    public void setCertificateRawData(byte[] certificateRawData) {
        this.certificateRawData = certificateRawData;
    }

    /**
     * Gets signature date. The date and time of the digital signature. If left null, the current time is
     * captured when the signature is applied and used as the signing date.
     *
     * @return the signature date
     */
    public Instant getSignatureDate() {
        return signatureDate;
    }

    /**
     * Sets signature date. The date and time of the digital signature. If left null, the current time is
     * captured when the signature is applied and used as the signing date.
     *
     * @param signatureDate the signature date
     */
    public void setSignatureDate(Instant signatureDate) {
        this.signatureDate = signatureDate;
    }

    /**
     * Get signature image. A visual image for the sign, often a PNG of a human signature or company stamp (optional). <p>This
     * appends a visual signature in addition to  cryptographic signing.</p>
     *
     * @return the image byte[]
     */
    public byte[] getSignatureImage() {
        return signatureImage;
    }

    /**
     * Get signature image Rectangle. A position of visual image for the sign</p>
     *
     * @return Rectangle
     */
    public Rectangle getSignatureImageRectangle() {
        return signatureImageRectangle;
    }

    /**
     * Set signature image Rectangle. A position of visual image for the sign</p>
     *
     * @return Rectangle
     */
    public void setSignatureImageRectangle(Rectangle rectangle) {
        this.signatureImageRectangle = rectangle;
    }

    /**
     * Sets signature image. A visual image for the sign, often a PNG of a human signature or company stamp (optional). <p>This
     * appends a visual signature in addition to  cryptographic signing.</p>
     *
     * @param signatureImage the signature image
     * @param rectangle Rectangle to display image
     */
    public void setSignatureImage(byte[] signatureImage, Rectangle rectangle) {
        this.signatureImage = signatureImage;
        this.signatureImageRectangle = rectangle;
    }

    /**
     * Gets signing contact. The contact person or email address for signing related inquiries (optional).
     *
     * @return the signing contact
     */
    public String getSigningContact() {
        return signingContact;
    }

    /**
     * Sets signing contact. The contact person or email address for signing related inquiries (optional).
     *
     * @param signingContact the signing contact
     */
    public void setSigningContact(String signingContact) {
        this.signingContact = signingContact;
    }

    /**
     * Gets signing location. The physical location the PDF was signed (optional).
     *
     * @return the signing location
     */
    public String getSigningLocation() {
        return signingLocation;
    }

    /**
     * Sets signing location. The physical location the PDF was signed (optional).
     *
     * @param signingLocation the signing location
     */
    public void setSigningLocation(String signingLocation) {
        this.signingLocation = signingLocation;
    }

    /**
     * Gets signing reason. The reason the PDF was signed (optional).
     *
     * @return the signing reason
     */
    public String getSigningReason() {
        return signingReason;
    }

    /**
     * Sets signing reason. The reason the PDF was signed (optional).
     *
     * @param signingReason the signing reason
     */
    public void setSigningReason(String signingReason) {
        this.signingReason = signingReason;
    }

    /**
     * Gets password.
     *
     * @return the password
     */
    public String getPassword() {
        return password;
    }

    /**
     * Sets password.
     *
     * @param password the password
     */
    public void setPassword(String password) {
        this.password = password;
    }


    /**
     * Gets Url to be used when time-stamping the signature
     *
     * @return the timestamp url
     */
    public String getTimeStampUrl() {
        return timeStampUrl;
    }

    /**
     * Sets Url to be used when time-stamping the signature
     *
     * @param timeStampUrl the timestamp url
     */
    public void setTimeStampUrl(String timeStampUrl) {
        this.timeStampUrl = timeStampUrl;
    }

    /**
     * Gets the user name for a timestamp server that requires a login.
     *
     * @return the user name, or {@code null}
     */
    public String getTimeStampUsername() {
        return timeStampUsername;
    }

    /**
     * Sets the user name for a timestamp server that requires a login (HTTP Basic authentication).
     * {@code null}, empty or whitespace-only sends no credentials.
     *
     * <p>Use an {@code https://} {@link #setTimeStampUrl(String) timestamp URL}: over plain {@code http://}
     * the password travels in clear text, and IronPDF logs a warning. Needs IronPdfEngine 2026.12 or later;
     * an older engine requests the timestamp without the credentials.</p>
     *
     * @param timeStampUsername the user name
     */
    public void setTimeStampUsername(String timeStampUsername) {
        this.timeStampUsername = timeStampUsername;
    }

    /**
     * Gets the password for {@link #getTimeStampUsername()}.
     *
     * @return the password, or {@code null}
     */
    public String getTimeStampPassword() {
        return timeStampPassword;
    }

    /**
     * Sets the password for {@link #setTimeStampUsername(String)}. Sent only together with a user name; a user
     * name without a password sends an empty password.
     *
     * @param timeStampPassword the password
     */
    public void setTimeStampPassword(String timeStampPassword) {
        this.timeStampPassword = timeStampPassword;
    }

    /**
     * Gets the name (/T) of the existing signature field this signature is applied into.
     *
     * @return the field name, or {@code null} (default) to append a new signature field
     */
    public String getSignatureFieldName() {
        return signatureFieldName;
    }

    /**
     * Sets the name (/T) of an existing, unsigned signature field to sign into, instead of appending
     * a new signature field. Useful for forms with pre-placed signature blocks. Signing throws if no
     * unsigned field with that name exists (or every field with that name is already signed).
     * {@code null}, empty or whitespace-only means the default behavior of appending a new field.
     * <p>Cannot be combined with a signature image: applying an image rewrites the field's rectangle
     * and page, which would move the pre-placed signature block.</p>
     *
     * @param signatureFieldName the field name, or {@code null}
     */
    public void setSignatureFieldName(String signatureFieldName) {
        this.signatureFieldName = signatureFieldName;
    }

    /**
     * Gets the hashing algorithm used to compute the PKCS#7/CMS signature digest.
     *
     * @return the signature hash algorithm
     */
    public SignatureHashAlgorithms getSignatureHashAlgorithm() {
        return signatureHashAlgorithm;
    }

    /**
     * Sets the hashing algorithm used to compute the PKCS#7/CMS signature digest. Defaults to
     * {@link SignatureHashAlgorithms#SHA256}. Must not be null: the sign and save paths dereference it
     * unconditionally, and a null would otherwise surface as a delayed NullPointerException.
     *
     * @param signatureHashAlgorithm the signature hash algorithm (non-null)
     * @throws IllegalArgumentException if {@code signatureHashAlgorithm} is null
     */
    public void setSignatureHashAlgorithm(SignatureHashAlgorithms signatureHashAlgorithm) {
        if (signatureHashAlgorithm == null) {
            throw new IllegalArgumentException("signatureHashAlgorithm must not be null.");
        }
        this.signatureHashAlgorithm = signatureHashAlgorithm;
    }

    /**
     * Gets the algorithm requested from the RFC 3161 time-stamping server for the message imprint.
     *
     * @return the timestamp hash algorithm
     */
    public TimestampHashAlgorithms getTimestampHashAlgorithm() {
        return timestampHashAlgorithm;
    }

    /**
     * Sets the algorithm requested from the RFC 3161 time-stamping server for the message imprint.
     * Defaults to {@link TimestampHashAlgorithms#SHA256}. Must not be null: the sign and save paths
     * dereference it unconditionally, and a null would otherwise surface as a delayed NullPointerException.
     *
     * @param timestampHashAlgorithm the timestamp hash algorithm (non-null)
     * @throws IllegalArgumentException if {@code timestampHashAlgorithm} is null
     */
    public void setTimestampHashAlgorithm(TimestampHashAlgorithms timestampHashAlgorithm) {
        if (timestampHashAlgorithm == null) {
            throw new IllegalArgumentException("timestampHashAlgorithm must not be null.");
        }
        this.timestampHashAlgorithm = timestampHashAlgorithm;
    }

    /**
     * Internal using only
     */
    public int getInternalIndex() {
        return internalIndex;
    }

}
