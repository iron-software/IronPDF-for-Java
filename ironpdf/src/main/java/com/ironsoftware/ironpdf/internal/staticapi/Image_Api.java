package com.ironsoftware.ironpdf.internal.staticapi;

import com.google.protobuf.ByteString;
import com.ironsoftware.ironpdf.image.ImageBehavior;
import com.ironsoftware.ironpdf.internal.proto.*;
import com.ironsoftware.ironpdf.page.PageInfo;
import com.ironsoftware.ironpdf.render.ChromePdfRenderOptions;
import com.ironsoftware.ironpdf.render.PaperSize;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The type Image api.
 */
public final class Image_Api {

    public static class ImageData {
        byte[] data;
        String fileExtension;

        public ImageData(byte[] data, String fileExtension) {
            this.data = data;
            this.fileExtension = fileExtension;
        }
    }

    /**
     * Converts multiple image files to a PDF document.  Each image creates 1 page which matches the
     * image dimensions. The default PaperSize is A4. You can set it via {@link ChromePdfRenderOptions#setPaperSize(PaperSize)}
     * Note: Imaging.ImageBehavior.CropPage will set PaperSize equal to ImageSize.
     *
     * @param imagesData   The {@link ImageData}
     * @param imageBehavior Describes how image should be placed on the PDF page
     * @param renderOptions Rendering options
     * @return the internal pdf document
     */
    public static InternalPdfDocument imageToPdf(List<ImageData> imagesData,
                                                 ImageBehavior imageBehavior, ChromePdfRenderOptions renderOptions) {
        RpcClient client = Access.ensureConnection();

        ChromeImageFilesToPdfRequestStreamP.InfoP.Builder info = ChromeImageFilesToPdfRequestStreamP.InfoP.newBuilder();
        info.setRenderOptions(
                Render_Converter.toProto((renderOptions != null ? renderOptions : new ChromePdfRenderOptions())));
        info.setImageBehavior(Image_Converter.toProto(imageBehavior));

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<PdfDocumentResultP> resultChunks = new ArrayList<>();

        io.grpc.stub.StreamObserver<ChromeImageFilesToPdfRequestStreamP> requestStream =
                client.GetStub("imageToPdf").chromeImageImageFilesToPdf(
                        new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        ChromeImageFilesToPdfRequestStreamP.Builder infoMsg =
                ChromeImageFilesToPdfRequestStreamP.newBuilder();
        infoMsg.setInfo(info);
        requestStream.onNext(infoMsg.build());

        for (int imageIndex : IntStream.range(0, imagesData.size()).toArray()) {
            ImageData imageData = imagesData.get(imageIndex);
            for (Iterator<byte[]> it = Utils_Util.chunk(imageData.data); it.hasNext(); ) {
                byte[] chunk = it.next();
                ChromeImageFilesToPdfRequestStreamP.Builder msg = ChromeImageFilesToPdfRequestStreamP.newBuilder();
                RawImageChunkWithIndexAndFileTypeP.Builder rawImageFilesChunkWithIndex = RawImageChunkWithIndexAndFileTypeP.newBuilder();
                rawImageFilesChunkWithIndex.setRawImageChunk(ByteString.copyFrom(chunk));
                rawImageFilesChunkWithIndex.setImageIndex(imageIndex);
                rawImageFilesChunkWithIndex.setFileType(imageData.fileExtension);
                msg.setRawImagesFileChunk(rawImageFilesChunkWithIndex);
                requestStream.onNext(msg.build());
            }
        }

        requestStream.onCompleted();

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        return Utils_Util.handlePdfDocumentChunks(resultChunks);
    }

    /**
     * Draw an image multiple times according to the specified parameters; all occurrences of the
     * image will share a single data stream
     *
     * @param internalPdfDocument the internal pdf document
     * @param imageBytes          images to draw
     * @param pageIndexes         Target page indexes
     * @param x                   X coordinate
     * @param y                   Y coordinate
     * @param desiredWidth        Desired widths
     * @param desiredHeight       Desired heights
     */
    public static void drawImage(InternalPdfDocument internalPdfDocument, byte[] imageBytes,
                                 List<Integer> pageIndexes, double x,
                                 double y, double desiredWidth, double desiredHeight) {
        RpcClient client = Access.ensureConnection();

        PdfiumDrawBitmapRequestStreamP.InfoP.Builder info = PdfiumDrawBitmapRequestStreamP.InfoP.newBuilder();
        info.setDocument(internalPdfDocument.remoteDocument);
        info.setX(x);
        info.setY(y);
        info.setDesiredWidth(desiredWidth);
        info.setDesiredHeight(desiredHeight);
        info.addAllPageIndexes(pageIndexes);

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<EmptyResultP> resultChunks = new ArrayList<>();

        io.grpc.stub.StreamObserver<PdfiumDrawBitmapRequestStreamP> requestStream = client.GetStub("drawImage").pdfiumImageDrawBitmap(
                new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        requestStream.onNext(PdfiumDrawBitmapRequestStreamP.newBuilder().setInfo(info).build());

        for (Iterator<byte[]> it = Utils_Util.chunk(imageBytes); it.hasNext(); ) {
            byte[] bytes = it.next();
            PdfiumDrawBitmapRequestStreamP.Builder msg = PdfiumDrawBitmapRequestStreamP.newBuilder();
            msg.setRawImageChunk(ByteString.copyFrom(bytes));
            requestStream.onNext(msg.build());
        }
        requestStream.onCompleted();

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        Utils_Util.handleEmptyResultChunks(resultChunks);
    }

    /**
     * Finds all embedded Images from within the PDF and returns as list of image bytes
     *
     * @param internalPdfDocument the internal pdf document
     * @return the list
     * @throws IOException the io exception
     */
    public static List<byte[]> extractAllImages(InternalPdfDocument internalPdfDocument) throws IOException {
        return extractAllImages(internalPdfDocument, null);
    }

    /**
     * Finds all embedded Images from within the PDF and returns then as image byte[] objects
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         Index of the page.  Note: Page 1 has index 0. Defaults to all pages
     * @return the list
     * @throws IOException the io exception
     */
    public static List<byte[]> extractAllImages(InternalPdfDocument internalPdfDocument,
                                                List<Integer> pageIndexes) throws IOException {
        RpcClient client = Access.ensureConnection();

        PdfiumExtractAllRawImagesRequestP.Builder req = PdfiumExtractAllRawImagesRequestP.newBuilder();
        req.setDocument(internalPdfDocument.remoteDocument);

        if(pageIndexes == null || pageIndexes.isEmpty()){
            pageIndexes = Page_Api.getPagesInfo(internalPdfDocument).stream().map(PageInfo::getPageIndex).collect(Collectors.toList());
        }
        req.addAllPageIndexes(pageIndexes);

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<ImagesResultStreamP> resultChunks = new ArrayList<>();

        client.GetStub("extractAllImages").pdfiumImageExtractAllRawImages(req.build(),
                new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        return Utils_Util.handleImagesResult(resultChunks);
    }

    /**
     * Renders the PDF and exports image Files in convenient formats.  Page Numbers may be specified.
     * 1 image file is created for each page. <p>FileNamePattern should normally contain an asterisk
     * (*) character which will be substituted for the page numbers</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         A list of the specific zero based page number to render as images.
     * @param dpi                 The desired resolution of the output Images.
     * @param imageMaxWidth       The target maximum width(in pixel) of the output images.
     * @return An array of the file paths of the image files created. <p> The DPI will be ignored under Linux and macOS.
     * @throws IOException the io exception
     */
    public static List<byte[]> pdfToImage(InternalPdfDocument internalPdfDocument,
                                          List<Integer> pageIndexes, int dpi, Integer imageMaxWidth) throws IOException {
        return pdfToImage(internalPdfDocument, pageIndexes, dpi, imageMaxWidth, null);
    }

    /**
     * Renders the PDF and exports image Files in convenient formats.  Page Numbers may be specified.
     * 1 image file is created for each page. <p>FileNamePattern should normally contain an asterisk
     * (*) character which will be substituted for the page numbers</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         A list of the specific zero based page number to render as images.
     * @param dpi                 The desired resolution of the output Images.
     * @param imageMaxWidth       The target maximum width(in pixel) of the output images.
     * @param imageMaxHeight      The target maximum height(in pixel) of the output images.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public static List<byte[]> pdfToImage(InternalPdfDocument internalPdfDocument,
                                          List<Integer> pageIndexes, int dpi, Integer imageMaxWidth, Integer imageMaxHeight)
            throws IOException {
        return pdfToImage(internalPdfDocument, pageIndexes, dpi, imageMaxWidth, imageMaxHeight, false);
    }

    /**
     * Renders pages as images.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         the pages. Null or empty for all pages.
     * @param dpi                 the resolution
     * @param imageMaxWidth       the maximum width in pixels, or null
     * @param imageMaxHeight      the maximum height in pixels, or null
     * @param flatten             whether form fields and annotations are flattened first. The document does not change.
     * @return the images
     * @throws IOException the io exception
     */
    public static List<byte[]> pdfToImage(InternalPdfDocument internalPdfDocument, List<Integer> pageIndexes, int dpi,
                                          Integer imageMaxWidth, Integer imageMaxHeight, boolean flatten)
            throws IOException {
        RpcClient client = Access.ensureConnection();

        PdfiumPdfToImagesRequestP.Builder request = PdfiumPdfToImagesRequestP.newBuilder();
        request.setDocument(internalPdfDocument.remoteDocument);
        request.setDpi(dpi);

        if(pageIndexes == null || pageIndexes.isEmpty()){
            pageIndexes = Page_Api.getPagesInfo(internalPdfDocument).stream().map(PageInfo::getPageIndex).collect(Collectors.toList());
        }
        request.addAllPageIndexes(pageIndexes);

        if (imageMaxWidth != null) {
            request.setMaxWidth(imageMaxWidth);
        }

        if (imageMaxHeight != null) {
            request.setMaxHeight(imageMaxHeight);
        }

        if (flatten) {
            request.setFlatten(true);
            // the engine flattens a copy, and needs a password to copy an encrypted document
            String password = Utils_StringHelper.isNullOrEmpty(internalPdfDocument.ownerPassword)
                    ? internalPdfDocument.userPassword : internalPdfDocument.ownerPassword;
            if (!Utils_StringHelper.isNullOrEmpty(password)) {
                request.setPassword(password);
            }
        }

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<ImagesResultStreamP> resultChunks = new ArrayList<>();

        client.GetStub("pdfToImage").pdfiumImagePdfToImages(request.build(),
                new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        return Utils_Util.handleImagesResult(resultChunks);
    }

    /**
     * Renders the PDF and exports image Files in convenient formats.  Page Numbers may be specified.
     * 1 image file is created for each page. <p>FileNamePattern should normally contain an asterisk
     * (*) character which will be substituted for the page numbers</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         A list of the specific zero based page number to render as images.
     * @param dpi                 The desired resolution of the output Images.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public static List<byte[]> pdfToImage(InternalPdfDocument internalPdfDocument,
                                          List<Integer> pageIndexes, int dpi) throws IOException {
        return pdfToImage(internalPdfDocument, pageIndexes, dpi, null, null);
    }

    /**
     * Renders the PDF and exports image Files in convenient formats.  Page Numbers may be specified.
     * 1 image file is created for each page. <p>FileNamePattern should normally contain an asterisk
     * (*) character which will be substituted for the page numbers</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         A list of the specific zero based page number to render as images.
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public static List<byte[]> pdfToImage(InternalPdfDocument internalPdfDocument,
                                          List<Integer> pageIndexes) throws IOException {
        return pdfToImage(internalPdfDocument, pageIndexes, 92, null, null);
    }

    /**
     * Renders the PDF and exports image Files in convenient formats.  Page Numbers may be specified.
     * 1 image file is created for each page. <p>FileNamePattern should normally contain an asterisk
     * (*) character which will be substituted for the page numbers</p>
     *
     * @param internalPdfDocument the internal pdf document
     * @return An array of the file paths of the image files created.
     * @throws IOException the io exception
     */
    public static List<byte[]> pdfToImage(InternalPdfDocument internalPdfDocument) throws IOException {
        return pdfToImage(internalPdfDocument, null, 92, null, null);
    }

    /**
     * Writes an image file.
     *
     * @param image       the image
     * @param fileType    the ImageIO format name, for example png or jpg
     * @param file        the file
     * @param jpegQuality the quality of a JPEG file, from 1 to 100
     * @throws IOException when the file cannot be written, or when ImageIO has no writer for the file type
     */
    public static void writeImage(BufferedImage image, String fileType, File file, int jpegQuality) throws IOException {
        boolean isJpeg = "jpg".equalsIgnoreCase(fileType) || "jpeg".equalsIgnoreCase(fileType);
        if (!isJpeg) {
            if (!ImageIO.write(image, fileType, file)) {
                throw new IOException("Java cannot write an image of the type " + fileType + ": " + file);
            }
            return;
        }
        BufferedImage opaque = image;
        if (image.getColorModel().hasAlpha()) {
            // the JPEG writer does not accept an image with an alpha channel
            opaque = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = opaque.createGraphics();
            graphics.drawImage(image, 0, 0, Color.WHITE, null);
            graphics.dispose();
        }
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        // ImageOutputStream does not make an existing file shorter
        Files.deleteIfExists(file.toPath());
        try (ImageOutputStream output = ImageIO.createImageOutputStream(file)) {
            if (output == null) {
                throw new IOException("The file cannot be written: " + file);
            }
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(jpegQuality / 100f);
            writer.setOutput(output);
            writer.write(null, new IIOImage(opaque, null, null), param);
        } finally {
            writer.dispose();
        }
    }

    public static byte[] toMultiPageTiff(InternalPdfDocument internalPdfDocument,
                                          List<Integer> pageIndexes, int dpi, Integer imageMaxWidth, Integer imageMaxHeight) throws IOException {
        return toMultiPageTiff(internalPdfDocument, pageIndexes, dpi, imageMaxWidth, imageMaxHeight, false);
    }

    /**
     * Renders pages as one TIFF image with several pages.
     *
     * @param internalPdfDocument the internal pdf document
     * @param pageIndexes         the pages. Null or empty for all pages.
     * @param dpi                 the resolution
     * @param imageMaxWidth       the maximum width in pixels, or null
     * @param imageMaxHeight      the maximum height in pixels, or null
     * @param flatten             whether form fields and annotations are flattened first. The document does not change.
     * @return the TIFF image
     * @throws IOException the io exception
     */
    public static byte[] toMultiPageTiff(InternalPdfDocument internalPdfDocument,
                                          List<Integer> pageIndexes, int dpi, Integer imageMaxWidth, Integer imageMaxHeight,
                                          boolean flatten) throws IOException {
        RpcClient client = Access.ensureConnection();

        PdfiumPdfToMultiPageTiffImageRequestP.Builder request = PdfiumPdfToMultiPageTiffImageRequestP.newBuilder();
        request.setDocument(internalPdfDocument.remoteDocument);
        request.setDpi(dpi);

        if(pageIndexes == null || pageIndexes.isEmpty()){
            pageIndexes = Page_Api.getPagesInfo(internalPdfDocument).stream().map(PageInfo::getPageIndex).collect(Collectors.toList());
        }
        request.addAllPageIndexes(pageIndexes);

        if (imageMaxWidth != null) {
            request.setMaxWidth(imageMaxWidth);
        }

        if (imageMaxHeight != null) {
            request.setMaxHeight(imageMaxHeight);
        }

        if (flatten) {
            request.setFlatten(true);
            // the engine flattens a copy, and needs a password to copy an encrypted document
            String password = Utils_StringHelper.isNullOrEmpty(internalPdfDocument.ownerPassword)
                    ? internalPdfDocument.userPassword : internalPdfDocument.ownerPassword;
            if (!Utils_StringHelper.isNullOrEmpty(password)) {
                request.setPassword(password);
            }
        }

        final Utils_ResponseLatch finishLatch = new Utils_ResponseLatch();
        ArrayList<ImageResultStreamP> resultChunks = new ArrayList<>();

        client.GetStub("toMultiPageTiff").pdfiumImagePdfToMultiPageTiffImage(request.build(),
                new Utils_ReceivingCustomStreamObserver<>(finishLatch, resultChunks));

        Utils_Util.waitAndCheck(finishLatch, resultChunks);

        return Utils_Util.handleImageResult(resultChunks);
    }
}
