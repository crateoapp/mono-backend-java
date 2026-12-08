package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.FIELD_LOCK_KEY;
import static com.crateo.platform.core.job.JobConstants.FIELD_LOCK_TOKEN;
import static com.crateo.platform.core.job.JobConstants.FIELD_LOCK_TTL;
import static com.crateo.platform.core.job.JobConstants.FIELD_REDIS;
import static com.crateo.platform.core.job.JobConstants.JOB_LOCK_RELEASED;
import static com.crateo.platform.core.job.JobConstants.RELEASE_JOB_LOCK_SCRIPT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * A lock in Redis that one app instance at a time holds, used by {@code CronJobRegistry} so a job runs on one
 * instance. Taken with {@code SET key token NX PX ttl}: Redis sets the key only when it is absent, and deletes it when
 * the TTL ends, so a crashed holder never leaves it stuck. Each holder gets its own random token, and release deletes
 * the key only while it still holds that token, so a run whose lock expired never frees the next holder's lock.
 *
 * <p>Redis failures are not caught here: they surface as {@code DataAccessException}, and the caller decides whether to
 * retry. Its methods are called directly, not through a proxy, so the {@code Guards} checks enforce the constraints.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code StringRedisTemplate} through an
 * accessor and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
public class RedisJobLock {

    private static final RedisScript<Long> RELEASE = RedisScript.of(RELEASE_JOB_LOCK_SCRIPT, Long.class);

    private final StringRedisTemplate redis;

    /**
     * Creates the lock on {@code redis}.
     *
     * @param redis the Redis client
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code redis} is null
     */
    public RedisJobLock(@NotNull StringRedisTemplate redis) {
        Guards.requireNonNull(redis, FIELD_REDIS);
        this.redis = redis;
    }

    /**
     * Takes the lock {@code key} for {@code ttl} if no one holds it, without waiting.
     *
     * @param key the lock's Redis key
     * @param ttl how long the lock lives unless released first
     * @return this holder's token, needed to release the lock, or empty when someone else holds it
     * @throws CrateoException                             with {@code COMMON_VALIDATION_FAILED} when {@code key} is
     *                                                     blank or {@code ttl} is null
     * @throws org.springframework.dao.DataAccessException when Redis fails
     */
    public Optional<String> tryAcquire(@NotBlank String key, @NotNull Duration ttl) {
        Guards.requireNotBlank(key, FIELD_LOCK_KEY);
        Guards.requireNonNull(ttl, FIELD_LOCK_TTL);
        String token = UUID.randomUUID().toString();
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, token, ttl))
                ? Optional.of(token)
                : Optional.empty();
    }

    /**
     * Releases the lock {@code key} if it still holds {@code token}; does nothing when it expired or someone else
     * took it since.
     *
     * @param key   the lock's Redis key
     * @param token the token {@code tryAcquire} returned
     * @return {@code true} when the lock was released, {@code false} when it no longer held {@code token}
     * @throws CrateoException                             with {@code COMMON_VALIDATION_FAILED} when {@code key} or
     *                                                     {@code token} is blank
     * @throws org.springframework.dao.DataAccessException when Redis fails
     */
    public boolean release(@NotBlank String key, @NotBlank String token) {
        Guards.requireNotBlank(key, FIELD_LOCK_KEY);
        Guards.requireNotBlank(token, FIELD_LOCK_TOKEN);
        return Long.valueOf(JOB_LOCK_RELEASED).equals(redis.execute(RELEASE, List.of(key), token));
    }
}
