package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.PasswordConstants.DETAIL_SIGN_IN_BUSY;
import static com.crateo.auth.core.constant.PasswordConstants.MSG_NO_HASH;
import static com.crateo.auth.core.constant.PasswordConstants.USE_CPU_COUNT;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.service.PasswordEncoderService;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.time.Duration;
import java.util.Objects;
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
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code PasswordEncoderService}; its
 * {@code @Size} on {@code password} keeps one call from making the server hash megabytes.
 */
@Service
public class PasswordEncoderServiceImpl implements PasswordEncoderService {

    private static final Logger log = LoggerFactory.getLogger(PasswordEncoderServiceImpl.class);

    private final PasswordEncoder encoder;
    private final Semaphore slots;
    private final Duration maxWait;
    private final String dummyHash;

    /**
     * Creates the hasher and computes the dummy hash used for unknown emails.
     *
     * @param encoder    the Argon2id encoder
     * @param properties the auth settings
     */
    public PasswordEncoderServiceImpl(PasswordEncoder encoder, AuthProperties properties) {
        AuthProperties.Password settings = properties.password();
        int concurrency = concurrency(settings.maxConcurrent());
        this.encoder = encoder;
        this.slots = new Semaphore(concurrency, true);
        this.maxWait = settings.maxWait();
        this.dummyHash = encode(Ids.newId().toString());
        log.info("Password hashing: Argon2id with {} KiB, {} iterations, {} at a time", settings.memoryKib(),
                settings.iterations(), concurrency);
    }

    @Override
    public String hash(String password) {
        return withSlot(() -> encode(password));
    }

    @Override
    public boolean matches(String password, String passwordHash) {
        return withSlot(() -> encoder.matches(password, passwordHash));
    }

    @Override
    public void matchDummy(String password) {
        withSlot(() -> encoder.matches(password, dummyHash));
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
     * @param password the password
     * @return the hash
     * @throws NullPointerException when the encoder returns no hash
     */
    private String encode(String password) {
        return Objects.requireNonNull(encoder.encode(password), MSG_NO_HASH);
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
