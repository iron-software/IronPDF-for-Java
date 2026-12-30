package com.ironsoftware.ironpdf;

import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import com.ironsoftware.ironpdf.standard.PdfAVersions;
import com.ironsoftware.ironpdf.standard.PdfUAVersions;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.ironsoftware.ironpdf.annotation.AnnotationManager;
import com.ironsoftware.ironpdf.attachment.AttachmentManager;
import com.ironsoftware.ironpdf.bookmark.BookmarkManager;
import com.ironsoftware.ironpdf.edit.ChangeTrackingModes;
import com.ironsoftware.ironpdf.edit.PageSelection;
import com.ironsoftware.ironpdf.font.FontTypes;
import com.ironsoftware.ironpdf.form.FormManager;
import com.ironsoftware.ironpdf.headerfooter.ContentOverlapBehavior;
import com.ironsoftware.ironpdf.headerfooter.HeaderFooterOptions;
import com.ironsoftware.ironpdf.headerfooter.HtmlHeaderFooter;
import com.ironsoftware.ironpdf.headerfooter.TextHeaderFooter;
import com.ironsoftware.ironpdf.image.DrawImageOptions;
import com.ironsoftware.ironpdf.image.ImageBehavior;
import com.ironsoftware.ironpdf.image.ToImageOptions;
import com.ironsoftware.ironpdf.internal.staticapi.Annotation_Api;
import com.ironsoftware.ironpdf.internal.staticapi.BackgroundForeground_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Compress_Api;
import com.ironsoftware.ironpdf.internal.staticapi.HeaderFooter_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Linearize_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Image_Api;
import com.ironsoftware.ironpdf.internal.staticapi.InternalPdfDocument;
import com.ironsoftware.ironpdf.internal.staticapi.LanguageTagValidator;
import com.ironsoftware.ironpdf.internal.staticapi.Page_Api;
import com.ironsoftware.ironpdf.internal.staticapi.PdfDocument_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Print_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Render_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Stamp_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Text_Api;
import com.ironsoftware.ironpdf.metadata.MetadataManager;
import java.util.Collections;
import java.awt.geom.Rectangle2D;
import com.ironsoftware.ironpdf.font.PdfFontInfo;
import com.ironsoftware.ironpdf.font.StandardFont;
import com.ironsoftware.ironpdf.internal.staticapi.Cleaner_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Font_Api;
import com.ironsoftware.ironpdf.internal.staticapi.PdfAEmbed_Api;
import com.ironsoftware.ironpdf.internal.staticapi.Redaction_Api;
import com.ironsoftware.ironpdf.redaction.RedactRegionsResult;
import com.ironsoftware.ironpdf.redaction.RedactTextOptions;
import com.ironsoftware.ironpdf.security.PdfScanResult;
import com.ironsoftware.ironpdf.standard.EmbedFile;
import com.ironsoftware.ironpdf.text.PdfTextBlock;
import com.ironsoftware.ironpdf.text.PdfTextObject;
import com.ironsoftware.ironpdf.text.TextStructureBuilder;
import com.ironsoftware.ironpdf.page.PageInfo;
import com.ironsoftware.ironpdf.page.PageRotation;
import com.ironsoftware.ironpdf.render.ChromeHttpLoginCredentials;
import com.ironsoftware.ironpdf.render.ChromePdfRenderOptions;
import com.ironsoftware.ironpdf.render.LinearizationMode;
import com.ironsoftware.ironpdf.render.PaperSize;
import com.ironsoftware.ironpdf.render.RenderedElementLocation;
import com.ironsoftware.ironpdf.security.SecurityManager;
import com.ironsoftware.ironpdf.signature.SignatureManager;
import com.ironsoftware.ironpdf.stamp.HorizontalAlignment;
import com.ironsoftware.ironpdf.stamp.HtmlStamper;
import com.ironsoftware.ironpdf.stamp.Stamper;
import com.ironsoftware.ironpdf.stamp.VerticalAlignment;

/**
 * Represents a PDF document. Allows: loading, editing, manipulating, merging, signing printing and saving PDFs.
 */
public class PdfDocument implements Printable, AutoCloseable {
    /**
     * The Logger.
     */
    static final Logger logger = LoggerFactory.getLogger(PdfDocument.class);
    private InternalPdfDocument internalPdfDocument;

    private List<RenderedElementLocation> cachedElementLocations;

    //region Constructor
    private final BookmarkManager bookmarkManager;
    private final MetadataManager metadataManager;
    private final AnnotationManager annotationManager;
    private final FormManager formManager;
    private final AttachmentManager attachmentManager;
    private final SecurityManager securityManager;
    private final SignatureManager signatureManager;

