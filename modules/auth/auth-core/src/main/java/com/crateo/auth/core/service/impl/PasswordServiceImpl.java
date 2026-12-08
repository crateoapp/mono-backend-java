package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.PasswordConstants.DETAIL_SIGN_IN_BUSY;
import static com.crateo.auth.core.constant.PasswordConstants.FIELD_ENCODER;
import static com.crateo.auth.core.constant.PasswordConstants.FIELD_PASSWORD;
import static com.crateo.auth.core.constant.PasswordConstants.FIELD_PASSWORD_HASH;
import static com.crateo.auth.core.constant.PasswordConstants.FIELD_PROPERTIES;
import static com.crateo.auth.core.constant.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.PasswordConstants.MSG_NO_HASH;
import static com.crateo.auth.core.constant.PasswordConstants.USE_CPU_COUNT;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.service.PasswordService;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Hashes and checks passwords with Argon2id ({@code AuthConfiguration.passwordEncoder}). Each hash takes
 * {@code crateo.auth.password.memory-kib} of memory, so only {@code max-concurrent} run at once (one per CPU core by
 * default, as Keycloak does); a caller that can't get a slot within {@code max-wait} gets {@code AUTH_SIGN_IN_BUSY}
 * instead of piling up memory.
 *
 * <p>{@code matchDummy} lets a sign-in for an unknown email spend the same time as one with a wrong password, so the
 * response time never reveals whether an account exists.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code PasswordService}. The
 * {@code Guards} checks remain for direct calls that bypass the proxy.
 */
@Service
public class PasswordServiceImpl implements PasswordService {

    private static final Logger log = LoggerFactory.getLogger(PasswordServiceImpl.class);

    private final PasswordEncoder encoder;
    private final Semaphore slots;
    private final Duration maxWait;
    private final String dummyHash;

    /**
     * Creates the hasher and computes the dummy hash used for unknown emails.
     *
     * @param encoder    the Argon2id encoder
     * @param properties the auth settings
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public PasswordServiceImpl(@NotNull PasswordEncoder encoder, @NotNull AuthProperties properties) {
        Guards.requireNonNull(encoder, FIELD_ENCODER);
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        AuthProperties.Password settings = properties.password();
        int concurrency = concurrency(settings.maxConcurrent());
        this.encoder = encoder;
        this.slots = new Semaphore(concurrency, true);
        this.maxWait = settings.maxWait();
        this.dummyHash = encode(encoder, Ids.newId().toString());
        log.info("Password hashing: Argon2id with {} KiB, {} iterations, {} at a time", settings.memoryKib(),
                settings.iterations(), concurrency);
    }

    @Override
    public String hash(String password) {
        requireValidPassword(password);
        return withSlot(() -> encode(encoder, password));
    }

    @Override
    public boolean matches(String password,
                           String passwordHash) {
        requireValidPassword(password);
        Guards.requireNotBlank(passwordHash, FIELD_PASSWORD_HASH);
        return withSlot(() -> encoder.matches(password, passwordHash));
    }

    @Override
    public void matchDummy(String password) {
        requireValidPassword(password);
        withSlot(() -> encoder.matches(password, dummyHash));
    }

    /**
     * Checks {@code password} is not blank and at most {@code MAX_PASSWORD_LENGTH} characters, so one call can't make
     * the server hash megabytes.
     *
     * @param password the password
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when it is blank or too long
     */
    private static void requireValidPassword(String password) {
        Guards.requireNotBlank(password, FIELD_PASSWORD);
        Guards.requireMaxLength(password, MAX_PASSWORD_LENGTH, FIELD_PASSWORD);
    }

    /**
     * Returns how many hashes may run at once.
     *
     * @param maxConcurrent the setting; {@code USE_CPU_COUNT} means one per CPU core
     * @return the number of slots
     */
    private static int concurrency(int maxConcurrent) {
        return maxConcurrent == USE_CPU_COUNT ? Runtime.getRuntime().availableProcessors() : maxConcurrent;
    }

    /**
     * Hashes {@code password}; Spring Security only returns null for a null input, which never reaches here.
     *
     * @param encoder  the encoder
     * @param password the password
     * @return the hash
     * @throws IllegalStateException when the encoder returns no hash
     */
    private static String encode(PasswordEncoder encoder, String password) {
        return Optional.ofNullable(encoder.encode(password)).orElseThrow(() -> new IllegalStateException(MSG_NO_HASH));
    }

    /**
     * Runs {@code work} while holding a hashing slot.
     *
     * @param work the hashing work
     * @param <T>  the result type
     * @return the work's result
     * @throws CrateoException with {@code AUTH_SIGN_IN_BUSY} when no slot frees up within {@code maxWait}
     */
    private <T> T withSlot(Supplier<T> work) {
        acquireSlot();
        try {
            return work.get();
        } finally {
            slots.release();
        }
    }

    /**
     * Waits up to {@code maxWait} for a hashing slot.
     *
     * @throws CrateoException with {@code AUTH_SIGN_IN_BUSY} when none frees up in time, or the wait is interrupted
     */
    private void acquireSlot() {
        try {
            if (!slots.tryAcquire(maxWait.toNanos(), TimeUnit.NANOSECONDS)) {
                log.warn("Refused a password check: every hashing slot stayed busy for {}", maxWait);
                throw new CrateoException(AuthErrorCode.SIGN_IN_BUSY, DETAIL_SIGN_IN_BUSY);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CrateoException(AuthErrorCode.SIGN_IN_BUSY, DETAIL_SIGN_IN_BUSY, e);
        }
    }
}
