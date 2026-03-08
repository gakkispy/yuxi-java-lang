package com.yuxi.systemservice.service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

/**
 * Encryption service for sensitive configuration values (e.g., API keys).
 * Uses AES-256-CBC. If no encryption key is configured, values are stored as plaintext.
 * Encrypted values are prefixed with "ENC:" so they can be identified at read time.
 */
@Service
@Slf4j
public class EncryptionService {

    private static final String ALGORITHM = "AES/CBC/PKCS5Padding";
    static final String ENCRYPTED_PREFIX = "ENC:";

    @Value("${yuxi.encryption.key:}")
    private String encryptionKeyBase;

    private SecretKeySpec getSecretKey() {
        if (encryptionKeyBase == null || encryptionKeyBase.isBlank()) {
            return null;
        }
        // Pad/truncate to 32 bytes for AES-256
        byte[] keyBytes = new byte[32];
        byte[] rawKey = encryptionKeyBase.getBytes(StandardCharsets.UTF_8);
        System.arraycopy(rawKey, 0, keyBytes, 0, Math.min(rawKey.length, keyBytes.length));
        return new SecretKeySpec(keyBytes, "AES");
    }

    /**
     * Encrypts a plaintext value. Returns the original value if no key is configured
     * or the value is already encrypted.
     */
    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return plaintext;
        }
        if (plaintext.startsWith(ENCRYPTED_PREFIX)) {
            return plaintext; // already encrypted
        }
        SecretKeySpec key = getSecretKey();
        if (key == null) {
            return plaintext; // no key configured, store as-is
        }
        try {
            byte[] iv = new byte[16];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new IvParameterSpec(iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            // Combine IV + ciphertext then Base64-encode
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            log.warn("Encryption failed, storing as plaintext: {}", e.getMessage());
            return plaintext;
        }
    }

    /**
     * Decrypts a value encrypted by {@link #encrypt}. Returns the original value
     * if it is not prefixed with "ENC:" or decryption fails.
     */
    public String decrypt(String ciphertext) {
        if (ciphertext == null || !ciphertext.startsWith(ENCRYPTED_PREFIX)) {
            return ciphertext;
        }
        SecretKeySpec key = getSecretKey();
        if (key == null) {
            return ciphertext;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(ciphertext.substring(ENCRYPTED_PREFIX.length()));
            byte[] iv = new byte[16];
            byte[] encrypted = new byte[combined.length - 16];
            System.arraycopy(combined, 0, iv, 0, 16);
            System.arraycopy(combined, 16, encrypted, 0, encrypted.length);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("Decryption failed, returning ciphertext as-is: {}", e.getMessage());
            return ciphertext;
        }
    }

    /**
     * Returns true if the given value looks like an encrypted string.
     */
    public boolean isEncrypted(String value) {
        return value != null && value.startsWith(ENCRYPTED_PREFIX);
    }
}