    private PdfDocument(InternalPdfDocument static_pdfDocument) {
        internalPdfDocument = static_pdfDocument;
        bookmarkManager = new BookmarkManager(this.internalPdfDocument);
        metadataManager = new MetadataManager(this.internalPdfDocument);
        annotationManager = new AnnotationManager(this.internalPdfDocument);
        formManager = new FormManager(this.internalPdfDocument);
        attachmentManager = new AttachmentManager(this.internalPdfDocument);
        securityManager = new SecurityManager(this.internalPdfDocument);
        signatureManager = new SignatureManager(this.internalPdfDocument);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath The PDF file path.
     * @param password    Optional user password if the PDF document is encrypted.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public PdfDocument(Path pdfFilePath, String password) throws IOException {
        this(pdfFilePath, password, "", ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath  The PDF file path.
     * @param password     Optional user password if the PDF document is encrypted.
     * @param trackChanges Optionally track changes to the document (for use with incremental saves)
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public PdfDocument(Path pdfFilePath, String password, ChangeTrackingModes trackChanges) throws IOException {
        this(pdfFilePath, password, "", trackChanges);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath   The PDF file path.
     * @param password      Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing,                      modifying restrictions etc..)
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public PdfDocument(Path pdfFilePath, String password, String ownerPassword) throws IOException {
        this(Files.readAllBytes(pdfFilePath), password, ownerPassword, ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath   The PDF file path.
     * @param password      Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing, modifying restrictions etc..)
     * @param trackChanges  Optionally track changes to the document (for use with incremental saves)
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public PdfDocument(Path pdfFilePath, String password, String ownerPassword, ChangeTrackingModes trackChanges) throws IOException {
        this(Files.readAllBytes(pdfFilePath), password, ownerPassword, trackChanges);
    }


    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfData       The PDF file data as byte array.
     * @param password      Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing,                      modifying restrictions etc..)
     */
    public PdfDocument(byte[] pdfData, String password, String ownerPassword) {
        this(PdfDocument_Api.fromBytes(pdfData,
                password, ownerPassword, ChangeTrackingModes.AUTO_CHANGE_TRACKING));
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfData       The PDF file data as byte array.
     * @param password      Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing, modifying restrictions etc..)
     * @param trackChanges  Optionally track changes to the document (for use with incremental saves)
     */
    public PdfDocument(byte[] pdfData, String password, String ownerPassword, ChangeTrackingModes trackChanges) {
        this(PdfDocument_Api.fromBytes(pdfData,
                password, ownerPassword, trackChanges));
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath The PDF file path.
     * @throws IOException the io exception
     */
    public PdfDocument(Path pdfFilePath) throws IOException {
        this(pdfFilePath, "", "", ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath  The PDF file path.
     * @param trackChanges Optionally track changes to the document (for use with incremental saves)
     * @throws IOException the io exception
     */
    public PdfDocument(Path pdfFilePath, ChangeTrackingModes trackChanges) throws IOException {
        this(pdfFilePath, "", "", trackChanges);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfData  The PDF file data as byte array.
     * @param password Optional user password if the PDF document is encrypted.
     */
    public PdfDocument(byte[] pdfData, String password) {
        this(pdfData, password, "", ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfData      The PDF file data as byte array.
     * @param password     Optional user password if the PDF document is encrypted.
     * @param trackChanges Optionally track changes to the document (for use with incremental saves)
     */
    public PdfDocument(byte[] pdfData, String password, ChangeTrackingModes trackChanges) {
        this(pdfData, password, "", trackChanges);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfData The PDF file data as byte array.
     */
    public PdfDocument(byte[] pdfData) {
        this(pdfData, "", "", ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfData      The PDF file data as byte array.
     * @param trackChanges Optionally track changes to the document (for use with incremental saves)
     */
    public PdfDocument(byte[] pdfData, ChangeTrackingModes trackChanges) {
        this(pdfData, "", "", trackChanges);
    }


    //endregion

    // region StaticFactory

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath The PDF file path.
     * @param password    Optional user password if the PDF document is encrypted.
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public static PdfDocument fromFile(Path pdfFilePath, String password) throws IOException {
        return fromFile(pdfFilePath, password, "", ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath  The PDF file path.
     * @param password     Optional user password if the PDF document is encrypted.
     * @param trackChanges Optionally track changes to the document (for use with incremental saves)
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public static PdfDocument fromFile(Path pdfFilePath, String password, ChangeTrackingModes trackChanges) throws IOException {
        return fromFile(pdfFilePath, password, "", trackChanges);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath   The PDF file path.
     * @param password      Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing,                      modifying restrictions etc..)
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public static PdfDocument fromFile(Path pdfFilePath, String password, String ownerPassword)
            throws IOException {
        return new PdfDocument(pdfFilePath, password, ownerPassword, ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath   The PDF file path.
     * @param password      Optional user password if the PDF document is encrypted.
     * @param ownerPassword Optional password if the PDF document is protected by owner (printing, modifying restrictions etc..)
     * @param trackChanges  Optionally track changes to the document (for use with incremental saves)
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public static PdfDocument fromFile(Path pdfFilePath, String password, String ownerPassword, ChangeTrackingModes trackChanges)
            throws IOException {
        return new PdfDocument(pdfFilePath, password, ownerPassword, trackChanges);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath The PDF file path.
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public static PdfDocument fromFile(Path pdfFilePath) throws IOException {
        return fromFile(pdfFilePath, "", "", ChangeTrackingModes.AUTO_CHANGE_TRACKING);
    }

    /**
     * Opens an existing PDF document for editing.
     *
     * @param pdfFilePath  The PDF file path.
     * @param trackChanges Optionally track changes to the document (for use with incremental saves)
     * @return An IronPdf.PdfDocument object as loaded from the file path.
     * @throws IOException if an I/O error occurs reading from the stream
     */
    public static PdfDocument fromFile(Path pdfFilePath, ChangeTrackingModes trackChanges) throws IOException {
        return fromFile(pdfFilePath, "", "", trackChanges);
    }


    /**
     * Converts a single image file to an identical PDF document of matching dimensions.
     * <p>The default PaperSize is A4.</p>
     * <p>Note:  Imaging.ImageBehavior.CropPage will set PaperSize equal to ImageSize.</p>
     *
     * @param imagesPath A list of file path of the image file.
     * @return Returns a {@link PdfDocument} document which can then be edited, saved or served over the web.
     */
    public static PdfDocument fromImage(List<Path> imagesPath) {

        return fromImage(imagesPath, ImageBehavior.CENTERED_ON_PAGE);
    }

    /**
     * Converts a single image file to an identical PDF document of matching dimensions.
     * <p>The default PaperSize is A4. You can set it via ImageToPdfConverter.PaperSize.</p>
     * <p>Note:  Imaging.ImageBehavior.CropPage will set PaperSize equal to ImageSize.</p>
     *
     * @param imagesPath A list of file path of the image file.
     * @param paperSize  A target paper size. Default is A4.
     * @return Returns a {@link PdfDocument} document which can then be edited, saved or served over the web.
     */
    public static PdfDocument fromImage(List<Path> imagesPath, PaperSize paperSize) {

        return fromImage(imagesPath, ImageBehavior.CENTERED_ON_PAGE, paperSize);
    }

    /**
     * Converts a single image file to an identical PDF document of matching dimensions.
     * <p>The default PaperSize is A4.</p>
     * <p>Note:  Imaging.ImageBehavior.CropPage will set PaperSize equal to ImageSize.</p>
     *
     * @param imagesPath    A list of file path of the image file.
     * @param imageBehavior Describes how image should be placed on the PDF page
     * @return Returns a {@link PdfDocument} document which can then be edited, saved or served over the web.
     */
    public static PdfDocument fromImage(List<Path> imagesPath, ImageBehavior imageBehavior) {
        return fromImage(imagesPath, imageBehavior, (ChromePdfRenderOptions) null);
    }

    /**
     * Converts a single image file to an identical PDF document of matching dimensions.
     * <p>Note:  Imaging.ImageBehavior.CropPage will set PaperSize equal to ImageSize.</p>
     *
     * @param imagesPath    A list of file path of the image file.
     * @param imageBehavior Describes how image should be placed on the PDF page.
     * @param paperSize     A target paper size. Default is A4.
     * @return Returns a {@link PdfDocument} document which can then be edited, saved or served over the web.
     */
    public static PdfDocument fromImage(List<Path> imagesPath, ImageBehavior imageBehavior, PaperSize paperSize) {
        ChromePdfRenderOptions renderOption = new ChromePdfRenderOptions();
        renderOption.setPaperSize(paperSize);
        return fromImage(imagesPath, imageBehavior, renderOption);
    }


    /**
     * Converts a single image file to an identical PDF document of matching dimensions.
     * <p>The default PaperSize is A4. You can set it via {@link ChromePdfRenderOptions#setPaperSize(PaperSize)}.</p>
     * <p>Note:  Imaging.ImageBehavior.CropPage will set PaperSize equal to ImageSize.</p>
     *
     * @param imagesPath    A list of file path of the image file.
     * @param imageBehavior Describes how image should be placed on the PDF page.
     * @param renderOptions Rendering options.
     * @return Returns a {@link PdfDocument} document which can then be edited, saved or served over the web.
     */
    public static PdfDocument fromImage(List<Path> imagesPath, ImageBehavior imageBehavior,
                                        ChromePdfRenderOptions renderOptions) {

        List<Image_Api.ImageData> imageDataList = imagesPath.stream().map(x -> {
            try {
                return new Image_Api.ImageData(Files.readAllBytes(x), FilenameUtils.getExtension(x.toAbsolutePath().toString()));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }).collect(Collectors.toList());

        return new PdfDocument(Image_Api.imageToPdf(imageDataList, imageBehavior, renderOptions));
    }


    //endregion

    //region Managers

    /**
     * Gets the BookmarkManager for this PDF document. BookmarkManager allows reading, removing and editing of bookmarks from the PDF outline.
     * * <p>See: {@link BookmarkManager}.</p>
     *
     * @return the BookmarkManager
     */
    public BookmarkManager getBookmark() {
        return bookmarkManager;
    }

    /**
     * Gets the metadata manager for this PDF document. MetadataManager allows metadata such as Author etc. to be read and set.
     *
     * <p>See: {@link MetadataManager}.
     *
     * @return the MetadataManager
     */
    public MetadataManager getMetadata() {
        return metadataManager;
    }

    /**
     * Gets the annotation manager for this PDF document.  AnnotationManager allows annotation objects to be edited.
     * <p>See: {@link AnnotationManager}.
     *
     * @return the AnnotationManager
     */
    public AnnotationManager getAnnotation() {
        return annotationManager;
    }

    /**
     * Gets the form manager for this PDF document. FormManager allows AcroForm fields to be read and set.
     * <p>See: {@link FormManager}.
     *
     * @return the FormManager
     */
    public FormManager getForm() {
        return formManager;
    }

    /**
     * Gets the attachment manager for this PDF document. AttachmentManager allows attachment objects to be edited.
     * <p>See: {@link AttachmentManager}.
     *
     * @return the AttachmentManager
     */
    public AttachmentManager getAttachment() {
        return attachmentManager;
    }

    /**
     * Gets security.
     *
     * @return the SecurityManager
     */
    public SecurityManager getSecurity() {
        return securityManager;
    }

    /**
     * Gets signature.
     *
     * @return the SignatureManager
     */
    public SignatureManager getSignature() {
        return signatureManager;
    }

    //endregion

    //region PageOperations

    /**
     * Static method that joins (concatenates) 2 PDF documents together into one PDF document.
     * <p>If the second PDF contains form fields, the resulting PDF's form fields  will be appended with an origin index number.  e.g. 'Name' from the first PDF will become 'Name_0' </p>
     *
     * @param A A PDF
     * @param B A Seconds PDF
     * @return A new, merged {@link PdfDocument}
     */
    public static PdfDocument merge(PdfDocument A, PdfDocument B) {
        return merge(Arrays.asList(A, B));
    }

    /**
     * Static method that joins (concatenates) 2 PDF documents together into one PDF document.
     * <p>If the second PDF contains form fields, the resulting PDF's form fields  will be appended with an origin index number.  e.g. 'Name' from the first PDF will become 'Name_0' </p>
     *
     * <p>The result has the highest PDF version of the source documents.</p>
     *
     * @param Documents A List of PdfDocument.  To merge existing PDF files you may use the                  PdfDocument.FromFile static method in conjunction with Merge.
     * @return A new, merged {@link PdfDocument}
     */
    public static PdfDocument merge(List<PdfDocument> Documents) {
        return new PdfDocument(Page_Api.mergePage(
                Documents.stream().map(x -> x.internalPdfDocument).collect(Collectors.toList())));
    }

    /**
     * Creates a new PDF by copying a page from this PdfDocument into a new blank document.
     *
     * @param PageIndex Index of the page.  Note: Page 1 has index 0...
     * @return A new {@link PdfDocument}
     */
    public final PdfDocument copyPage(int PageIndex) {
        return copyPages(PageSelection.singlePage(PageIndex));
    }

    /**
     * Creates a new PDF by copying a page from this PdfDocument into a new blank document.
     *
     * @param pageSelection The selected page index(es). Default is all pages.
     * @return A new {@link PdfDocument}
     */
    public final PdfDocument copyPages(PageSelection pageSelection) {
        return new PdfDocument(
                Page_Api.copyPage(internalPdfDocument, internalPdfDocument.getPageList(pageSelection)));
    }

    /**
     * Creates a new PDF by copying a range of pages from this {@link PdfDocument} into a new blank document.
     *
     * @param StartIndex The index of the first PDF page to copy. Note: Page 1 has index 0
     * @param EndIndex   The index of the last PDF page to copy.
     * @return A new {@link PdfDocument}
     */
    public final PdfDocument copyPages(int StartIndex, int EndIndex) {
        return copyPages(PageSelection.pageRange(StartIndex, EndIndex));
    }

    /**
     * Appends another PDF to the end of the current {@link PdfDocument}. <p>If AnotherPdfFile contains
     * form fields, those fields will be appended with '_' in the resulting PDF. e.g. 'Name' will become  'Name_'</p>
     *
     * <p>The result keeps the PDF version of this document. To keep the highest PDF version of the source
     * documents, use {@link #merge(List)}.</p>
     *
     * @param AnotherPdfFile PdfDocument to append.
     * @return A new {@link PdfDocument}
     */
    public final PdfDocument appendPdf(PdfDocument AnotherPdfFile) {
        Page_Api.appendPdf(this.internalPdfDocument, AnotherPdfFile.internalPdfDocument);
        return this;
    }

    /**
     * Inserts another PDF into the current PdfDocument, starting at a given Page Index.
     * <p> If AnotherPdfFile contains form fields, those fields will be appended with '_' in the resulting PDF. e.g. 'Name' will be 'Name_' </p>
     *
     * @param AnotherPdfFile Another PdfDocument...
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument insertPdf(PdfDocument AnotherPdfFile) {
        return insertPdf(AnotherPdfFile, 0);
    }

    /**
     * Inserts another PDF into the current PdfDocument, starting at a given Page Index.
     * <p> If AnotherPdfFile contains form fields, those fields will be appended with '_' in the resulting PDF. e.g. 'Name' will be 'Name_' </p>
     *
     * <p>The result keeps the PDF version of this document. To keep the highest PDF version of the source
     * documents, use {@link #merge(List)}.</p>
     *
     * @param AnotherPdfFile Another PdfDocument.
     * @param AtIndex        Index at which to insert the new content.  Note: Page 1 has index 0...
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument insertPdf(PdfDocument AnotherPdfFile, int AtIndex) {
        Page_Api.insertPage(internalPdfDocument, AnotherPdfFile.internalPdfDocument, AtIndex);
        return this;
    }

    /**
     * Adds another PDF to the beginning of the current PdfDocument.
     * <p> If AnotherPdfFile contains form fields, those fields will be appended with '_' in the resulting PDF. e.g. 'Name' will be 'Name_' </p>
     *
     * <p>The result keeps the PDF version of this document. To keep the highest PDF version of the source
     * documents, use {@link #merge(List)}.</p>
     *
     * @param AnotherPdfFile PdfDocument to prepend.
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument prependPdf(PdfDocument AnotherPdfFile) {
        Page_Api.insertPage(internalPdfDocument, AnotherPdfFile.internalPdfDocument, 0);
        return this;
    }

    /**
     * Removes a range of pages from the PDF
     *
     * @param pageSelection The selected page index(es). Default is all pages.
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument removePages(PageSelection pageSelection) {
        Page_Api.removePage(internalPdfDocument, internalPdfDocument.getPageList(pageSelection));
        return this;
    }

    /**
     * Gets a list of information about pages in this PDF as a List of {@link PageInfo}.
     *
     * @return A list of information about the PDF’s pages.
     */
    public final List<PageInfo> getPagesInfo() {
        return Page_Api.getPagesInfo(internalPdfDocument);
    }

    /**
     * Gets a Map of information a selection of  pages in this PDF as a List of {@link PageInfo}.
     *
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return a map of page index and page information.
     */
    public final Map<Integer, PageInfo> getPagesInfo(PageSelection pageSelection) {
        List<PageInfo> pagesInfo = Page_Api.getPagesInfo(
                internalPdfDocument);
        return internalPdfDocument.getPageList(pageSelection).stream().collect(Collectors.toMap(x -> x, pagesInfo::get));
    }

    /**
     * Rotates all pages of the PdfDocument by a specified number of degrees.
     *
     * @param rotation Degrees of rotation. May be 0,90,180 or 270
     */
    public final void rotateAllPages(PageRotation rotation) {
        Page_Api.setPageRotation(internalPdfDocument, rotation);
    }

    /**
     * Rotates a selection page of the PdfDocument by a specified number of degrees.
     *
     * @param pageRotation  Degrees of rotation. May be 0,90,180 or 270
     * @param pageSelection Selected page indexes. Default is all pages.
     */
    public final void rotatePage(PageRotation pageRotation, PageSelection pageSelection) {
        Page_Api.setPageRotation(internalPdfDocument, pageRotation,
                internalPdfDocument.getPageList(pageSelection));
    }

    /**
     * Resize a page to the specified dimensions (in millimeters)
     *
     * @param pageWidth     Desired page width, in millimeters
     * @param pageHeight    Desired page height, in millimeters
     * @param pageSelection Selected page indexes.
     */
    public final void resizePage(double pageWidth, double pageHeight, PageSelection pageSelection) {
        internalPdfDocument.getPageList(pageSelection).forEach(x -> {
            Page_Api.resizePage(internalPdfDocument, pageWidth, pageHeight, x);
        });
    }

    //endregion

    // region BackgroundForeground

    /**
     * Adds a background to each page of this PDF. The background is copied from a first page in the
     * backgroundPdf document.
     *
     * @param backgroundPdf The background PDF document.
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addBackgroundPdf(PdfDocument backgroundPdf) {
        return this.addBackgroundPdf(backgroundPdf, 0, PageSelection.allPages());
    }

    /**
     * Adds a background to each page of this PDF. The background is copied from a selected
     * page in the backgroundPdf document.
     *
     * @param backgroundPdf          The background PDF document.
     * @param backgroundPdfPageIndex Index (zero-based page number) of the page to copy from the Background/Foreground PDF. Default is 0.
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addBackgroundPdf(PdfDocument backgroundPdf, int backgroundPdfPageIndex) {
        return this.addBackgroundPdf(backgroundPdf, backgroundPdfPageIndex, PageSelection.allPages());
    }

    /**
     * Adds a background to selected page(s) of this PDF. The background is copied from a selected
     * page in the backgroundPdf document.
     *
     * @param backgroundPdf The background PDF document.
     * @param pageSelection PageSelection to which the background/foreground will be added. Default is                      PageSelection.AllPages().
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addBackgroundPdf(PdfDocument backgroundPdf, PageSelection pageSelection) {
        BackgroundForeground_Api.addBackground(
                this.internalPdfDocument,
                backgroundPdf.internalPdfDocument,
                internalPdfDocument.getPageList(pageSelection));
        return this;
    }


    /**
     * Adds a background to selected page(s) of this PDF. The background is copied from a selected
     * page in the backgroundPdf document.
     *
     * @param backgroundPdf          The background PDF document.
     * @param backgroundPdfPageIndex Index (zero-based page number) of the page to copy from the Background/Foreground PDF. Default is 0.
     * @param pageSelection          PageSelection to which the background/foreground will be added. Default is                               PageSelection.AllPages().
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addBackgroundPdf(PdfDocument backgroundPdf, int backgroundPdfPageIndex,
                                              PageSelection pageSelection) {
        BackgroundForeground_Api.addBackground(
                this.internalPdfDocument,
                backgroundPdf.internalPdfDocument,
                internalPdfDocument.getPageList(pageSelection),
                backgroundPdfPageIndex);
        return this;
    }

    /**
     * Adds a foreground to each page of this PDF. The foreground is copied from a first page of
     * the foregroundPdf document.
     *
     * @param foregroundPdf The foreground PDF document.
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addForegroundPdf(PdfDocument foregroundPdf) {
        return addForegroundPdf(foregroundPdf, 0, PageSelection.allPages());
    }

    /**
     * Adds a foreground to each page of this PDF. The foreground is copied from a selected
     * page in the foregroundPdf document.
     *
     * @param foregroundPdf          The foreground PDF document.
     * @param foregroundPdfPageIndex Index (zero-based page number) of the page to copy from the Background/Foreground PDF. Default is 0.
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addForegroundPdf(PdfDocument foregroundPdf, int foregroundPdfPageIndex) {
        return this.addForegroundPdf(foregroundPdf, foregroundPdfPageIndex, PageSelection.allPages());
    }

    /**
     * Adds a foreground to selected page(s) of this PDF. The foreground is copied from a selected
     * page in the foregroundPdf document.
     *
     * @param foregroundPdf The foreground PDF document.
     * @param pageSelection PageSelection to which the background/foreground will be added. Default is                      PageSelection.AllPages().
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addForegroundPdf(PdfDocument foregroundPdf,
                                              PageSelection pageSelection) {
        return this.addForegroundPdf(foregroundPdf, 0, pageSelection);
    }

    /**
     * Adds a foreground to selected page(s) of this PDF. The foreground is copied from a selected
     * page in the foregroundPdf document.
     *
     * @param foregroundPdf          The foreground PDF document.
     * @param foregroundPdfPageIndex Index (zero-based page number) of the page to copy from the Background/Foreground PDF. Default is 0.
     * @param pageSelection          PageSelection to which the background/foreground will be added. Default is                               PageSelection.AllPages().
     * @return Returns this PdfDocument object, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument addForegroundPdf(PdfDocument foregroundPdf, int foregroundPdfPageIndex,
                                              PageSelection pageSelection) {
        BackgroundForeground_Api.addForeground(
                this.internalPdfDocument,
                foregroundPdf.internalPdfDocument,
                internalPdfDocument.getPageList(pageSelection),
                foregroundPdfPageIndex);
        return this;
    }

    //endregion

    //region HeadersAndFooters

    /**
     * Renders TEXT page headers onto an existing PDF File
     *
     * @param header A new instance of IronPdf.TextHeaderFooter that defines the header content and               layout.
     * @return the pdf document
     */
    public PdfDocument addTextHeader(TextHeaderFooter header) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addTextHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders TEXT page headers onto an existing PDF File
     *
     * @param header        A new instance of IronPdf.TextHeaderFooter that defines the header content and                      layout.
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addTextHeader(TextHeaderFooter header, PageSelection pageSelection) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addTextHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders TEXT page headers onto an existing PDF File
     *
     * @param header              A new instance of IronPdf.TextHeaderFooter that defines the header                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @return the pdf document
     */
    public PdfDocument addTextHeader(TextHeaderFooter header, HeaderFooterOptions headerFooterOptions) {
        HeaderFooter_Api.addTextHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders TEXT page headers onto an existing PDF File
     *
     * @param header              A new instance of IronPdf.TextHeaderFooter that defines the header                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @param pageSelection       Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addTextHeader(TextHeaderFooter header, HeaderFooterOptions headerFooterOptions, PageSelection pageSelection) {
        HeaderFooter_Api.addTextHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders TEXT page footers onto an existing PDF File
     *
     * @param footer A new instance of IronPdf.TextHeaderFooter that defines the footer content and               layout.
     * @return the pdf document
     */
    public PdfDocument addTextFooter(TextHeaderFooter footer) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addTextFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders TEXT page footers onto an existing PDF File
     *
     * @param footer        A new instance of IronPdf.TextHeaderFooter that defines the footer content and                      layout.
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addTextFooter(TextHeaderFooter footer, PageSelection pageSelection) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addTextFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders TEXT page footer onto an existing PDF File
     *
     * @param footer              A new instance of IronPdf.TextHeaderFooter that defines the footer                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @return the pdf document
     */
    public PdfDocument addTextFooter(TextHeaderFooter footer, HeaderFooterOptions headerFooterOptions) {
        HeaderFooter_Api.addTextFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders TEXT page footer onto an existing PDF File
     *
     * @param footer              A new instance of IronPdf.TextHeaderFooter that defines the footer                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @param pageSelection       Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addTextFooter(TextHeaderFooter footer, HeaderFooterOptions headerFooterOptions, PageSelection pageSelection) {
        HeaderFooter_Api.addTextFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getPdfTitle());
        return this;
    }

    /**
     * Renders HTML page headers onto an existing PDF File
     *
     * @param header A new instance of IronPdf.HtmlHeaderFooter that defines the header content and               layout.
     * @return the pdf document
     */
    public PdfDocument addHtmlHeader(HtmlHeaderFooter header) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addHtmlHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle());
        return this;
    }

    /**
     * Renders HTML page headers onto an existing PDF File
     *
     * @param header        A new instance of IronPdf.HtmlHeaderFooter that defines the header content and                      layout.
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addHtmlHeader(HtmlHeaderFooter header, PageSelection pageSelection) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addHtmlHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle());
        return this;
    }

    /**
     * Renders HTML page headers onto an existing PDF File
     *
     * @param header              A new instance of IronPdf.HtmlHeaderFooter that defines the header                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @return the pdf document
     */
    public PdfDocument addHtmlHeader(HtmlHeaderFooter header, HeaderFooterOptions headerFooterOptions) {
        HeaderFooter_Api.addHtmlHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle());
        return this;
    }

    /**
     * Renders HTML page headers onto an existing PDF File
     *
     * @param header              A new instance of IronPdf.HtmlHeaderFooter that defines the header                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @param pageSelection       Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addHtmlHeader(HtmlHeaderFooter header, HeaderFooterOptions headerFooterOptions, PageSelection pageSelection) {
        return addHtmlHeader(header, headerFooterOptions, pageSelection, ContentOverlapBehavior.IGNORE);
    }

    /**
     * Renders an HTML page header onto an existing PDF File, and checks if it covers text or images of the page.
     *
     * @param header              the header. The check uses {@link HtmlHeaderFooter#setMaxHeight}, so set it to the
     *                            height of the header. The default of 300 mm covers the whole page.
     * @param headerFooterOptions the options
     * @param pageSelection       Selected page indexes. Default is all pages.
     * @param overlapBehavior     what to do when the header covers text or images. Needs IronPdfEngine 2027.1 or later.
     * @return the pdf document
     */
    public PdfDocument addHtmlHeader(HtmlHeaderFooter header, HeaderFooterOptions headerFooterOptions, PageSelection pageSelection,
                                     ContentOverlapBehavior overlapBehavior) {
        HeaderFooter_Api.addHtmlHeader(internalPdfDocument, header,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle(), overlapBehavior);
        return this;
    }


    /**
     * Renders HTML page footers onto an existing PDF File
     *
     * @param footer A new instance of IronPdf.HtmlHeaderFooter that defines the footer content and               layout.
     * @return the pdf document
     */
    public PdfDocument addHtmlFooter(HtmlHeaderFooter footer) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addHtmlFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle());
        return this;
    }

    /**
     * Renders HTML page footers onto an existing PDF File
     *
     * @param footer        A new instance of IronPdf.HtmlHeaderFooter that defines the footer content and                      layout.
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addHtmlFooter(HtmlHeaderFooter footer, PageSelection pageSelection) {
        HeaderFooterOptions headerFooterOptions = new HeaderFooterOptions();
        HeaderFooter_Api.addHtmlFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle());
        return this;
    }

    /**
     * Renders HTML page footer onto an existing PDF File
     *
     * @param footer              A new instance of IronPdf.HtmlHeaderFooter that defines the footer                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @return the pdf document
     */
    public PdfDocument addHtmlFooter(HtmlHeaderFooter footer, HeaderFooterOptions headerFooterOptions) {
        HeaderFooter_Api.addHtmlFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(PageSelection.allPages()),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle());
        return this;
    }

    /**
     * Renders HTML page footer onto an existing PDF File
     *
     * @param footer              A new instance of IronPdf.HtmlHeaderFooter that defines the footer                            content and layout.
     * @param headerFooterOptions HeaderFooterOption.
     * @param pageSelection       Selected page indexes. Default is all pages.
     * @return the pdf document
     */
    public PdfDocument addHtmlFooter(HtmlHeaderFooter footer, HeaderFooterOptions headerFooterOptions, PageSelection pageSelection) {
        return addHtmlFooter(footer, headerFooterOptions, pageSelection, ContentOverlapBehavior.IGNORE);
    }

    /**
     * Renders an HTML page footer onto an existing PDF File, and checks if it covers text or images of the page.
     *
     * @param footer              the footer. The check uses {@link HtmlHeaderFooter#setMaxHeight}, so set it to the
     *                            height of the footer. The default of 300 mm covers the whole page.
     * @param headerFooterOptions the options
     * @param pageSelection       Selected page indexes. Default is all pages.
     * @param overlapBehavior     what to do when the footer covers text or images. Needs IronPdfEngine 2027.1 or later.
     * @return the pdf document
     */
    public PdfDocument addHtmlFooter(HtmlHeaderFooter footer, HeaderFooterOptions headerFooterOptions, PageSelection pageSelection,
                                     ContentOverlapBehavior overlapBehavior) {
        HeaderFooter_Api.addHtmlFooter(internalPdfDocument, footer,
                headerFooterOptions.getFirstPageNumber(),
                internalPdfDocument.getPageList(pageSelection),
                headerFooterOptions.getMarginLeftMm(), headerFooterOptions.getMarginRightMm(),
                headerFooterOptions.getMarginTopMm(), headerFooterOptions.getMarginBottomMm(),
                headerFooterOptions.getRenderPdfCssMediaType(), headerFooterOptions.getPdfTitle(),
                headerFooterOptions.getHtmlTitle(), overlapBehavior);
        return this;
    }
    //endregion

    //region Imaging

    /**
     * Draws an image onto the PDF document
     *
     * @param imagePath The image file path.
     * @param option    the option
     * @throws IOException the io exception
     */
    public final void drawImage(Path imagePath, DrawImageOptions option) throws IOException {
        Image_Api.drawImage(internalPdfDocument,
                Files.readAllBytes(imagePath), internalPdfDocument.getPageList(option.getPageSelection()), option.getX(),
                option.getY(),
                option.getWidth(), option.getHeight());
    }

    /**
     * Draws an image onto the PDF document
     *
     * @param imageBytes image byte array
     * @param option     the option
     */
    public final void drawImage(byte[] imageBytes, DrawImageOptions option) {
        Image_Api.drawImage(internalPdfDocument,
                imageBytes, internalPdfDocument.getPageList(option.getPageSelection()), option.getX(), option.getY(),
                option.getWidth(), option.getHeight());
    }

    /**
     * Rasterizes (renders) the PDF into BufferedImage objects.  1 BufferedImage for each page.
     *
     * @return An array of BufferedImage objects.
     * @throws IOException the io exception
     */
    public final List<BufferedImage> toBufferedImages() throws IOException {
        return toBufferedImages(new ToImageOptions());
    }

    /**
     * Rasterizes (renders) the PDF into BufferedImage objects.  1 BufferedImage for each page.
     *
     * @param options The {@link ToImageOptions}
     * @return An array of BufferedImage objects.
     * @throws IOException the io exception
     */
    public final List<BufferedImage> toBufferedImages(ToImageOptions options) throws IOException {
        return toBufferedImages(options, PageSelection.allPages());
    }

    /**
     * Rasterizes (renders) the PDF into BufferedImage objects.  1 BufferedImage for each page.
     *
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return An array of BufferedImage objects.
     * @throws IOException the io exception
     */
    public final List<BufferedImage> toBufferedImages(PageSelection pageSelection) throws IOException {
        return toBufferedImages(new ToImageOptions(), pageSelection);
    }

    /**
     * Rasterizes (renders) the PDF into BufferedImage objects.  1 BufferedImage for each page.
     *
     * @param options       The {@link ToImageOptions}
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return An array of BufferedImage objects.
     * @throws IOException the io exception
     */
    public final List<BufferedImage> toBufferedImages(ToImageOptions options, PageSelection pageSelection) throws IOException {
        return Image_Api.pdfToImage(internalPdfDocument,
                        internalPdfDocument.getPageList(pageSelection),
                        options.getDpi(), options.getImageMaxWidth(), options.getImageMaxHeight(), options.isFlatten()).stream()
                .map(bytes -> {
                    ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(bytes);
                    try {
                        return ImageIO.read(byteArrayInputStream);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }).collect(Collectors.toList());
    }


    /**
     * Renders the pages of the PDF as PNG (Portable Network Graphic) files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_pages_*.png
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toPngImages(String fileNamePattern)
            throws IOException {
        return this.toPngImages(fileNamePattern, new ToImageOptions(), PageSelection.allPages());
    }

    /**
     * Renders the pages of the PDF as PNG (Portable Network Graphic) files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_pages_*.png
     * @param options         The {@link ToImageOptions}
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toPngImages(String fileNamePattern, ToImageOptions options)
            throws IOException {
        return this.toPngImages(fileNamePattern, options, PageSelection.allPages());
    }

    /**
     * Renders the pages of the PDF as PNG (Portable Network Graphic) files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_pages_*.png
     * @param pageSelection   Selected page indexes. Default is all pages.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toPngImages(String fileNamePattern, PageSelection pageSelection)
            throws IOException {
        return this.toPngImages(fileNamePattern, new ToImageOptions(), pageSelection);
    }

    /**
     * Renders the pages of the PDF as PNG (Portable Network Graphic) files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_pages_*.png
     * @param options         The {@link ToImageOptions}
     * @param pageSelection   Selected page indexes. Default is all pages.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toPngImages(String fileNamePattern, ToImageOptions options, PageSelection pageSelection)
            throws IOException {
        return toImages(fileNamePattern, "png", options, pageSelection);
    }

    /**
     * Renders the pages of the PDF as specific image files type and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @param imageFileType   a specific image file type without dot.  E.g.  "jpg", "png", "bmp",                        "gif", "tiff"
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public List<String> toImages(String fileNamePattern, String imageFileType)
            throws IOException {
        return this.toImages(fileNamePattern, imageFileType, new ToImageOptions());
    }

    /**
     * Renders the pages of the PDF as specific image files type and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @param imageFileType   a specific image file type without dot.  E.g.  "jpg", "png", "bmp",                        "gif", "tiff"
     * @param options         The {@link ToImageOptions}
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public List<String> toImages(String fileNamePattern, String imageFileType, ToImageOptions options)
            throws IOException {
        return this.toImages(fileNamePattern, imageFileType, options, PageSelection.allPages());
    }

    /**
     * Renders the pages of the PDF as specific image files type and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @param imageFileType   a specific image file type without dot.  E.g.  "jpg", "png", "bmp",                        "gif", "tiff"
     * @param pageSelection   Selected page indexes. Default is all pages.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public List<String> toImages(String fileNamePattern, String imageFileType, PageSelection pageSelection)
            throws IOException {
        return this.toImages(fileNamePattern, imageFileType, new ToImageOptions(), pageSelection);
    }

    /**
     * Renders the pages of the PDF as specific image files type and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @param imageFileType   a specific image file type without dot.  E.g.  "jpg", "png", "bmp",                        "gif", "tiff"
     * @param options         The {@link ToImageOptions}
     * @param pageSelection   Selected page indexes. Default is all pages.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public List<String> toImages(String fileNamePattern, String imageFileType, ToImageOptions options, PageSelection pageSelection)
            throws IOException {

        List<byte[]> dataList = Image_Api.pdfToImage(
                internalPdfDocument, internalPdfDocument.getPageList(pageSelection),
                options.getDpi(), options.getImageMaxWidth(), options.getImageMaxHeight(), options.isFlatten());

        List<String> paths = new ArrayList<>();
        int imageIndex = 1;

        for (byte[] data : dataList) {
            if (imageFileType == null || imageFileType.isEmpty()) {
                imageFileType = FilenameUtils.getExtension(fileNamePattern);
            }

            // dissect file pattern
            String file_nam = FilenameUtils.getBaseName(fileNamePattern);
            String file_ext = FilenameUtils.getExtension(fileNamePattern);
            String file_dir = (new File(fileNamePattern)).getParent();
            String file_new = file_nam;
            // determine current image (page) index
            int current_index = imageIndex++;
            // replace asterisk with page index
            if (file_nam.contains("*")) {
                file_new = file_nam.replace("*", String.format("%1$s", current_index));
            }
            // .. or just append "_pg{index}"
            else if (dataList.size() > 1) {
                file_new = String.format("%1$s_pg%2$s", file_nam, current_index);
            }

            // reconstruct new path
            String path;
            path = java.nio.file.Paths.get(file_dir)
                    .resolve(String.format("%1$s%2$s", file_new, file_ext)).toString();
            // set to specified dpi

            ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(data);

            // save image
            Image_Api.writeImage(ImageIO.read(byteArrayInputStream), imageFileType, new File(path), options.getJpegQuality());
            paths.add(path);

        }

        return paths;
    }

    /**
     * Renders the pages of the PDF as JPEG image files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toJpegImages(String fileNamePattern)
            throws IOException {
        return this.toJpegImages(fileNamePattern, new ToImageOptions());
    }

    /**
     * Renders the pages of the PDF as JPEG image files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @param options         The {@link ToImageOptions}
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toJpegImages(String fileNamePattern, ToImageOptions options)
            throws IOException {
        return this.toJpegImages(fileNamePattern, options, PageSelection.allPages());
    }

    /**
     * Renders the pages of the PDF as JPEG image files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @param pageSelection   Selected page indexes. Default is all pages.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toJpegImages(String fileNamePattern, PageSelection pageSelection)
            throws IOException {
        return toImages(fileNamePattern, "jpg", new ToImageOptions(), pageSelection);
    }

    /**
     * Renders the pages of the PDF as JPEG image files and saves them to disk.
     * <p>Specific image dimensions and page numbers may be given as optional parameters.</p>
     * <p>fileNamePattern should normally contain an asterisk (*) character which will be substituted
     * for the page numbers.</p>
     *
     * @param fileNamePattern A full or partial file path for the output files containing an asterisk.                        E.g.  C:\images\pdf_page_*.jpg
     * @param options         The {@link ToImageOptions}
     * @param pageSelection   Selected page indexes. Default is all pages.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public final List<String> toJpegImages(String fileNamePattern, ToImageOptions options, PageSelection pageSelection)
            throws IOException {
        return toImages(fileNamePattern, "jpg", options, pageSelection);
    }

    /**
     * Renders the pages of the PDF as TIFF (Tagged Image File Format / Tif) file and saves it to disk.
     * Specific image dimensions and page numbers may be given as optional parameters
     * FileNamePattern should normally contain an asterisk (*) character which will be substituted for the
     * page numbers
     *
     * @param filePath A file path for the output file.  E.g.  C:\images\pdf_pages.tiff
     * @return A file path of the image file created.
     * @throws IOException the io exception
     */
    public String toMultiPageTiff(Path filePath)
            throws IOException {

        return toMultiPageTiff(filePath, new ToImageOptions(), PageSelection.allPages());
    }


    /**
     * Renders the pages of the PDF as TIFF (Tagged Image File Format / Tif) file and saves it to disk.
     * Specific image dimensions and page numbers may be given as optional parameters
     * FileNamePattern should normally contain an asterisk (*) character which will be substituted for the
     * page numbers
     *
     * @param filePath      A file path for the output file.  E.g.  C:\images\pdf_pages.tiff
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return A file path of the image file created.
     * @throws IOException the io exception
     */
    public String toMultiPageTiff(Path filePath, PageSelection pageSelection)
            throws IOException {

        return toMultiPageTiff(filePath, new ToImageOptions(), pageSelection);
    }

    /**
     * Renders the pages of the PDF as TIFF (Tagged Image File Format / Tif) file and saves it to disk.
     * Specific image dimensions and page numbers may be given as optional parameters
     * FileNamePattern should normally contain an asterisk (*) character which will be substituted for the
     * page numbers
     *
     * @param filePath A file path for the output file.  E.g.  C:\images\pdf_pages.tiff
     * @param options  The {@link ToImageOptions}
     * @return A file path of the image file created.
     * @throws IOException the io exception
     */
    public String toMultiPageTiff(Path filePath, ToImageOptions options)
            throws IOException {
        return toMultiPageTiff(filePath, options, PageSelection.allPages());
    }

    /**
     * Renders the pages of the PDF as TIFF (Tagged Image File Format / Tif) file and saves it to disk.
     * Specific image dimensions and page numbers may be given as optional parameters
     * FileNamePattern should normally contain an asterisk (*) character which will be substituted for the
     * page numbers
     *
     * @param filePath      A file path for the output file.  E.g.  C:\images\pdf_pages.tiff
     * @param options       The {@link ToImageOptions}
     * @param pageSelection Selected page indexes. Default is all pages.
     * @return A file path of the image file created.
     * @throws IOException the io exception
     */
    public String toMultiPageTiff(Path filePath, ToImageOptions options, PageSelection pageSelection)
            throws IOException {

        byte[] tifData = Image_Api.toMultiPageTiff(
                internalPdfDocument, internalPdfDocument.getPageList(pageSelection),
                options.getDpi(), options.getImageMaxWidth(), options.getImageMaxHeight(), options.isFlatten());

        return Files.write(filePath, tifData).toAbsolutePath().toString();
    }

    /**
     * Reduces the PDF's file size by compressing existing images using JPEG encoding and the specified quality setting.
     *
     * @param quality Quality (1 - 100) to use during compression
     * @deprecated Use {@link #compressAndSaveAs(String)} or {@link #compressPdfToBytes()} for QPdf smart compression.
     */
    @Deprecated
    public final void compressImages(int quality) {
        compressImages(quality, false);
    }

    /**
     * Reduces the PDF's file size by compressing existing images using JPEG encoding and the specified quality settings.
     *
     * @param quality            Quality (1 - 100) to use during compression
     * @param scaleToVisibleSize Scale down the image resolution according to its visible size in the                           PDF document; may cause distortion with some image configurations.                           Default is false.
     * @deprecated Use {@link #compressAndSaveAs(String)} or {@link #compressPdfToBytes()} for QPdf smart compression.
     */
    @Deprecated
    public final void compressImages(int quality, boolean scaleToVisibleSize) {
        if (quality < 1 || quality > 100) {
            throw new IndexOutOfBoundsException(String.format(
                    "Invalid quality specifier (%1$s) when compressing images. Quality must be between 1 and 100.",
                    quality));
        }
        Compress_Api.compressImages(internalPdfDocument, quality,
                scaleToVisibleSize);
    }

    /**
     * Remove document struct tree information which describes the logical layout of the document.
     * Removing the "structure tree" can significantly reduce the disk space used by the document.
     * Removing the "structure tree" of a complicated document can negatively impact text selection.
     */
    public final void compressStructTree(int quality, boolean scaleToVisibleSize) {
        Compress_Api.compressStructTree(internalPdfDocument);
    }

    /**
     * Compresses the PDF using QPdf smart compression and returns the compressed bytes in memory.
     * Unlike {@link #compressImages(int)}, this uses QPdf's full compression pipeline without saving to disk.
     *
     * @return the compressed PDF as a byte array
     */
    public final byte[] compressPdfToBytes() {
        return Compress_Api.compressInMemory(internalPdfDocument);
    }

    /**
     * Compresses the PDF using QPdf smart compression and returns the compressed bytes in memory.
     * Unlike {@link #compressImages(int)}, this uses QPdf's full compression pipeline without saving to disk.
     *
     * @param password the PDF password (empty string if none)
     * @return the compressed PDF as a byte array
     */
    public final byte[] compressPdfToBytes(String password) {
        return Compress_Api.compressInMemory(internalPdfDocument, password);
    }

    /**
     * Compresses the PDF using QPdf smart compression and returns the result as an InputStream.
     * This is the stream equivalent of {@link #compressPdfToBytes()}.
     *
     * @return the compressed PDF as an InputStream
     */
    public final InputStream compressPdfToStream() {
        return new ByteArrayInputStream(compressPdfToBytes());
    }

    /**
     * Compresses the PDF using QPdf smart compression and returns the result as an InputStream.
     * This is the stream equivalent of {@link #compressPdfToBytes(String)}.
     *
     * @param password the PDF password (empty string if none)
     * @return the compressed PDF as an InputStream
     */
    public final InputStream compressPdfToStream(String password) {
        return new ByteArrayInputStream(compressPdfToBytes(password));
    }

    /**
     * Compresses the PDF using QPdf smart compression and saves the result to a file.
     *
     * @param outputFilePath the file path to save the compressed PDF
     */
    public final void compressAndSaveAs(String outputFilePath) {
        Compress_Api.compressAndSaveAs(internalPdfDocument, outputFilePath);
    }

    /**
     * Compresses the PDF using QPdf smart compression and saves the result to a file,
     * with JPEG quality setting for image recompression.
     *
     * @param outputFilePath the file path to save the compressed PDF
     * @param jpegQuality    JPEG quality (1-100) for image recompression
     */
    public final void compressAndSaveAs(String outputFilePath, int jpegQuality) {
        Compress_Api.compressAndSaveAs(internalPdfDocument, outputFilePath, jpegQuality);
    }

    /**
     * Apply the advanced compression pipeline and save the result to a file.
     *
     * <p>Combines pdfium-side image DPI downsampling with qpdf-side structural
     * optimization in a single call.</p>
     *
     * @param outputFilePath the file path to save the compressed PDF
     * @param options        advanced compression options
     */
    public final void compressAndSaveAs(String outputFilePath,
                                        com.ironsoftware.ironpdf.compression.AdvancedCompressionOptions options) {
        Compress_Api.compressAndSaveAs(internalPdfDocument, outputFilePath, options);
    }

    /**
     * Apply the advanced compression pipeline to byte[] input and save the
     * result to a file.
     *
     * @param pdfBytes       the input PDF bytes
     * @param outputFilePath the file path to save the compressed PDF
     * @param password       the PDF password (empty string or null if none)
     * @param options        advanced compression options
     */
    public static void compressAndSaveAs(byte[] pdfBytes,
                                         String outputFilePath,
                                         String password,
                                         com.ironsoftware.ironpdf.compression.AdvancedCompressionOptions options) {
        Compress_Api.compressAndSaveAs(pdfBytes, outputFilePath, password, options);
    }

    /**
     * Apply the advanced compression pipeline to a stream input and save the
     * result to a file.
     */
    public static void compressAndSaveAs(InputStream pdfStream,
                                         String outputFilePath,
                                         String password,
                                         com.ironsoftware.ironpdf.compression.AdvancedCompressionOptions options) throws IOException {
        Compress_Api.compressAndSaveAs(pdfStream, outputFilePath, password, options);
    }

    //region Linearization

    /**
     * Check whether the PDF file at the given path is linearized (a.k.a. "Fast Web View").
     * A linearized PDF can be streamed and displayed incrementally by web browsers.
     *
     * @param pdfFilePath the path to the PDF file on disk
     * @return true if the file is linearized, false otherwise
     * @throws IOException if the file cannot be read
     */
    public static boolean isLinearized(String pdfFilePath) throws IOException {
        return Linearize_Api.isLinearized(pdfFilePath, "");
    }

    /**
     * Check whether the PDF file at the given path is linearized (a.k.a. "Fast Web View").
     * A linearized PDF can be streamed and displayed incrementally by web browsers.
     *
     * @param pdfFilePath the path to the PDF file on disk
     * @param password    the PDF password (empty string if none)
     * @return true if the file is linearized, false otherwise
     * @throws IOException if the file cannot be read
     */
    public static boolean isLinearized(String pdfFilePath, String password) throws IOException {
        return Linearize_Api.isLinearized(pdfFilePath, password);
    }

    /**
     * Check whether the PDF file at the given path is linearized (a.k.a. "Fast Web View").
     *
     * @param pdfFilePath the path to the PDF file on disk
     * @return true if the file is linearized, false otherwise
     * @throws IOException if the file cannot be read
     */
    public static boolean isLinearized(Path pdfFilePath) throws IOException {
        return Linearize_Api.isLinearized(pdfFilePath.toString(), "");
    }

    /**
     * Linearizes the current PDF document and returns the result as a byte array
     * using the {@link LinearizationMode#Automatic} strategy.
     *
     * @return the linearized PDF as a byte array
     */
    public final byte[] linearizePdfToBytes() {
        return linearizePdfToBytes(LinearizationMode.Automatic);
    }

    /**
     * Linearizes the current PDF document and returns the result as a byte array.
     *
     * @param mode the linearization strategy to use; defaults to {@link LinearizationMode#Automatic} if null
     * @return the linearized PDF as a byte array
     */
    public final byte[] linearizePdfToBytes(LinearizationMode mode) {
        String pwd = internalPdfDocument.userPassword == null ? "" : internalPdfDocument.userPassword;
        return Linearize_Api.linearizeCoreFromDocument(internalPdfDocument, pwd, mode);
    }

    /**
     * Linearizes the current PDF document and returns the result as a byte array.
     *
     * @param password the PDF password (empty string if none)
     * @return the linearized PDF as a byte array
     */
    public final byte[] linearizePdfToBytes(String password) {
        return linearizePdfToBytes(password, LinearizationMode.Automatic);
    }

    /**
     * Linearizes the current PDF document and returns the result as a byte array.
     *
     * @param password the PDF password (empty string if none)
     * @param mode     the linearization strategy to use
     * @return the linearized PDF as a byte array
     */
    public final byte[] linearizePdfToBytes(String password, LinearizationMode mode) {
        return Linearize_Api.linearizeCoreFromDocument(internalPdfDocument, password, mode);
    }

    /**
     * Linearizes the current PDF document and returns the result as an {@link InputStream}.
     * This is the stream equivalent of {@link #linearizePdfToBytes()}.
     *
     * @return the linearized PDF as an InputStream
     */
    public final InputStream linearizePdfToStream() {
        return new ByteArrayInputStream(linearizePdfToBytes());
    }

    /**
     * Linearizes the current PDF document and returns the result as an {@link InputStream}.
     *
     * @param mode the linearization strategy to use
     * @return the linearized PDF as an InputStream
     */
    public final InputStream linearizePdfToStream(LinearizationMode mode) {
        return new ByteArrayInputStream(linearizePdfToBytes(mode));
    }

    /**
     * Linearizes the current PDF document and returns the result as an {@link InputStream}.
     *
     * @param password the PDF password (empty string if none)
     * @return the linearized PDF as an InputStream
     */
    public final InputStream linearizePdfToStream(String password) {
        return new ByteArrayInputStream(linearizePdfToBytes(password));
    }

    /**
     * Linearizes the current PDF document and returns the result as an {@link InputStream}.
     *
     * @param password the PDF password (empty string if none)
     * @param mode     the linearization strategy to use
     * @return the linearized PDF as an InputStream
     */
    public final InputStream linearizePdfToStream(String password, LinearizationMode mode) {
        return new ByteArrayInputStream(linearizePdfToBytes(password, mode));
    }

    /**
     * Linearizes the current PDF document and saves the result to a file path.
     *
     * @param outputFilePath the file path to save the linearized PDF
     * @throws IOException if the file cannot be written
     */
    public final void saveAsLinearized(String outputFilePath) throws IOException {
        saveAsLinearized(outputFilePath, "");
    }

    /**
     * Linearizes the current PDF document and saves the result to a file path.
     *
     * @param outputFilePath the file path to save the linearized PDF
     * @param password       the PDF password (empty string if none)
     * @throws IOException if the file cannot be written
     */
    public final void saveAsLinearized(String outputFilePath, String password) throws IOException {
        if (outputFilePath == null || outputFilePath.trim().isEmpty()) {
            throw new IllegalArgumentException("Value 'outputFilePath' cannot be null or empty.");
        }
        byte[] linearized = linearizePdfToBytes(password);
        Files.write(Paths.get(outputFilePath), linearized);
    }

    /**
     * Static helper that linearizes the given PDF bytes and returns the linearized bytes
     * using the {@link LinearizationMode#Automatic} strategy.
     *
     * @param pdfBytes the PDF bytes to linearize
     * @return the linearized PDF as a byte array
     */
    public static byte[] linearizePdfToBytes(byte[] pdfBytes) {
        return Linearize_Api.linearizeCoreFromBytes(pdfBytes, "", LinearizationMode.Automatic);
    }

    /**
     * Static helper that linearizes the given PDF bytes and returns the linearized bytes.
     *
     * @param pdfBytes the PDF bytes to linearize
     * @param password the PDF password (empty string if none)
     * @return the linearized PDF as a byte array
     */
    public static byte[] linearizePdfToBytes(byte[] pdfBytes, String password) {
        return Linearize_Api.linearizeCoreFromBytes(pdfBytes, password, LinearizationMode.Automatic);
    }

    /**
     * Static helper that linearizes the given PDF bytes and returns the linearized bytes.
     *
     * @param pdfBytes the PDF bytes to linearize
     * @param password the PDF password (empty string if none)
     * @param mode     the linearization strategy to use
     * @return the linearized PDF as a byte array
     */
    public static byte[] linearizePdfToBytes(byte[] pdfBytes, String password, LinearizationMode mode) {
        return Linearize_Api.linearizeCoreFromBytes(pdfBytes, password, mode);
    }

    /**
     * Static helper that linearizes a PDF from an {@link InputStream} and returns the linearized bytes.
     *
     * @param pdfStream the input PDF stream
     * @return the linearized PDF as a byte array
     * @throws IOException if the stream cannot be read
     */
    public static byte[] linearizePdfToBytes(InputStream pdfStream) throws IOException {
        return linearizePdfToBytes(pdfStream, "", LinearizationMode.Automatic);
    }

    /**
     * Static helper that linearizes a PDF from an {@link InputStream} and returns the linearized bytes.
     *
     * @param pdfStream the input PDF stream
     * @param password  the PDF password (empty string if none)
     * @return the linearized PDF as a byte array
     * @throws IOException if the stream cannot be read
     */
    public static byte[] linearizePdfToBytes(InputStream pdfStream, String password) throws IOException {
        return linearizePdfToBytes(pdfStream, password, LinearizationMode.Automatic);
    }

    /**
     * Static helper that linearizes a PDF from an {@link InputStream} and returns the linearized bytes.
     *
     * @param pdfStream the input PDF stream
     * @param password  the PDF password (empty string if none)
     * @param mode      the linearization strategy to use
     * @return the linearized PDF as a byte array
     * @throws IOException if the stream cannot be read
     */
    public static byte[] linearizePdfToBytes(InputStream pdfStream, String password, LinearizationMode mode)
            throws IOException {
        if (pdfStream == null) {
            throw new IllegalArgumentException("The input stream cannot be null.");
        }
        byte[] pdfBytes = readAllBytes(pdfStream);
        return Linearize_Api.linearizeCoreFromBytes(pdfBytes, password, mode);
    }

    /**
     * Static helper that linearizes the given PDF bytes and saves the result to the given output file path.
     *
     * @param pdfBytes       the input PDF bytes
     * @param outputFilePath the path to save the linearized PDF
     * @throws IOException if the file cannot be written
     */
    public static void saveAsLinearized(byte[] pdfBytes, String outputFilePath) throws IOException {
        saveAsLinearized(pdfBytes, outputFilePath, "");
    }

    /**
     * Static helper that linearizes the given PDF bytes and saves the result to the given output file path.
     *
     * @param pdfBytes       the input PDF bytes
     * @param outputFilePath the path to save the linearized PDF
     * @param password       the PDF password (empty string if none)
     * @throws IOException if the file cannot be written
     */
    public static void saveAsLinearized(byte[] pdfBytes, String outputFilePath, String password) throws IOException {
        if (outputFilePath == null || outputFilePath.trim().isEmpty()) {
            throw new IllegalArgumentException("Value 'outputFilePath' cannot be null or empty.");
        }
        byte[] linearized = Linearize_Api.linearizeCoreFromBytes(pdfBytes, password, LinearizationMode.Automatic);
        Files.write(Paths.get(outputFilePath), linearized);
    }

    //endregion

    //region ElementLocations

    /**
     * Prefix used by the engine-side element query JavaScript extension when injecting anchor
     * markers. Must match {@code IronPdf.TableOfContents.ElementQueryJavascriptExtension.ELEMENT_QUERY_PREFIX}
     * on the C# side.
     */
    private static final String ELEMENT_QUERY_PREFIX = "ironpdf-elq-";

    /**
     * Retrieves the rendered page locations of HTML elements that were tracked during rendering.
     *
     * <p>To use this feature, set
     * {@link ChromePdfRenderOptions#setElementQuerySelectors(String[])}
     * with CSS selectors before rendering. After rendering, call this method to retrieve the
     * page index and coordinates of each matched element.</p>
     *
     * <p>Mirrors {@code IronPdf.PdfDocument.GetElementLocations()} on the C# side.</p>
     *
     * @return A list of {@link RenderedElementLocation} objects, one per matched element,
     * sorted in document order. Returns an empty list if no element query selectors were
     * configured or no elements matched.
     */
    public final List<RenderedElementLocation> getElementLocations() {
        if (cachedElementLocations != null) {
            return cachedElementLocations;
        }
        List<RenderedElementLocation> locations = new ArrayList<>();
        int pageCount = Page_Api.getPagesInfo(internalPdfDocument).size();

        for (int pageIdx = 0; pageIdx < pageCount; pageIdx++) {
            List<com.ironsoftware.ironpdf.internal.proto.PdfiumWrappedPdfAnnotationP> annotations =
                    Annotation_Api.getAnnotations(internalPdfDocument, pageIdx);

            for (com.ironsoftware.ironpdf.internal.proto.PdfiumWrappedPdfAnnotationP wrapped : annotations) {
                if (wrapped.getAnnotationsCase()
                        != com.ironsoftware.ironpdf.internal.proto.PdfiumWrappedPdfAnnotationP.AnnotationsCase.LINK) {
                    continue;
                }

                com.ironsoftware.ironpdf.internal.proto.PdfiumPdfLinkAnnotationP linkAnnotation = wrapped.getLink();
                if (!linkAnnotation.hasDest()) {
                    continue;
                }
                String dest = linkAnnotation.getDest();
                if (dest == null || !dest.startsWith(ELEMENT_QUERY_PREFIX)) {
                    continue;
                }

                String remainder = dest.substring(ELEMENT_QUERY_PREFIX.length());
                int dashIdx = remainder.indexOf('-');
                if (dashIdx <= 0) {
                    continue;
                }

                int elementIndex;
                try {
                    elementIndex = Integer.parseInt(remainder.substring(0, dashIdx));
                } catch (NumberFormatException ignored) {
                    continue;
                }

                String encodedText = remainder.substring(dashIdx + 1);
                String text;
                try {
                    text = java.net.URLDecoder.decode(encodedText, "UTF-8");
                } catch (java.io.UnsupportedEncodingException ignored) {
                    text = encodedText;
                }

                java.awt.geom.Rectangle2D.Double rect = null;
                if (linkAnnotation.getAnnotation().hasRectangle()) {
                    com.ironsoftware.ironpdf.internal.proto.Rectangle r =
                            linkAnnotation.getAnnotation().getRectangle();
                    rect = new java.awt.geom.Rectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight());
                }

                locations.add(new RenderedElementLocation(text, pageIdx, rect, elementIndex));
            }
        }

        locations.sort(java.util.Comparator.comparingInt(RenderedElementLocation::getElementIndex));
        cachedElementLocations = locations;
        return cachedElementLocations;
    }

    /**
     * Clears the cached result of {@link #getElementLocations()}, forcing a fresh scan of the
     * document's annotations on the next call. Call this if you've modified the document's
     * annotations or structure after rendering.
     */
    public final void resetElementLocationCache() {
        this.cachedElementLocations = null;
    }

    //endregion

    /**
     * Finds all embedded Images from within the PDF and returns them as a list of {@link BufferedImage} images.
     *
     * @return The extracted images as {@link BufferedImage} objects.
     * @throws IOException the io exception
     */
    public final List<BufferedImage> extractAllImages() throws IOException {
        return extractAllRawImages().stream().map(bytes -> {
            InputStream is = new ByteArrayInputStream(bytes);
            BufferedImage newBi;
            try {
                newBi = ImageIO.read(is);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            return newBi;
        }).collect(Collectors.toList());
    }


    /**
     * Finds all embedded Images from within the PDF and returns as a list of image bytes
     *
     * @return The extracted images as byte arrays.
     * @throws IOException the io exception
     */
    public final List<byte[]> extractAllRawImages() throws IOException {
        if (Page_Api.getPagesInfo(internalPdfDocument).size()
                == 0) {
            return new ArrayList<>();
        }
        return Image_Api.extractAllImages(internalPdfDocument);
    }

    /**
     * Finds all embedded Images from within the PDF and returns as a list of image bytes
     *
     * @param pageSelection The selected page index(es). Default is all pages.
     * @return The extracted images as {@link BufferedImage} objects.
     * @throws IOException the io exception
     */
    public final List<BufferedImage> extractAllImagesFromPages(PageSelection pageSelection)
            throws IOException {
        return extractAllRawImagesFromPages(pageSelection).stream().map(bytes -> {
            InputStream is = new ByteArrayInputStream(bytes);
            BufferedImage newBi;
            try {
                newBi = ImageIO.read(is);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            return newBi;
        }).collect(Collectors.toList());
    }


    /**
     * Finds all embedded Images from within the PDF and returns them as raw bytes.
     *
     * @param pageSelection The selected page index(es). Default is all pages.
     * @return The extracted images as byte arrays.
     * @throws IOException the io exception
     */
    public final List<byte[]> extractAllRawImagesFromPages(PageSelection pageSelection)
            throws IOException {
        if (Page_Api.getPagesInfo(internalPdfDocument).size()
                == 0) {
            return new ArrayList<>();
        }
        return Image_Api.extractAllImages(internalPdfDocument,
                internalPdfDocument.getPageList(pageSelection));
    }

    //endregion

    //region IO

    /**
     * Saves this PdfDocument to a file.
     *
     * @param filePath File Path
     * @return This PdfDocument for fluid code notation.
     * @throws IOException the io exception
     */
    public final PdfDocument saveAs(Path filePath) throws IOException {
        PdfDocument_Api.saveAs(internalPdfDocument,
                filePath.toAbsolutePath().toString());
        return this;
    }

    /**
     * Saves this PdfDocument to a file.
     *
     * @param filePath File path string
     * @return This PdfDocument for fluid code notation.
     * @throws IOException the io exception
     */
    public final PdfDocument saveAs(String filePath) throws IOException {
        PdfDocument_Api.saveAs(internalPdfDocument,
                filePath);
        return this;
    }

    /**
     * Saves this PdfDocument to a file.
     *
     * @param filePath File Path
     * @return This PdfDocument for fluid code notation.
     * @throws IOException the io exception
     */
    public final PdfDocument saveAsRevision(Path filePath) throws IOException {
        PdfDocument_Api.saveAsRevision(internalPdfDocument,
                filePath.toAbsolutePath().toString());
        return this;
    }

    /**
     * Saves this PdfDocument to a file.
     *
     * @param filePath File path string
     * @return This PdfDocument for fluid code notation.
     * @throws IOException the io exception
     */
    public final PdfDocument saveAsRevision(String filePath) throws IOException {
        PdfDocument_Api.saveAsRevision(internalPdfDocument,
                filePath);
        return this;
    }

    /**
     * Saves the PDF as byte array, including any changes.
     *
     * @return The PDF file as a byte array.
     */
    public final byte[] getBinaryData() {
        return PdfDocument_Api.getBytes(internalPdfDocument, false);
    }

    /**
     * Saves the PDF as byte array with changes appended to the end of the file.
     *
     * @return The PDF file as a byte array.
     */
    public final byte[] getBinaryDataIncremental() {
        return PdfDocument_Api.getBytes(internalPdfDocument, true);
    }


    /**
     * Saves the PDF as byte array at the specified revision number. {@link PdfDocument#saveAsRevision}
     *
     * @param index revision index
     * @return a {@link PdfDocument} document
     */
    public final byte[] getRevision(int index) {
        return PdfDocument_Api.getRevision(internalPdfDocument, index);
    }

    //endregion

    //region Print

    /**
     * Prints this PDF by sending it to the computer's real world printer(s).
     * <p>For advanced real-world printing options please implement your own java.awt.print code.
     * <p>This class {@link PdfDocument}implements java.awt.print.Printable.</p>
     *
     * @throws PrinterException the printer exception
     */
    public void print() throws PrinterException {
        Print_Api.print(internalPdfDocument, true);
    }

    /**
     * Prints this PDF by sending it to the computer's real world printer(s).
     * <p>For advanced real-world printing options please implement your own java.awt.print code.
     * <p>This class {@link PdfDocument}implements java.awt.print.Printable.</p>
     *
     * @throws PrinterException the printer exception
     */
    public void printWithoutDialog() throws PrinterException {
        Print_Api.print(internalPdfDocument, false);
    }

    @Override
    public int print(Graphics graphics, PageFormat pageFormat, int pageIndex)
            throws PrinterException {
        return internalPdfDocument.print(graphics, pageFormat, pageIndex);
    }

    //endregion

    //region Edit

    /**
     * Adds a watermark to this PDF.
     * <p>Please use {@link #applyStamp(Stamper)} for more control.</p>
     *
     * @param html              The HTML fragment which will be stamped onto your PDF.
     * @param opacity           Watermark transparent value. 0 is invisible, 100 if fully opaque.
     * @param verticalAlignment The vertical alignment of the watermark relative to the page.
     * @return Returns this {@link PdfDocument}, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument applyWatermark(String html, int opacity,
                                            VerticalAlignment verticalAlignment) {
        return applyWatermark(html, opacity, verticalAlignment, HorizontalAlignment.CENTER);
    }

    /**
     * Adds a watermark to this PDF.
     * <p>Please use {@link #applyStamp(Stamper)} for more control.</p>
     *
     * @param html                The HTML fragment which will be stamped onto your PDF.
     * @param opacity             Watermark transparent value. 0 is invisible, 100 if fully opaque.
     * @param verticalAlignment   The vertical alignment of the watermark relative to the page.
     * @param horizontalAlignment The horizontal alignment of the watermark relative to the page.
     * @return Returns this {@link PdfDocument}, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument applyWatermark(String html, int opacity,
                                            VerticalAlignment verticalAlignment, HorizontalAlignment horizontalAlignment) {
        HtmlStamper stamper = new HtmlStamper(html);
        stamper.setVerticalAlignment(verticalAlignment);
        stamper.setHorizontalAlignment(horizontalAlignment);
        stamper.setOpacity(opacity);
        applyStamp(stamper);
        return this;
    }

    /**
     * Adds Watermark to PDF, Please use {@link #applyStamp(Stamper)} for more control.
     *
     * @param html    The HTML fragment which will be stamped onto your PDF.
     * @param opacity Watermark transparent value. 0 is invisible, 100 if fully opaque.
     * @return Returns this {@link PdfDocument}, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument applyWatermark(String html, int opacity) {
        return applyWatermark(html, opacity, VerticalAlignment.MIDDLE, HorizontalAlignment.CENTER);
    }

    /**
     * Adds Watermark to PDF, Please use {@link #applyStamp(Stamper)} for more control.
     *
     * @param html The HTML fragment which will be stamped onto your PDF.
     * @return Returns this {@link PdfDocument}, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument applyWatermark(String html) {
        return applyWatermark(html, 50, VerticalAlignment.MIDDLE, HorizontalAlignment.CENTER);
    }


    /**
     * Edits the PDF by applying the  {@link Stamper}'s rendered to every page.
     *
     * @param stamper The  {@link Stamper} object that has the content to be stamped onto the PDF.
     * @return Returns this {@link PdfDocument}, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument applyStamp(Stamper stamper) {
        applyStamp(stamper, PageSelection.allPages());
        return this;
    }

    /**
     * Edits the PDF by applying the  {@link Stamper}'s rendered to  only selected page(s).
     *
     * @param stamper       The  {@link Stamper} object that has the content to be stamped onto the PDF.
     * @param pageSelection The selected page index(es). Default is all pages,
     * @return Returns this {@link PdfDocument}, allowing for a 'fluent'  chained in-line code style
     */
    public final PdfDocument applyStamp(Stamper stamper, PageSelection pageSelection) {
        Stamp_Api.applyStamp(internalPdfDocument, stamper, internalPdfDocument.getPageInfoList(pageSelection));
        return this;
    }


    //endregion

    //region Text

    /**
     * Extracts the written text content from the PDF and returns it as a string.
     *
     * @return All text in the PDF as a string. <p>Pages are separated by 4 consecutive line breaks</p>
     */
    public final String extractAllText() {
        return Text_Api.extractAllText(internalPdfDocument);
    }

    /**
     * Extracts the text content from one page of the PDF and returns it as a string.
     *
     * @param pageSelection The selected page index(es). Default is all pages.
     * @return The text extracted from the PDF page as a string.
     */
    public final String extractTextFromPage(PageSelection pageSelection) {
        return Text_Api.extractAllText(internalPdfDocument,
                internalPdfDocument.getPageList(pageSelection));
    }

    /**
     * Replace the specified old text with new text on a given page.
     *
     * @param pageSelection     The selected page index(es).
     * @param oldText           Old text to remove.
     * @param newText           New text to add.
     */
    public final void replaceText(PageSelection pageSelection, String oldText, String newText) {
        replaceText(pageSelection, oldText, newText, null, null);
    }

    /**
     * Replace the specified old text with new text on a given page.
     *
     * @param pageSelection     The selected page index(es).
     * @param oldText           Old text to remove.
     * @param newText           New text to add.
     * @param customFont        The font to use for the new text (nullable).
     * @param customFontSize    The font size to use for the new text (nullable).
     */
    public final void replaceText(PageSelection pageSelection, String oldText, String newText, FontTypes customFont, Float customFontSize) {
        internalPdfDocument.getPageList(pageSelection).forEach(page -> {
            Text_Api.replaceTextOnPage(internalPdfDocument, page, oldText, newText, customFont, customFontSize);
        });
    }

    /**
     * Gets the text objects of a page, with their position, font size and color.
     *
     * @param pageIndex the page index. The first page has index 0.
     * @return the text objects, in the order of the PDF
     */
    public final List<PdfTextObject> getTextObjects(int pageIndex) {
        return Text_Api.getTextObjects(internalPdfDocument, pageIndex);
    }

    /**
     * Gets the text of a page as blocks (paragraphs) with lines and spans, in reading order.
     *
     * @param pageIndex the page index. The first page has index 0.
     * @return the text blocks
     */
    public final List<PdfTextBlock> getTextBlocks(int pageIndex) {
        return TextStructureBuilder.build(getTextObjects(pageIndex));
    }

    //endregion

    //region Redaction

    /**
     * Removes a text from all pages, and covers it with a black rectangle. It cannot be undone. Text in images is not
     * found: use {@link #redactRegions(List, PageSelection)} for it.
     *
     * @param text the text to remove. Only complete words match, in upper or lower case.
     */
    public final void redactText(String text) {
        redactText(text, PageSelection.allPages(), new RedactTextOptions());
    }

    /**
     * Removes a text from the selected pages. It cannot be undone. Text in images is not found: use
     * {@link #redactRegions(List, PageSelection)} for it. All pages are tried before a page that fails gives an error.
     *
     * @param text          the text to remove
     * @param pageSelection the pages
     * @param options       the options
     */
    public final void redactText(String text, PageSelection pageSelection, RedactTextOptions options) {
        Redaction_Api.redactText(internalPdfDocument, text, pageSelection, options);
    }

    /**
     * Removes the text and the image data in the regions from the selected pages, and covers the regions with black
     * rectangles. It cannot be undone. Writes a warning to the log when the data of an image could not be removed.
     *
     * @param regions       the regions in points. X and Y are the bottom left corner, measured from the bottom left
     *                      corner of the page.
     * @param pageSelection the pages
     * @return what happened with the images in the regions
     */
    public final RedactRegionsResult redactRegions(List<? extends Rectangle2D> regions, PageSelection pageSelection) {
        return redactRegions(regions, pageSelection, false);
    }

    /**
     * Removes the text and the image data in the regions from the selected pages, and covers the regions with black
     * rectangles. It cannot be undone.
     *
     * @param regions                 the regions in points. X and Y are the bottom left corner, measured from the bottom
     *                                left corner of the page.
     * @param pageSelection           the pages
     * @param throwOnUnredactedImages true to throw an {@link IllegalStateException} when the data of an image could not
     *                                be removed. All pages are redacted before the error.
     * @return what happened with the images in the regions
     */
    public final RedactRegionsResult redactRegions(List<? extends Rectangle2D> regions, PageSelection pageSelection,
                                                   boolean throwOnUnredactedImages) {
        return Redaction_Api.redactRegions(internalPdfDocument, regions, pageSelection, throwOnUnredactedImages);
    }

    //endregion

    //region Fonts

    /**
     * Gets the fonts of the document. A {@link com.ironsoftware.ironpdf.font.PdfFontType#TYPE0} font and its descendant
     * font are two entries.
     *
     * @return the fonts
     */
    public final List<PdfFontInfo> getFonts() {
        return Font_Api.getFonts(internalPdfDocument);
    }

    /**
     * Embeds a font file in the document for a font. The font file must be of the same font.
     *
     * @param fontObjectNumber {@link PdfFontInfo#getObjectNumber()} of the font
     * @param fontData         the content of the font file
     * @return the font after the change
     */
    public final PdfFontInfo embedFont(long fontObjectNumber, byte[] fontData) {
        return Font_Api.embedFont(internalPdfDocument, fontObjectNumber, fontData);
    }

    /**
     * Removes the font file of a font, which makes the document smaller. A viewer that does not have the font shows the
     * text in another font. For a {@link com.ironsoftware.ironpdf.font.PdfFontType#TYPE0} font, use the number of its
     * descendant font.
     *
     * @param fontObjectNumber {@link PdfFontInfo#getObjectNumber()} of the font
     * @return the font after the change
     */
    public final PdfFontInfo unembedFont(long fontObjectNumber) {
        return Font_Api.unembedFont(internalPdfDocument, fontObjectNumber);
    }

    /**
     * Replaces a font with a standard font. Text with characters that the standard font does not have keeps its font.
     * <p>A {@link com.ironsoftware.ironpdf.font.PdfFontType#TYPE0} font and its descendant font are two entries in
     * {@link #getFonts()}. Replace the TYPE0 font only: a call for the descendant font throws.</p>
     *
     * @param fontObjectNumber {@link PdfFontInfo#getObjectNumber()} of the font
     * @param replacement      the new font
     * @return the new font. It can have another object number.
     * @throws IllegalStateException when no text could be changed, for example to
     *                               {@link StandardFont#SYMBOL} for letters
     */
    public final PdfFontInfo replaceFont(long fontObjectNumber, StandardFont replacement) {
        return Font_Api.replaceFont(internalPdfDocument, fontObjectNumber, replacement);
    }

    /**
     * Replaces a font with a font file.
     * <p><b>Use a font file with the same glyph order as the old font</b>, for example the full font of a subset, or a
     * newer version of the font. The text in the PDF refers to glyph numbers, and they do not change. With another
     * glyph order, the page shows wrong characters. Check the result with {@link #extractAllText()}.</p>
     * <p>A {@link com.ironsoftware.ironpdf.font.PdfFontType#TYPE0} font and its descendant font are two entries in
     * {@link #getFonts()}. Replace the TYPE0 font only: a call for the descendant font throws.</p>
     *
     * @param fontObjectNumber {@link PdfFontInfo#getObjectNumber()} of the font
     * @param fontData         the content of the font file
     * @return the new font. It can have another object number.
     */
    public final PdfFontInfo replaceFont(long fontObjectNumber, byte[] fontData) {
        return Font_Api.replaceFont(internalPdfDocument, fontObjectNumber, fontData);
    }

    //endregion

    //region Scan and sanitize

    /**
     * Scans the document for risks, for example JavaScript, with the built-in YARA rules of IronPdfEngine.
     *
     * @return the scan result
     */
    public final PdfScanResult scan() {
        return Cleaner_Api.scan(internalPdfDocument, Collections.emptyList());
    }

    /**
     * Scans the document with your own YARA rules instead of the built-in rules.
     *
     * @param yaraRuleFiles the YARA rule files (UTF-8)
     * @return the scan result
     * @throws IOException when a file cannot be read
     */
    public final PdfScanResult scan(List<Path> yaraRuleFiles) throws IOException {
        if (yaraRuleFiles.isEmpty()) {
            throw new IllegalArgumentException("There is no YARA rule file. Use scan() for the built-in rules.");
        }
        List<String> rules = new ArrayList<>();
        for (Path file : yaraRuleFiles) {
            String content = new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8);
            // the YARA compiler does not accept a byte order mark
            content = content.startsWith("\uFEFF") ? content.substring(1) : content;
            // without this check, the engine would use its built-in rules
            if (content.trim().isEmpty()) {
                throw new IllegalArgumentException("The YARA rule file is empty: " + file);
            }
            rules.add(content);
        }
        return Cleaner_Api.scan(internalPdfDocument, rules);
    }

    /**
     * Makes a clean copy of the document from SVG images of the pages, without scripts and other active content.
     * The text can still be selected. The layout can be slightly different. This document does not change.
     *
     * @return the new document
     */
    public final PdfDocument sanitizeWithSvg() {
        return new PdfDocument(Cleaner_Api.sanitizeWithSvg(internalPdfDocument));
    }

    /**
     * Makes a clean copy of the document from bitmap images of the pages, without scripts and other active content.
     * The new document has no text, only images. This document does not change.
     *
     * @return the new document
     */
    public final PdfDocument sanitizeWithBitmap() {
        return new PdfDocument(Cleaner_Api.sanitizeWithBitmap(internalPdfDocument));
    }

    //endregion

    //region Render

    /**
     * Creates a PDF file from a local Html file, and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * @param htmlFilePath Path to a Html to be rendered as a PDF.
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath) throws IOException {
        return renderHtmlFileAsPdf(htmlFilePath, null, null, null);
    }

    /**
     * Creates a PDF file from a local Html file, and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * @param htmlFilePath Path to a Html to be rendered as a PDF.
     * @param baseUrl      Optional. Setting the BaseURL property gives the relative file path or URL context for hyperlinks, images, CSS and JavaScript files.
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath, String baseUrl) throws IOException {
        return renderHtmlFileAsPdf(htmlFilePath, baseUrl, null, null);
    }


    /**
     * Creates a PDF file from a local Html file, and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * @param htmlFilePath     Path to a Html to be rendered as a PDF.
     * @param renderOptions    Rendering options
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath,
                                                  ChromePdfRenderOptions renderOptions,
                                                  ChromeHttpLoginCredentials loginCredentials) throws IOException {
        return renderHtmlFileAsPdf(htmlFilePath, null, renderOptions, loginCredentials);
    }

    /**
     * Creates a PDF file from a local Html file, and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * @param htmlFilePath     Path to a Html to be rendered as a PDF.
     * @param baseUrl          Optional. Setting the BaseURL property gives the relative file path or URL context for hyperlinks, images, CSS and JavaScript files.
     * @param renderOptions    Rendering options
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath,
                                                  String baseUrl,
                                                  ChromePdfRenderOptions renderOptions,
                                                  ChromeHttpLoginCredentials loginCredentials) throws IOException {
        return new PdfDocument(Render_Api.renderHtmlFileAsPdf(htmlFilePath, renderOptions, loginCredentials));
    }

    /**
     * Creates a PDF file from a local Html file, and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * @param htmlFilePath     Path to a Html to be rendered as a PDF.
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath,
                                                  ChromeHttpLoginCredentials loginCredentials
    ) throws IOException {
        return renderHtmlFileAsPdf(htmlFilePath, null, null, loginCredentials);
    }

    /**
     * Creates a PDF file from a local Html file, and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * @param htmlFilePath     Path to a Html to be rendered as a PDF.
     * @param baseUrl          Optional. Setting the BaseURL property gives the relative file path or URL context for hyperlinks, images, CSS and JavaScript files.
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath,
                                                  String baseUrl,
                                                  ChromeHttpLoginCredentials loginCredentials
    ) throws IOException {
        return renderHtmlFileAsPdf(htmlFilePath, baseUrl, null, loginCredentials);
    }

    /**
     * Creates a PDF file from a local HTML file and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * <p>------------------------------------------------</p>
     *
     * <p><b>Usage:</b></p>
     * <pre>
     * PdfDocument pdf = renderHtmlAsPdf(htmlFilePath, renderOptions);
     * </pre>
     *
     * <p>------------------------------------------------</p>
     *
     * @param htmlFilePath   The path to the local HTML file to be rendered as a PDF.
     * @param renderOptions  Rendering options used for PDF generation.
     * @return               A {@link PdfDocument} generated from the provided HTML file.
     * @throws IOException   If an I/O error occurs while accessing the file or generating the PDF.
     *
     * <p><b>Important Notes:</b></p>
     *
     * <p>📄 <b>Input:</b> Requires access to a local HTML file on disk.</p>
     *
     * <p><b>Related Methods:</b></p>
     * <p>📌 <code>renderZipAsPdf()</code> — Use it for IronPdfEngine in Docker or on a remote server
     * when the page uses local files.</p>
     */

    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath,
                                                  ChromePdfRenderOptions renderOptions
    ) throws IOException {
        return renderHtmlFileAsPdf(htmlFilePath, renderOptions, null);
    }

    /**
     * Creates a PDF file from a local Html file, and returns it as a {@link PdfDocument}.
     *
     * <p><b>IronPdfEngine in Docker or on a remote server:</b> renderHtmlFileAsPdf sends only the content of the
     * HTML file. The engine does not receive the CSS, image, font or script files that the page references with
     * relative paths. If the page uses local files, put the HTML file and its files in a .zip and use
     * {@code renderZipAsPdf}. Keep the same relative paths in the zip. When the client starts IronPdfEngine
     * on the same machine (the default), renderHtmlFileAsPdf reads the page and its local files as before.</p>
     *
     * @param htmlFilePath  Path to a Html to be rendered as a PDF.
     * @param baseUrl       Optional. Setting the BaseURL property gives the relative file path or URL context for hyperlinks, images, CSS and JavaScript files.
     * @param renderOptions Rendering options
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderHtmlFileAsPdf(String htmlFilePath,
                                                  String baseUrl,
                                                  ChromePdfRenderOptions renderOptions
    ) throws IOException {
        return renderHtmlFileAsPdf(htmlFilePath, baseUrl, renderOptions, null);
    }

    /**
     * Creates a PDF file from a URL or local file path and returns it as a
     * {@link PdfDocument}.
     *
     * @param url An absolute (fully formed) Uri.  Points to the Html document to be rendered as a PDF.
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderUrlAsPdf(String url) {
        return renderUrlAsPdf(url, null, null);
    }

    /**
     * Creates a PDF file from a URL or local file path and returns it as a
     * {@link PdfDocument}.
     *
     * @param url              An absolute (fully formed) Uri.  Points to the Html document to be rendered as a PDF.
     * @param renderOptions    Rendering options
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderUrlAsPdf(String url,
                                             ChromePdfRenderOptions renderOptions,
                                             ChromeHttpLoginCredentials loginCredentials) {
        return new PdfDocument(Render_Api.renderUrlAsPdf(url, renderOptions, loginCredentials));
    }

    /**
     * Creates a PDF file from a URL or local file path and returns it as a
     * {@link PdfDocument}.
     *
     * @param url              An absolute (fully formed) Uri.  Points to the Html document to be rendered as a PDF.
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderUrlAsPdf(String url,
                                             ChromeHttpLoginCredentials loginCredentials) {
        return renderUrlAsPdf(url, null, loginCredentials);
    }

    /**
     * Creates a PDF file from a URL or local file path and returns it as a
     * {@link PdfDocument}.
     *
     * @param url           An absolute (fully formed) Uri.  Points to the Html document to be rendered as a PDF.
     * @param renderOptions Rendering options
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderUrlAsPdf(String url,
                                             ChromePdfRenderOptions renderOptions) {
        return renderUrlAsPdf(url, renderOptions, null);
    }

    /**
     * Creates a PDF file from a Html string, and returns it as a {@link PdfDocument}.
     *
     * @param html The Html to be rendered as a PDF.
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderHtmlAsPdf(String html) {
        return renderHtmlAsPdf(html, null, null);
    }

    /**
     * Creates a PDF file from a Html string, and returns it as a {@link PdfDocument}.
     *
     * @param html             The Html to be rendered as a PDF.
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderHtmlAsPdf(String html,
                                              ChromeHttpLoginCredentials loginCredentials) {
        return renderHtmlAsPdf(html, null, loginCredentials);
    }

    /**
     * Creates a PDF file from a Html string, and returns it as a {@link PdfDocument}.
     *
     * @param html          The Html to be rendered as a PDF.
     * @param renderOptions Rendering options
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderHtmlAsPdf(String html,
                                              ChromePdfRenderOptions renderOptions) {
        return renderHtmlAsPdf(html, renderOptions, null);
    }

    /**
     * Creates a PDF file from a Html string, and returns it as a {@link PdfDocument}.
     *
     * @param html             The Html to be rendered as a PDF.
     * @param renderOptions    Rendering options
     * @param loginCredentials Http login credentials
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderHtmlAsPdf(String html,
                                              ChromePdfRenderOptions renderOptions,
                                              ChromeHttpLoginCredentials loginCredentials) {
        return new PdfDocument(Render_Api.renderHtmlAsPdf(html, renderOptions, loginCredentials));
    }

    /**
     * Creates a PDF file from RTF string, and returns it as a {@link PdfDocument}.
     *
     * @param rtfString The RTF string to be rendered as a PDF.
     * @return A {@link PdfDocument}
     */
    public static PdfDocument renderRtfAsPdf(String rtfString) {
        return new PdfDocument(Render_Api.renderRtfAsPdf(rtfString));
    }

    /**
     * Creates a PDF file from RTF file, and returns it as a {@link PdfDocument}.
     *
     * @param rtfFilePath The RTF file path to be rendered as a PDF.
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderRtfFileAsPdf(String rtfFilePath) throws IOException {
        return renderRtfFileAsPdf(Paths.get(rtfFilePath));
    }

    /**
     * Creates a PDF file from RTF file, and returns it as a {@link PdfDocument}.
     *
     * @param rtfFilePath The RTF file path to be rendered as a PDF.
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderRtfFileAsPdf(Path rtfFilePath) throws IOException {
        return new PdfDocument(Render_Api.renderRtfAsPdf(String.join(System.lineSeparator(), Files.readAllLines(rtfFilePath))));
    }

    /**
     * Creates a PDF file from a local Zip file, and returns it as a {@link PdfDocument}.
     * <p>IronPDF is a W3C standards compliant HTML rendering based on Google's Chromium browser.  If your output PDF does not look as expected:
     * <p> - Validate your HTML file using  https://validator.w3.org/ &amp; CSS https://jigsaw.w3.org/css-validator/
     * <p> - To debug HTML, view the file in Chrome web browser's print preview which will work almost exactly as IronPDF.
     * <p> - Read our detailed documentation on pixel perfect HTML to PDF: https://ironpdf.com/tutorials/pixel-perfect-html-to-pdf/
     *
     * @param zipFilePath   Path to a Zip to be rendered as a PDF.
     * @param mainFile      Name of the primary HTML file.
     * @param renderOptions Rendering options
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderZipAsPdf(Path zipFilePath, String mainFile, ChromePdfRenderOptions renderOptions) throws IOException {
        return new PdfDocument(Render_Api.renderZipAsPdf(zipFilePath, mainFile, renderOptions, new ChromeHttpLoginCredentials()));
    }

    /**
     * Creates a PDF file from a local Zip file, and returns it as a {@link PdfDocument}.
     * <p>IronPDF is a W3C standards compliant HTML rendering based on Google's Chromium browser.  If your output PDF does not look as expected:
     * <p> - Validate your HTML file using  https://validator.w3.org/ &amp; CSS https://jigsaw.w3.org/css-validator/
     * <p> - To debug HTML, view the file in Chrome web browser's print preview which will work almost exactly as IronPDF.
     * <p> - Read our detailed documentation on pixel perfect HTML to PDF: https://ironpdf.com/tutorials/pixel-perfect-html-to-pdf/
     *
     * @param zipFilePath Path to a Zip to be rendered as a PDF.
     * @param mainFile    Name of the primary HTML file.
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public static PdfDocument renderZipAsPdf(Path zipFilePath, String mainFile) throws IOException {
        return new PdfDocument(Render_Api.renderZipAsPdf(zipFilePath, mainFile, new ChromePdfRenderOptions(), new ChromeHttpLoginCredentials()));
    }

    //endregion

    //region pdfA

    /**
     * Save the current document into the PDF-A (PDF/A-3B ISO 19005-3) standard format
     *
     * @param filePath Target file path string
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument saveAsPdfA(String filePath) throws IOException {
        return convertToPdfA().saveAs(filePath);
    }

    /**
     * Save the current document into the PDF-A (PDF/A-3B ISO 19005-3) standard format
     *
     * @param filePath Target file path string
     * @param customICCFilePath (Optional) Custom color profile file path
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument saveAsPdfA(String filePath, String customICCFilePath) throws IOException {
        return convertToPdfA(customICCFilePath).saveAs(filePath);
    }

    /**
     * Save the current document into the specified PDF-A standard format
     *
     * @param filePath Target file path string
     * @param pdfAVersion PDF-A standard version
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument saveAsPdfA(String filePath, PdfAVersions pdfAVersion) throws IOException {
        return convertToPdfA(pdfAVersion).saveAs(filePath);
    }

    /**
     * Save the current document into the specified PDF-A standard format
     *
     * @param filePath Target file path string
     * @param pdfAVersion PDF-A standard version
     * @param customICCFilePath (Optional) Custom color profile file path
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument saveAsPdfA(String filePath, PdfAVersions pdfAVersion, String customICCFilePath) throws IOException {
        return convertToPdfA(pdfAVersion, customICCFilePath).saveAs(filePath);
    }

    /**
     * Convert the current document into the PDF-A (PDF/A-3B ISO 19005-3) standard format
     *
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument convertToPdfA() throws IOException {
        internalPdfDocument = PdfDocument_Api.toPdfA(internalPdfDocument, new byte[0], PdfAVersions.PdfA3b);
        return this;
    }

    /**
     * Convert the current document into the PDF-A (PDF/A-3B ISO 19005-3) standard format
     *
     * @param customICCFilePath (Optional) Custom color profile file path
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument convertToPdfA(String customICCFilePath) throws IOException {
        internalPdfDocument = PdfDocument_Api.toPdfA(internalPdfDocument, Files.readAllBytes(Paths.get(customICCFilePath)), PdfAVersions.PdfA3b);
        return this;
    }

    /**
     * Convert the current document into the specified PDF-A standard format
     * <p>To sign a PDF/A-4 document, save it and open it again first: a signature that is added before that is not
     * valid.</p>
     * <p>A PDF/A-4 document that is opened and saved again, also to sign it, is no longer valid PDF/A-4, because
     * IronPdfEngine adds an /Info entry. For a document that is signed and valid PDF/A, use PDF/A-3b.</p>
     *
     * @param pdfAVersion PDF-A standard version
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument convertToPdfA(PdfAVersions pdfAVersion) throws IOException {
        internalPdfDocument = PdfDocument_Api.toPdfA(internalPdfDocument, new byte[0], pdfAVersion);
        return this;
    }

    /**
     * Convert the current document into the specified PDF-A standard format
     * <p>To sign a PDF/A-4 document, save it and open it again first: a signature that is added before that is not
     * valid.</p>
     * <p>A PDF/A-4 document that is opened and saved again, also to sign it, is no longer valid PDF/A-4, because
     * IronPdfEngine adds an /Info entry. For a document that is signed and valid PDF/A, use PDF/A-3b.</p>
     *
     * @param pdfAVersion PDF-A standard version
     * @param customICCFilePath (Optional) Custom color profile file path
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument convertToPdfA(PdfAVersions pdfAVersion, String customICCFilePath) throws IOException {
        internalPdfDocument = PdfDocument_Api.toPdfA(internalPdfDocument, Files.readAllBytes(Paths.get(customICCFilePath)), pdfAVersion);
        return this;
    }

    /**
     * Convert the current document into the specified PDF-A standard format, and embed files in it, for example the XML
     * of a Factur-X / ZUGFeRD invoice.
     *
     * @param pdfAVersion PDF-A standard version: PdfA3a, PdfA3b, PdfA4e or PdfA4f. Use PdfA3b for e-invoices.
     * @param embedFiles  the files. At most one of them can be an XML file (the invoice).
     * @return A {@link PdfDocument}
     * @throws IOException when a file cannot be read
     */
    public PdfDocument convertToPdfA(PdfAVersions pdfAVersion, List<EmbedFile> embedFiles) throws IOException {
        internalPdfDocument = PdfAEmbed_Api.toPdfA(internalPdfDocument, new byte[0], pdfAVersion, embedFiles);
        return this;
    }

    /**
     * Convert the current document into the specified PDF-A standard format, and embed files in it, for example the XML
     * of a Factur-X / ZUGFeRD invoice.
     *
     * @param pdfAVersion       PDF-A standard version: PdfA3a, PdfA3b, PdfA4e or PdfA4f. Use PdfA3b for e-invoices.
     * @param embedFiles        the files. At most one of them can be an XML file (the invoice).
     * @param customICCFilePath Custom color profile file path
     * @return A {@link PdfDocument}
     * @throws IOException when a file cannot be read
     */
    public PdfDocument convertToPdfA(PdfAVersions pdfAVersion, List<EmbedFile> embedFiles, String customICCFilePath) throws IOException {
        internalPdfDocument = PdfAEmbed_Api.toPdfA(internalPdfDocument, Files.readAllBytes(Paths.get(customICCFilePath)), pdfAVersion, embedFiles);
        return this;
    }

    /**
     * Save the current document into the specified PDF/UA standard format. Compliant with the ISO 14289-1 (PDF/UA-1)
     * @param naturalLanguages Natural Languages Specification
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument saveAsPdfUA(String filePath, NaturalLanguages naturalLanguages) throws IOException {
        return convertToPdfUA(naturalLanguages).saveAs(filePath);
    }

    /**
     * Convert the current document into the specified PDF/UA standard format (defaults to PDF/UA-1)
     * @param naturalLanguages Natural Languages Specification
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument convertToPdfUA(NaturalLanguages naturalLanguages) throws IOException {
        return convertToPdfUA(naturalLanguages, PdfUAVersions.PdfUA1);
    }

    /**
     * Convert the current document into the specified PDF/UA standard format
     * @param naturalLanguages Natural Languages Specification
     * @param pdfUaVersion PDF/UA standard version
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     */
    public PdfDocument convertToPdfUA(NaturalLanguages naturalLanguages, PdfUAVersions pdfUaVersion) throws IOException {
        PdfDocument_Api.toPdfUA(internalPdfDocument, naturalLanguages.getValue(), pdfUaVersion);
        return this;
    }

    /**
     * Save the current document into the specified PDF/UA standard format (PDF/UA-1), tagging it with any
     * BCP-47 language tag. Use this when the language, or the exact language-region form you need, has no
     * {@link NaturalLanguages} member.
     * <p>Language tags need an IronPdfEngine that supports them; an older engine fails the call with an
     * {@link IllegalStateException} that says so.</p>
     * @param filePath the file path
     * @param languageTag BCP-47 language tag written as the catalog /Lang, such as "nb-NO", "pl" or "zh-Hant-TW"
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     * @throws IllegalArgumentException when the tag is null, empty or not a well-formed BCP-47 tag
     */
    public PdfDocument saveAsPdfUA(String filePath, String languageTag) throws IOException {
        return convertToPdfUA(languageTag).saveAs(filePath);
    }

    /**
     * Convert the current document into the specified PDF/UA standard format (defaults to PDF/UA-1), tagging it
     * with any BCP-47 language tag. Use this when the language, or the exact language-region form you need, has
     * no {@link NaturalLanguages} member.
     * <p>Language tags need an IronPdfEngine that supports them; an older engine fails the call with an
     * {@link IllegalStateException} that says so.</p>
     * @param languageTag BCP-47 language tag written as the catalog /Lang, such as "nb-NO", "pl" or "zh-Hant-TW"
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     * @throws IllegalArgumentException when the tag is null, empty or not a well-formed BCP-47 tag
     */
    public PdfDocument convertToPdfUA(String languageTag) throws IOException {
        return convertToPdfUA(languageTag, PdfUAVersions.PdfUA1);
    }

    /**
     * Convert the current document into the specified PDF/UA standard format, tagging it with any BCP-47
     * language tag. The tag must be well-formed (RFC 5646) but is not checked against the IANA registry.
     * A document that already declares a /Lang keeps it; the tag is only written when there is none, as with the
     * {@link NaturalLanguages} overload.
     * <p>Language tags need an IronPdfEngine that supports them; an older engine fails the call with an
     * {@link IllegalStateException} that says so.</p>
     * @param languageTag BCP-47 language tag written as the catalog /Lang, such as "nb-NO", "pl" or "zh-Hant-TW"
     * @param pdfUaVersion PDF/UA standard version
     * @return A {@link PdfDocument}
     * @throws IOException the io exception
     * @throws IllegalArgumentException when the tag is null, empty or not a well-formed BCP-47 tag
     */
    public PdfDocument convertToPdfUA(String languageTag, PdfUAVersions pdfUaVersion) throws IOException {
        PdfDocument_Api.toPdfUA(internalPdfDocument, languageTag, pdfUaVersion);
        return this;
    }

    /**
     * Sets (or overwrites) the accessibility alternate text on a single image in this PDF. The image
     * is tagged immediately with a Figure structure element carrying the alternate text, so the tag
     * is present as soon as this call returns. A later {@link #convertToPdfUA(NaturalLanguages)}
     * preserves the tag and is required for full PDF/UA compliance, but is not needed for the tag
     * itself to exist.
     * <p>The image is addressed by page index and image index, using the same ordering as
     * {@link #extractAllRawImagesFromPages}.</p>
     * <p>This method only sets or overwrites alternate text; it cannot clear it. The alternate text
     * must be a non-empty string, and there is no companion getter to read it back.</p>
     *
     * @param pageIndex  Zero-based page index of the image. Must be zero or greater.
     * @param imageIndex Zero-based image index within the page. Must be zero or greater.
     * @param altText    Alternate text describing the image. Must be a non-empty string.
     * @return this {@link PdfDocument}, to allow chaining.
     */
    public PdfDocument setImageAltText(int pageIndex, int imageIndex, String altText) {
        if (pageIndex < 0) {
            throw new IllegalArgumentException("Page index must be zero or greater.");
        }
        if (imageIndex < 0) {
            throw new IllegalArgumentException("Image index must be zero or greater.");
        }
        if (altText == null || altText.trim().isEmpty()) {
            throw new IllegalArgumentException("Alt text must be a non-empty string.");
        }
        PdfDocument_Api.setImageAltText(internalPdfDocument, pageIndex, imageIndex, altText);
        return this;
    }

    /**
     * Render HTML to PDF and convert to PDF/UA format with screen reader support.
     * Produces a proper semantic structure tree for accessibility.
     * @param html The HTML string to render
     * @return A {@link PdfDocument} in PDF/UA format
     */
    public static PdfDocument renderHtmlAsPdfUA(String html) {
        return renderHtmlAsPdfUA(html, NaturalLanguages.English);
    }

    /**
     * Render HTML to PDF and convert to PDF/UA format with screen reader support.
     * @param html The HTML string to render
     * @param naturalLanguages Document language for screen readers
     * @return A {@link PdfDocument} in PDF/UA format
     */
    public static PdfDocument renderHtmlAsPdfUA(String html, NaturalLanguages naturalLanguages) {
        return toPdfUAForScreenReaderOrClose(renderHtmlAsPdf(html),
                doc -> PdfDocument_Api.toPdfUAForScreenReader(doc, html, naturalLanguages.getValue()));
    }

    /**
     * Render HTML to PDF and convert to PDF/UA format with screen reader support.
     * @param html The HTML string to render
     * @param naturalLanguages Document language for screen readers
     * @param renderOptions Chrome PDF render options
     * @return A {@link PdfDocument} in PDF/UA format
     */
    public static PdfDocument renderHtmlAsPdfUA(String html, NaturalLanguages naturalLanguages,
                                                ChromePdfRenderOptions renderOptions) {
        return toPdfUAForScreenReaderOrClose(renderHtmlAsPdf(html, renderOptions),
                doc -> PdfDocument_Api.toPdfUAForScreenReader(doc, html, naturalLanguages.getValue()));
    }

    /**
     * Render HTML to PDF and convert to PDF/UA format with screen reader support, tagging the document with any
     * BCP-47 language tag. Use this when the language, or the exact language-region form you need, has no
     * {@link NaturalLanguages} member.
     * <p>Language tags need an IronPdfEngine that supports them; an older engine fails the call with an
     * {@link IllegalStateException} that says so.</p>
     * @param html The HTML string to render
     * @param languageTag BCP-47 language tag written as the catalog /Lang, such as "nb-NO", "pl" or "zh-Hant-TW"
     * @return A {@link PdfDocument} in PDF/UA format
     * @throws IllegalArgumentException when the tag is null, empty or not a well-formed BCP-47 tag
     */
    public static PdfDocument renderHtmlAsPdfUA(String html, String languageTag) {
        // Check the tag before rendering so a bad tag fails fast.
        String tag = LanguageTagValidator.validate(languageTag);
        return toPdfUAForScreenReaderOrClose(renderHtmlAsPdf(html),
                doc -> PdfDocument_Api.toPdfUAForScreenReader(doc, html, tag));
    }

    /**
     * Render HTML to PDF and convert to PDF/UA format with screen reader support, tagging the document with any
     * BCP-47 language tag.
     * <p>Language tags need an IronPdfEngine that supports them; an older engine fails the call with an
     * {@link IllegalStateException} that says so.</p>
     * @param html The HTML string to render
     * @param languageTag BCP-47 language tag written as the catalog /Lang, such as "nb-NO", "pl" or "zh-Hant-TW"
     * @param renderOptions Chrome PDF render options
     * @return A {@link PdfDocument} in PDF/UA format
     * @throws IllegalArgumentException when the tag is null, empty or not a well-formed BCP-47 tag
     */
    public static PdfDocument renderHtmlAsPdfUA(String html, String languageTag,
                                                ChromePdfRenderOptions renderOptions) {
        String tag = LanguageTagValidator.validate(languageTag);
        return toPdfUAForScreenReaderOrClose(renderHtmlAsPdf(html, renderOptions),
                doc -> PdfDocument_Api.toPdfUAForScreenReader(doc, html, tag));
    }

    /**
     * Converts a freshly rendered document for screen readers, closing it if the conversion fails so its
     * engine-side document is not left alive.
     */
    private static PdfDocument toPdfUAForScreenReaderOrClose(PdfDocument pdf,
                                                             java.util.function.Consumer<InternalPdfDocument> convert) {
        try {
            convert.accept(pdf.internalPdfDocument);
        } catch (RuntimeException e) {
            pdf.close();
            throw e;
        }
        return pdf;
    }

    @Override
    public void close() {
        try {
            if (internalPdfDocument != null) {
                internalPdfDocument.close();
            }
        } catch (Exception ignored) {
            
        }
    }
    //endregion

    /**
     * Read all bytes from an {@link InputStream}. Java 8 compatible replacement for {@code InputStream.readAllBytes()}.
     */
    private static byte[] readAllBytes(InputStream inputStream) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[8192];
        int read;
        while ((read = inputStream.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, read);
        }
        return buffer.toByteArray();
    }
}
