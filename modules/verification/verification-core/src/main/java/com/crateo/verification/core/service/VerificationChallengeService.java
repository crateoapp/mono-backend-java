package com.crateo.verification.core.service;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.CheckChallengeResult;
import com.crateo.verification.api.dto.result.StartChallengeResult;
import com.crateo.verification.core.model.ChallengeIssue;
import com.crateo.verification.core.model.ChallengeUse;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Stores and checks verification challenges, each in its own {@code @VerificationTransactional} transaction. A token
 * is looked up by its SHA-256 along the unique {@code token_hash} index; the plain token never reaches the database.
 * {@code verification_challenge} is a system table, so callers run every call inside {@code TenantContext}'s system
 * scope, entered before the transaction starts; idempotency records are then kept under the system tenant.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface VerificationChallengeService {

    /**
     * Stores {@code issue}'s challenge once per key, closing the subject's open challenges for its purpose and expiring
     * it after that purpose's {@code crateo.verification.*.ttl}. A repeat returns the first result, whose
     * {@code challengeId} then differs from the one passed in.
     *
     * @param issue the challenge, its token hash and its idempotent request
     * @return the stored challenge: this call's, or the first call's on a repeat
     * @throws ConstraintViolationException when {@code issue} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when no {@code TenantContext} scope is active
     */
    StartChallengeResult issueChallenge(@NotNull @Valid ChallengeIssue issue);

    /**
     * Uses {@code use}'s token once for its purpose, with a conditional update so of two concurrent calls only one
     * succeeds. When {@code runIdempotently}, a repeat with the same key returns the first result; otherwise a used
     * token is refused every time.
     *
     * @param use the token, its purpose and, when idempotent, its request
     * @return the user or invite the token was issued for
     * @throws ConstraintViolationException when {@code use} is null or invalid
     * @throws CrateoException              with {@code VERIFICATION_TOKEN_INVALID} when the token is unknown, expired,
     *                                      already used or replaced; with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when
     *                                      the key was already used for a different command
     * @throws IllegalStateException        when no {@code TenantContext} scope is active
     */
    UUID useChallenge(@NotNull @Valid ChallengeUse use);

    /**
     * Tells whether {@code query.token()} would be accepted now for {@code query.purpose()}, in a read-only
     * transaction that changes nothing.
     *
     * @param query the token and the purpose it must have been issued for
     * @return valid with its subject and expiry, or not valid for any reason
     * @throws ConstraintViolationException when {@code query} is null or invalid
     */
    CheckChallengeResult check(@NotNull @Valid TokenCheckQuery query);
}
