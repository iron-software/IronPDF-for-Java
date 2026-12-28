package com.ironsoftware.ironpdf.internal.staticapi;


import com.ironsoftware.ironpdf.edit.PageSelection;
import com.ironsoftware.ironpdf.internal.proto.EmptyResultP;
import com.ironsoftware.ironpdf.page.PageInfo;
import com.ironsoftware.ironpdf.signature.Signature;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The type Internal pdf document. For users, please use {@link com.ironsoftware.ironpdf.PdfDocument} instead.
 */
public final class InternalPdfDocument implements AutoCloseable , Printable {

    /**
     * The Remote document.
     */
    final com.ironsoftware.ironpdf.internal.proto.PdfDocumentP remoteDocument;
    /**
     * The Temp pages info.
     */
//todo to optimize some code we may use this more often
    List<PageInfo> tempPagesInfo = Collections.emptyList();
    private boolean disposed = false;

    // Each applied signature paired with the signing instant resolved when its placeholder was
    // reserved. One list (not two parallel ones) so the signature and its instant cannot drift out of
    // alignment; the instant is kept here rather than on the caller-owned Signature so that reusing one
    // Signature instance across documents cannot overwrite an earlier document's instant.
    private final List<AppliedSignature> appliedSignatures = new ArrayList<>();

    /**
     * Records a signature and the signing instant resolved for it, together, so they stay aligned.
     */
    public void addAppliedSignature(Signature signature, Instant signingInstant) {
        appliedSignatures.add(new AppliedSignature(signature, signingInstant));
    }

    /**
     * Clears all recorded applied signatures (used when signatures are removed from the document).
     */
    public void clearAppliedSignatures() {
        appliedSignatures.clear();
    }

    List<AppliedSignature> getAppliedSignatures() {
        return appliedSignatures;
    }

    /**
     * Whether a new signature has already been applied to this document. Saving does not clear it,
     * so this also reports true after a save; only removing signatures resets it.
     *
     * @return true if a signature has been applied to this document
     */
    public boolean hasAppliedSignature() {
        return !appliedSignatures.isEmpty();
    }

    public String userPassword = "";
    public String ownerPassword = "";

    // Locally cached encryption settings. The engine's GetPdfSecuritySettings does not echo the
    // cipher back (nor the passwords, which is why those are cached above), so getCurrentSecurityOptions
    // reports these last-applied values instead of the proto default.
    public com.ironsoftware.ironpdf.security.PdfEncryptionType encryptionType =
            com.ironsoftware.ironpdf.security.PdfEncryptionType.RC4_128;
    public Boolean encryptMetadata = Boolean.TRUE;

    /**
     * Instantiates a new Internal pdf document.
     *
     * @param remoteDocument the remote document
     */
    InternalPdfDocument(com.ironsoftware.ironpdf.internal.proto.PdfDocumentP remoteDocument) {
        this.remoteDocument = remoteDocument;
    }

    @Override
    protected void finalize() {
        this.close();
    }

    @Override
    public synchronized void close() {
        if (this.disposed) {
            return;
        }
        disposed = true;
        try {
            RpcClient client = Access.clientForDispose();
            if (client == null) {
                return;
            }

            EmptyResultP res = client.GetBlockingStub("close").pdfiumDispose(remoteDocument);

            Utils_Util.handleEmptyResult(res);
        } catch (Exception ignored) {

        }
    }

    @Override
    public int print(Graphics graphics, PageFormat pageFormat, int pageIndex)
            throws PrinterException {
        try {
            if (pageIndex >= tempPagesInfo.size()) {
                return Printable.NO_SUCH_PAGE;
            }
            Graphics2D graphics2D = (Graphics2D) graphics;

            byte[] bytes = Image_Api.pdfToImage(this, Collections.singletonList(pageIndex), 300).get(0);

            ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(bytes);

            BufferedImage image = ImageIO.read(byteArrayInputStream);

            graphics2D.translate((int) pageFormat.getImageableX(), (int) pageFormat.getImageableY());
            graphics2D.drawImage(image, 0, 0, (int) pageFormat.getPaper().getWidth(),
                    (int) pageFormat.getPaper().getHeight(), null);

            return PAGE_EXISTS;
        } catch (IOException e) {
            throw new PrinterException(e.getMessage());
        }
    }

    /**
     * Gets page list.
     * @param pageSelection PageSelection
     * @return the page list
     */
    public List<Integer> getPageList(PageSelection pageSelection) {
        List<PageInfo> pageInfos =  Page_Api.getPagesInfo(this);

        if(pageSelection.pagesList.isEmpty()){
            //default to all pages
            return pageInfos.stream().map(PageInfo::getPageIndex).collect(Collectors.toList());
        }

        return pageSelection.pagesList.stream().map(i->{
            if(i == -1){
                return pageInfos.size() - 1;
            }
            return i;
        }).collect(Collectors.toList());
    }

    public List<PageInfo> getPageInfoList(PageSelection pageSelection) {
        List<PageInfo> pageInfos =  Page_Api.getPagesInfo(this);

        if(pageSelection.pagesList.isEmpty()){
            //default to all pages
            return pageInfos;
        }

        return pageSelection.pagesList.stream().map(i->{
            if(i == -1){
                return pageInfos.get(pageInfos.size() - 1);
            }
            return pageInfos.get(i);
        }).collect(Collectors.toList());
    }
}
