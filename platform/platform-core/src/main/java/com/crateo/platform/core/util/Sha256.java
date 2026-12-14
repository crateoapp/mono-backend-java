package com.crateo.platform.core.util;

import static com.crateo.platform.contracts.Constants.SHA_256;
import static com.crateo.platform.core.CoreConstants.MSG_NO_DIGEST;

import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * SHA-256 of text or bytes, for values that are already high-entropy (refresh tokens, verification tokens), only need
 * to be pseudonymous for a short time (rate-limit keys), or fingerprint content (stored files). Never for passwords:
 * AuthModule's {@code PasswordEncoderService} hashes those.
 */
public final class Sha256 {

    /**
     * Not instantiable.
     */
    private Sha256() {
    }

    /**
     * Returns the SHA-256 digest of {@code text}'s UTF-8 bytes.
     *
     * @param text the input
     * @return the 32-byte digest
     * @throws IllegalStateException when the JVM has no SHA-256, which every Java platform must provide
     */
    public static byte[] digest(@NotNull String text) {
        return digest(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Same as {@code digest(String)}, but of {@code bytes} as they are, e.g. a stored file's content.
     *
     * @param bytes the input
     * @return the 32-byte digest
     * @throws IllegalStateException when the JVM has no SHA-256
     */
    public static byte[] digest(@NotNull byte[] bytes) {
        return newDigest().digest(bytes);
    }

    /**
     * Returns the SHA-256 digest of {@code text}'s UTF-8 bytes as lower-case hex.
     *
     * @param text the input
     * @return the 64-character hex digest
     * @throws IllegalStateException when the JVM has no SHA-256
     */
    public static String hex(@NotNull String text) {
        return HexFormat.of().formatHex(digest(text));
    }

    /**
     * Returns a new SHA-256 digest; a {@code MessageDigest} is not thread-safe, so each call gets its own.
     *
     * @return the digest
     * @throws IllegalStateException when the JVM has no SHA-256
     */
    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance(SHA_256);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(String.format(MSG_NO_DIGEST, SHA_256), e);
        }
    }
}
