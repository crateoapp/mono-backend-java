package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.JOB_LOCK_RELEASED;
import static com.crateo.platform.core.job.JobConstants.RELEASE_JOB_LOCK_SCRIPT;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * A lock in Redis that one app instance at a time holds, used by {@code CronJobRegistry} so a job runs on one
 * instance. Taken with {@code SET key token NX PX ttl}: Redis sets the key only when it is absent, and deletes it when
 * the TTL ends, so a crashed holder never leaves it stuck. Each holder gets its own random token, and release deletes
 * the key only while it still holds that token, so a run whose lock expired never frees the next holder's lock.
 *
 * <p>Redis failures are not caught here: they surface as {@code DataAccessException}, and the caller decides whether to
 * retry. {@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final
 * class.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code StringRedisTemplate} through an
 * accessor and give it meaningless {@code equals} and {@code toString}.
 */
@Component
@Validated
public class RedisJobLock {

    private static final RedisScript<Long> RELEASE = RedisScript.of(RELEASE_JOB_LOCK_SCRIPT, Long.class);

    private final StringRedisTemplate redis;

    /**
     * Creates the lock on {@code redis}.
     *
     * @param redis the Redis client
     */
    public RedisJobLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * Takes the lock {@code key} for {@code ttl} if no one holds it, without waiting.
     *
     * @param key the lock's Redis key
     * @param ttl how long the lock lives unless released first
     * @return this holder's token, needed to release the lock, or empty when someone else holds it
     * @throws ConstraintViolationException                when {@code key} is blank or {@code ttl} is null
     * @throws org.springframework.dao.DataAccessException when Redis fails
     */
    public Optional<String> tryAcquire(@NotBlank String key, @NotNull Duration ttl) {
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
     * @throws ConstraintViolationException                when {@code key} or {@code token} is blank
     * @throws org.springframework.dao.DataAccessException when Redis fails
     */
    public boolean release(@NotBlank String key, @NotBlank String token) {
        return Long.valueOf(JOB_LOCK_RELEASED).equals(redis.execute(RELEASE, List.of(key), token));
    }
}
