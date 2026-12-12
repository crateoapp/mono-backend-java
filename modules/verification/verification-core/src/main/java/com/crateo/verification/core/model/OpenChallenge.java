package com.crateo.verification.core.model;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/**
 * A challenge that can still be used: not used, not replaced, not expired. Built by the query of
 * {@code VerificationChallengeRepo.findOpen}.
 *
 * @param id        the challenge, for the conditional update that uses it
 * @param subjectId who the challenge is for: a user, or an invite
 * @param expiresAt when the challenge stops working
 */
public record OpenChallenge(@NotNull UUID id, @NotNull UUID subjectId, @NotNull Instant expiresAt) {
}
