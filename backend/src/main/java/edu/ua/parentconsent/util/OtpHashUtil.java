package edu.ua.parentconsent.util;

import edu.ua.parentconsent.config.AppProperties;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates 6-digit OTPs using SecureRandom and hashes/verifies them
 * using HMAC-SHA256 with a server-side pepper.
 */
@Component
public class OtpHashUtil {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private final SecureRandom secureRandom = new SecureRandom();
    private final AppProperties appProperties;

    public OtpHashUtil(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String generateSixDigitOtp() {
        int code = secureRandom.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    public String hashOtp(String email, VerificationPurpose purpose, String otp) {
        String pepper = appProperties.getOtp().getPepper();
        if (pepper == null || pepper.isBlank()) {
            throw new IllegalStateException("OTP_HASH_PEPPER environment variable is not configured");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            String payload = email.trim().toLowerCase() + ":" + purpose.name() + ":" + otp.trim();
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to hash verification code", ex);
        }
    }

    public boolean matches(String email, VerificationPurpose purpose, String candidateOtp, String expectedHash) {
        String candidateHash = hashOtp(email, purpose, candidateOtp);
        return MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8)
        );
    }
}
