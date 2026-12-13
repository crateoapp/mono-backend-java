package com.crateo.auth.core.service.impl.password;

import static com.crateo.auth.core.AuthTestFixtures.PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.auth.core.constant.password.PasswordConstants.DETAIL_SIGN_IN_BUSY;
import static com.crateo.auth.core.constant.password.PasswordConstants.MSG_NO_HASH;
import static com.crateo.auth.core.constant.password.PasswordConstants.USE_CPU_COUNT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.platform.contracts.error.CrateoException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Unit tests for {@code PasswordEncoderServiceImpl} with a stand-in encoder, so no real Argon2 work runs: hashing and
 * checking through a slot, the dummy check, a missing hash, and the refusals when no slot frees up.
 */
class PasswordEncoderServiceImplTest {

    private static final int MEMORY_KIB = 7168;
    private static final int ITERATIONS = 5;
    private static final int PARALLELISM = 1;
    private static final int ONE_SLOT = 1;
    private static final Duration SHORT_WAIT = Duration.ofMillis(50);
    private static final Duration LONG_WAIT = Duration.ofSeconds(5);
    private static final String ENCODED = "{argon2}encoded";
    private static final long TEST_TIMEOUT_SECONDS = 5;

    private final PasswordEncoder encoder = mock(PasswordEncoder.class);

    /**
     * Verifies {@code hash} returns the encoder's hash.
     */
    @Test
    void hashReturnsEncodersHash() {
        when(encoder.encode(anyString())).thenReturn(ENCODED);

        assertThat(service(ONE_SLOT, LONG_WAIT).hash(PASSWORD)).isEqualTo(ENCODED);
    }

    /**
     * Verifies {@code matches} passes the encoder's answer through.
     */
    @Test
    void matchesUsesEncoder() {
        when(encoder.encode(anyString())).thenReturn(ENCODED);
        when(encoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);

        assertThat(service(ONE_SLOT, LONG_WAIT).matches(PASSWORD, PASSWORD_HASH)).isTrue();
    }

    /**
     * Verifies {@code matchDummy} checks the password against the dummy hash computed at startup.
     */
    @Test
    void matchDummyChecksAgainstDummyHash() {
        when(encoder.encode(anyString())).thenReturn(ENCODED);

        service(ONE_SLOT, LONG_WAIT).matchDummy(PASSWORD);

        verify(encoder).matches(PASSWORD, ENCODED);
    }

    /**
     * Verifies {@code USE_CPU_COUNT} gives one slot per core, so hashing still works.
     */
    @Test
    void cpuCountConcurrencyHashes() {
        when(encoder.encode(anyString())).thenReturn(ENCODED);

        assertThat(service(USE_CPU_COUNT, LONG_WAIT).hash(PASSWORD)).isEqualTo(ENCODED);
    }

    /**
     * Verifies an encoder that returns no hash fails with {@code MSG_NO_HASH}, already when the dummy hash is made.
     */
    @Test
    void missingHashFails() {
        when(encoder.encode(any())).thenReturn(null);

        assertThatNullPointerException().isThrownBy(() -> service(ONE_SLOT, LONG_WAIT)).withMessage(MSG_NO_HASH);
    }

    /**
     * Verifies a check that can't get a slot within {@code maxWait} is refused with {@code AUTH_SIGN_IN_BUSY}.
     *
     * @throws Exception when the background check fails
     */
    @Test
    void busySlotsRefuseCheck() throws Exception {
        when(encoder.encode(anyString())).thenReturn(ENCODED);
        CountDownLatch holding = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(encoder.matches(PASSWORD, PASSWORD_HASH)).thenAnswer(invocation -> {
            holding.countDown();
            return release.await(TEST_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        });
        PasswordEncoderServiceImpl passwordEncoderService = service(ONE_SLOT, SHORT_WAIT);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<Boolean> holder = executor.submit(() -> passwordEncoderService.matches(PASSWORD, PASSWORD_HASH));
            assertThat(holding.await(TEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

            assertCrateoFailure(() -> passwordEncoderService.hash(PASSWORD), AuthErrorCode.SIGN_IN_BUSY,
                    DETAIL_SIGN_IN_BUSY);

            release.countDown();
            assertThat(holder.get(TEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        }
    }

    /**
     * Verifies an interrupted wait is refused with {@code AUTH_SIGN_IN_BUSY}, keeps the interruption as the cause
     * and restores the thread's interrupt flag.
     */
    @Test
    void interruptedWaitRefusesCheck() {
        when(encoder.encode(anyString())).thenReturn(ENCODED);
        PasswordEncoderServiceImpl passwordEncoderService = service(ONE_SLOT, LONG_WAIT);

        Thread.currentThread().interrupt();
        CrateoException refused = assertCrateoFailure(() -> passwordEncoderService.hash(PASSWORD),
                AuthErrorCode.SIGN_IN_BUSY, DETAIL_SIGN_IN_BUSY);

        assertThat(Thread.interrupted()).isTrue();
        assertThat(refused).hasCauseInstanceOf(InterruptedException.class);
    }

    /**
     * Returns the service with {@code maxConcurrent} slots and {@code maxWait}.
     *
     * @param maxConcurrent the slot setting
     * @param maxWait       how long a check waits for a slot
     * @return the service
     */
    private PasswordEncoderServiceImpl service(int maxConcurrent, Duration maxWait) {
        AuthProperties.Password password =
                new AuthProperties.Password(MEMORY_KIB, ITERATIONS, PARALLELISM, maxConcurrent, maxWait);
        return new PasswordEncoderServiceImpl(encoder, properties(password));
    }
}
