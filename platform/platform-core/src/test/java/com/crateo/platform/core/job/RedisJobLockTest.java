package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.JOB_LOCK_RELEASED;
import static com.crateo.platform.core.job.TestJob.TTL;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * Tests {@code RedisJobLock} against a mocked Redis client: argument checks, how Redis's answers become a token or a
 * release result, and that Redis failures reach the caller. {@code RedisJobLockIntegrationTest} covers a real Redis.
 */
class RedisJobLockTest {

    private static final String KEY = "crateo:platform:job:TEST_JOB";
    private static final String TOKEN = "token";
    private static final String BLANK = "   ";
    private static final String REDIS_DOWN = "Redis is down";
    private static final long NOT_RELEASED = 0L;

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final RedisJobLock lock = new RedisJobLock(redis);

    /**
     * Verifies the constructor rejects a {@code null} client.
     */
    @Test
    void constructorRejectsNullRedis() {
        expectValidationFailure(() -> new RedisJobLock(null));
    }

    /**
     * Verifies {@code tryAcquire} rejects a blank key and a {@code null} TTL.
     */
    @Test
    void tryAcquireRejectsInvalidArguments() {
        expectValidationFailure(() -> lock.tryAcquire(BLANK, TTL));
        expectValidationFailure(() -> lock.tryAcquire(KEY, null));
    }

    /**
     * Verifies {@code release} rejects a blank key or token.
     */
    @Test
    void releaseRejectsInvalidArguments() {
        expectValidationFailure(() -> lock.release(BLANK, TOKEN));
        expectValidationFailure(() -> lock.release(KEY, BLANK));
    }

    /**
     * Verifies a set key gives a fresh token for each holder.
     */
    @Test
    void tryAcquireReturnsTokenWhenKeyWasSet() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(true);

        String first = lock.tryAcquire(KEY, TTL).orElseThrow();
        String second = lock.tryAcquire(KEY, TTL).orElseThrow();

        assertThat(first).isNotBlank().isNotEqualTo(second);
    }

    /**
     * Verifies a key Redis did not set, or no answer at all, gives no token.
     */
    @Test
    void tryAcquireReturnsEmptyWhenKeyWasNotSet() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(false, null);

        assertThat(lock.tryAcquire(KEY, TTL)).isEmpty();
        assertThat(lock.tryAcquire(KEY, TTL)).isEmpty();
    }

    /**
     * Verifies a Redis failure on acquire reaches the caller, which decides whether to retry.
     */
    @Test
    void tryAcquirePropagatesRedisFailure() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq(KEY), anyString(), eq(TTL)))
                .thenThrow(new RedisConnectionFailureException(REDIS_DOWN));

        assertThatThrownBy(() -> lock.tryAcquire(KEY, TTL)).isInstanceOf(RedisConnectionFailureException.class);
    }

    /**
     * Verifies {@code release} is {@code true} only when the script deleted the key.
     */
    @Test
    void releaseReportsWhetherScriptDeletedKey() {
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), eq(TOKEN)))
                .thenReturn(JOB_LOCK_RELEASED, NOT_RELEASED, null);

        assertThat(lock.release(KEY, TOKEN)).isTrue();
        assertThat(lock.release(KEY, TOKEN)).isFalse();
        assertThat(lock.release(KEY, TOKEN)).isFalse();
    }

    /**
     * Verifies {@code release} runs the script on the lock's key with the holder's token.
     */
    @Test
    void releasePassesKeyAndToken() {
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), eq(List.of(KEY)), eq(TOKEN)))
                .thenReturn(JOB_LOCK_RELEASED);

        assertThat(lock.release(KEY, TOKEN)).isTrue();
    }
}
