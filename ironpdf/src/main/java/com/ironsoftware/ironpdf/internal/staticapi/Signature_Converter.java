package com.ironsoftware.ironpdf.internal.staticapi;


import com.ironsoftware.ironpdf.internal.proto.PdfiumPdfSignatureP;
import com.ironsoftware.ironpdf.signature.Signature;
import com.ironsoftware.ironpdf.signature.SignaturePermissions;
import com.ironsoftware.ironpdf.signature.VerifiedSignature;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

final class Signature_Converter {
    static List<VerifiedSignature> fromProto(
            com.ironsoftware.ironpdf.internal.proto.PdfiumGetVerifySignatureResultP input) {
        return input.getVerifiedSignatures().getVerifiedSignaturesList().stream().map(vs ->
                new VerifiedSignature(vs.getSignatureName(), vs.getSigningContact(),
                        vs.getSigningReason(), vs.getSigningLocation(), Instant.ofEpochSecond(vs.getSigningDate().getSeconds(),
                        vs.getSigningDate().getNanos()), vs.getIsValid(), vs.getFilter())).collect(Collectors.toList());
    }

    static com.ironsoftware.ironpdf.internal.proto.PdfiumSignaturePermissionsP toProto(SignaturePermissions input) {
        com.ironsoftware.ironpdf.internal.proto.PdfiumSignaturePermissionsP.Builder tempVar = com.ironsoftware.ironpdf.internal.proto.PdfiumSignaturePermissionsP.newBuilder();
        tempVar.setEnumValue(input.getValue());
        return tempVar.build();
    }

    static com.ironsoftware.ironpdf.internal.proto.PdfiumPdfSignatureP toProto(Signature input, Instant signingInstant) {
        PdfiumPdfSignatureP.Builder proto = PdfiumPdfSignatureP.newBuilder();
        proto.setIndex(input.getInternalIndex());
        if(input.getPassword() != null){
            proto.setPassword(input.getPassword());
        }
        if(input.getTimeStampUrl() != null){
            proto.setTimestampUrl(input.getTimeStampUrl());
        }
        // The engine rebuilds the signature at save time and calls the timestamp server again, so it needs
        // the credentials here as well as in the sign request.
        String[] credentials = timeStampCredentials(input);
        if (credentials != null) {
            proto.setTimestampUsername(credentials[0]);
            proto.setTimestampPassword(credentials[1]);
        }
        // Carry the digest choices and signing instant so the engine's save-path rebuild honours
        // them, since getBytes reconstructs the signature server-side from this descriptor.
        proto.setSignatureHashAlgorithm(input.getSignatureHashAlgorithm().getValue());
        proto.setTimestampHashAlgorithm(input.getTimestampHashAlgorithm().getValue());
        // The instant was resolved and recorded on the document when the placeholder was reserved,
        // so the save request names the same moment the sign request wrote into /M.
        if (signingInstant != null) {
            proto.setSignatureDate(com.google.protobuf.Timestamp.newBuilder()
                    .setSeconds(signingInstant.getEpochSecond())
                    .setNanos(signingInstant.getNano()));
        }
        return proto.build();
    }

    /**
     * The timestamp server credentials to send, as {user name, password}, or {@code null} when none are sent.
     * One rule for the sign and the save requests, the same as the .NET client: a blank user name sends nothing
     * (the timestamp client ignores a password without one), and a missing password is sent as empty.
     */
    static String[] timeStampCredentials(Signature signature) {
        String username = signature.getTimeStampUsername();
        if (username == null || username.trim().isEmpty()) {
            return null;
        }
        String password = signature.getTimeStampPassword();
        return new String[]{username, password == null ? "" : password};
    }

    private static final Set<String> insecureTimeStampUrlsWarned = ConcurrentHashMap.newKeySet();

    /**
     * Logs one warning per URL when timestamp server credentials go to a URL that is not https, because the
     * password then travels in clear text.
     *
     * @return true when this call logged the warning
     */
    static boolean warnIfTimeStampCredentialsInsecure(String timeStampUrl) {
        String url = timeStampUrl == null ? "" : timeStampUrl.trim().toLowerCase(Locale.ROOT);
        // With no URL the engine calls no timestamp server, so nothing travels in clear text.
        if (url.isEmpty() || url.startsWith("https://") || !insecureTimeStampUrlsWarned.add(url)) {
            return false;
        }
        org.slf4j.LoggerFactory.getLogger(Signature_Converter.class).warn(
                "The timestamp server credentials are sent over a non-HTTPS URL, so the password travels in clear text.");
        return true;
    }
}
