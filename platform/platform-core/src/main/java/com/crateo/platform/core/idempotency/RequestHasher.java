package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_REQUEST;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.MSG_NO_DIGEST;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.SHA_256;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fingerprints a command's request, so a repeated idempotency key can be checked against the request it was first
 * used with. The request is written as JSON with map entries sorted by key, so equal requests always give equal
 * hashes, then hashed with SHA-256.
 *
 * <p>One shared bean. It is final and has no {@code @Validated}, so its constraints are documentation and the
 * {@code Guards} checks enforce them.
 *
 * <p>A class, not a record: it is a service, and a record would expose its mapper and algorithm through accessors
 * and give it meaningless {@code equals} and {@code toString}.
 */
@Component
public final class RequestHasher {

    private final JsonMapper canonicalMapper;
    private final String algorithm;

    /**
     * Creates a SHA-256 hasher on a copy of {@code jsonMapper} that sorts map entries by key. The constructor Spring
     * uses ({@code @Autowired}), since the class has a second one for tests.
     *
     * @param jsonMapper the application's mapper, whose modules and settings the copy keeps
     */
    @Autowired
    public RequestHasher(JsonMapper jsonMapper) {
        this(jsonMapper, SHA_256);
    }

    /**
     * Creates a hasher with {@code algorithm}; tests use it to reach the missing-algorithm failure.
     *
     * @param jsonMapper the application's mapper
     * @param algorithm  the {@code MessageDigest} algorithm
     */
    RequestHasher(JsonMapper jsonMapper, String algorithm) {
        this.canonicalMapper = jsonMapper.rebuild().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
        this.algorithm = algorithm;
    }

    /**
     * Returns the hash of {@code request}'s canonical JSON.
     *
     * @param request the command's request
     * @return the hash, 32 bytes for SHA-256
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code request} is null
     * @throws IllegalStateException when the algorithm is not available, keeping the cause
     */
    public byte[] hash(@NotNull Object request) {
        Guards.requireNonNull(request, FIELD_REQUEST);
        return newDigest().digest(canonicalMapper.writeValueAsBytes(request));
    }

    /**
     * Returns a new digest; {@code MessageDigest} is not thread-safe, so each hash gets its own.
     *
     * @return the digest
     * @throws IllegalStateException when the algorithm is not available, keeping the cause
     */
    private MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(String.format(MSG_NO_DIGEST, algorithm), e);
        }
    }
}
