package com.crateo.auth.core.repo;

import static com.crateo.auth.core.constant.TokenConstants.PARAM_CUTOFF;
import static com.crateo.auth.core.constant.TokenConstants.PARAM_FAMILY_ID;
import static com.crateo.auth.core.constant.TokenConstants.PARAM_LIMIT;
import static com.crateo.auth.core.constant.TokenConstants.PARAM_NOW;
import static com.crateo.auth.core.constant.TokenConstants.QUERY_REVOKE_FAMILY;
import static com.crateo.auth.core.constant.TokenConstants.SQL_DELETE_EXPIRED_REFRESH_TOKENS;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code RefreshToken} rows in {@code crateo_auth}.
 */
public interface RefreshTokenRepo extends JpaRepository<RefreshToken, UUID> {

    /**
     * Finds the token with {@code tokenHash} and locks its row ({@code SELECT ... FOR UPDATE}) until the caller's
     * transaction ends, so two requests with the same token are handled one after the other. Uses the
     * {@code ux_refresh_token_hash} index.
     *
     * @param tokenHash the token's SHA-256
     * @return the token, or empty when none matches
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(byte[] tokenHash);

    /**
     * Revokes every token of a family still in force, along the {@code ix_refresh_token_family} index. Runs in the
     * caller's transaction.
     *
     * @param familyId the family
     * @param now      the revocation time
     * @return the number of tokens revoked
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(QUERY_REVOKE_FAMILY)
    int revokeFamily(@Param(PARAM_FAMILY_ID) UUID familyId, @Param(PARAM_NOW) Instant now);

    /**
     * Deletes up to {@code limit} tokens that expired before {@code cutoff}, oldest first, in its own short
     * transaction. An expired token can never be used, so nothing is lost.
     *
     * @param cutoff the expiry before which tokens are deleted
     * @param limit  the most rows to delete
     * @return the number of rows deleted
     */
    @AuthTransactional
    @Modifying
    @Query(value = SQL_DELETE_EXPIRED_REFRESH_TOKENS, nativeQuery = true)
    int deleteExpired(@Param(PARAM_CUTOFF) Instant cutoff, @Param(PARAM_LIMIT) int limit);
}
