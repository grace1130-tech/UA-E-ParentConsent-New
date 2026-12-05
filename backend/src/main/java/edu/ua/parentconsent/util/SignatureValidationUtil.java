package edu.ua.parentconsent.util;

import edu.ua.parentconsent.exception.ApiException;
import org.springframework.http.HttpStatus;

import java.util.Base64;

/**
 * Validates base64-encoded PNG/JPEG electronic signature data URLs.
 */
public final class SignatureValidationUtil {

    private static final int MAX_SIGNATURE_BYTES = 512 * 1024;

    private SignatureValidationUtil() {
    }

    public static String validateSignatureDataUrl(String signatureDataUrl) {
        if (signatureDataUrl == null || signatureDataUrl.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature image is required.");
        }
        String trimmed = signatureDataUrl.trim();
        String base64Part;
        if (trimmed.startsWith("data:image/png;base64,")) {
            base64Part = trimmed.substring("data:image/png;base64,".length());
        } else if (trimmed.startsWith("data:image/jpeg;base64,")) {
            base64Part = trimmed.substring("data:image/jpeg;base64,".length());
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature must be a valid PNG or JPEG image.");
        }

        try {
            byte[] decoded = Base64.getDecoder().decode(base64Part);
            if (decoded.length < 32) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature cannot be empty.");
            }
            if (decoded.length > MAX_SIGNATURE_BYTES) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature image exceeds the 512 KB size limit.");
            }
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature data is malformed.");
        }

        return trimmed;
    }

    public static byte[] decodeSignatureImageBytes(String signatureDataUrl) {
        if (signatureDataUrl == null || signatureDataUrl.isBlank()) {
            return null;
        }
        int commaIdx = signatureDataUrl.indexOf(',');
        if (commaIdx < 0 || commaIdx + 1 >= signatureDataUrl.length()) {
            return null;
        }
        try {
            return Base64.getDecoder().decode(signatureDataUrl.substring(commaIdx + 1).trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
