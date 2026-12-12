package com.bank.mail.shared.security;

import com.bank.mail.shared.config.AppProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Field-level encryption at rest (§16.1): AES-256-GCM for confidential identifiers
 * (customer email/phone) plus a deterministic HMAC "blind index" so encrypted
 * fields can still be matched for equality (thread matching) without decrypting.
 *
 * <p>Key material comes from {@code app.security.field-key} (Base64, 32 bytes) —
 * source it from Vault/KMS in production; the default is a demo key.
 */
@Service
public class CryptoService {

    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;
    private static final String ENC_PREFIX = "enc:v1:";

    private final SecretKeySpec aesKey;
    private final SecretKeySpec macKey;
    private final SecureRandom random = new SecureRandom();

    public CryptoService(AppProperties props) {
        byte[] key = deriveKey(props.getSecurity().getFieldKey());
        this.aesKey = new SecretKeySpec(key, "AES");
        this.macKey = new SecretKeySpec(sha256("bidx|" + props.getSecurity().getFieldKey()), "HmacSHA256");
    }

    /** Encrypt; returns {@code enc:v1:<base64(iv|ciphertext)>}. Null/blank pass through. */
    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty() || plaintext.startsWith(ENC_PREFIX)) {
            return plaintext;
        }
        try {
            byte[] iv = new byte[IV_LEN];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return ENC_PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("Field encryption failed", e);
        }
    }

    /** Decrypt values written by {@link #encrypt}; legacy plaintext is returned as-is. */
    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(ENC_PREFIX)) {
            return stored;   // legacy plaintext (pre-encryption rows)
        }
        try {
            byte[] blob = Base64.getDecoder().decode(stored.substring(ENC_PREFIX.length()));
            byte[] iv = Arrays.copyOfRange(blob, 0, IV_LEN);
            byte[] ct = Arrays.copyOfRange(blob, IV_LEN, blob.length);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Field decryption failed", e);
        }
    }

    /** Deterministic HMAC blind index for equality search over an encrypted field. */
    public String blindIndex(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(macKey);
            byte[] h = mac.doFinal(plaintext.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(h);
        } catch (Exception e) {
            throw new IllegalStateException("Blind index failed", e);
        }
    }

    private byte[] deriveKey(String configured) {
        try {
            byte[] raw = Base64.getDecoder().decode(configured);
            if (raw.length == 32) {
                return raw;
            }
        } catch (IllegalArgumentException ignored) {
            // not base64 — derive by hashing below
        }
        return sha256(configured);   // stretch any passphrase to 32 bytes
    }

    private byte[] sha256(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
