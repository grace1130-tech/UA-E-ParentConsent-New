package edu.ua.parentconsent.util;

import edu.ua.parentconsent.config.AppProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts and decrypts sensitive parent consent fields and signature payloads
 * using AES-256-GCM with a unique random 12-byte IV per encryption call.
 */
@Component
public class AesGcmEncryptionUtil {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int KEY_LENGTH_BYTES = 32; // 256 bits
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final AppProperties appProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AesGcmEncryptionUtil(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String encrypt(String plainText) {
        if (plainText == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, resolveSecretKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            ByteBuffer combined = ByteBuffer.allocate(iv.length + cipherBytes.length);
            combined.put(iv);
            combined.put(cipherBytes);
            return Base64.getEncoder().encodeToString(combined.array());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to encrypt sensitive data", ex);
        }
    }

    public String decrypt(String encryptedPayload) {
        if (encryptedPayload == null) {
            return null;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedPayload);
            if (decoded.length <= IV_LENGTH_BYTES) {
                throw new IllegalArgumentException("Encrypted payload is malformed");
            }
            ByteBuffer buffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[IV_LENGTH_BYTES];
            buffer.get(iv);
            byte[] cipherBytes = new byte[buffer.remaining()];
            buffer.get(cipherBytes);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, resolveSecretKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to decrypt sensitive data", ex);
        }
    }

    private SecretKey resolveSecretKey() {
        String encodedKey = appProperties.getCrypto().getAesKey();
        if (encodedKey == null || encodedKey.isBlank()) {
            throw new IllegalStateException("AES_ENCRYPTION_KEY environment variable is not configured");
        }
        byte[] keyBytes = Base64.getDecoder().decode(encodedKey.trim());
        if (keyBytes.length != KEY_LENGTH_BYTES) {
            throw new IllegalStateException("AES_ENCRYPTION_KEY must decode to exactly 32 bytes (256 bits)");
        }
        return new SecretKeySpec(keyBytes, "AES");
    }
}
