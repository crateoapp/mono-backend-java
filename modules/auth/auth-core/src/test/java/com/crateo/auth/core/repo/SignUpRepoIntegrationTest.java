package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.signup.SignUpConstants.FIRST_ATTEMPT;
import static com.crateo.auth.core.constant.signup.SignUpConstants.OPEN_STATUSES;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.SignUp;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

/**
 * Runs {@code SignUpRepo}'s queries against the real auth schema: which sign-ups are due, the claim and the
 * conditional updates a run makes, each refused once another run has moved the sign-up on, and the cleanup delete of
 * old completed sign-ups.
 */
@Tag(INTEGRATION)
class SignUpRepoIntegrationTest {

    private static final int ONE_ROW = 1;
    private static final int SECOND_ATTEMPT = FIRST_ATTEMPT + 1;
    private static final int LARGE_BATCH = 10;
    private static final Duration LEASE = Duration.ofMinutes(2);
    private static final Duration RETRY_DELAY = Duration.ofMinutes(5);
    private static final Duration STEP = Duration.ofSeconds(1);
    private static final Duration RETENTION = Duration.ofDays(30);
    private static final String EMAIL_FORMAT = "owner-%s@example.com";
    private static final String PARAM_ID = "id";
    private static final String PARAM_AT = "at";
    private static final String PARAM_STATUS = "status";
    private static final String SET_NEXT_ATTEMPT_AT = """
            UPDATE
                SignUp s
            SET
                s.nextAttemptAt = :at
            WHERE
                s.id = :id
        """;
    private static final String SET_STATUS = """
            UPDATE
                SignUp s
            SET
                s.status = :status
            WHERE
                s.id = :id
        """;

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final SignUpRepo signUpRepo = moduleDatabase.repository(SignUpRepo.class);

    /**
     * Empties the auth tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies {@code findDueIds} returns only open sign-ups that are due, oldest first, up to the limit.
     */
    @Test
    void findDueIdsReturnsOpenDueOldestFirst() {
        UUID newest = signUpDueAt(NOW);
        UUID oldest = signUpDueAt(NOW.minus(STEP.multipliedBy(2)));
        UUID middle = signUpDueAt(NOW.minus(STEP));
        signUpDueAt(NOW.plus(STEP));
        setStatus(signUpDueAt(NOW.minus(STEP)), SignUpStatus.COMPLETED);
        setStatus(signUpDueAt(NOW.minus(STEP)), SignUpStatus.FAILED);

        List<UUID> all = moduleDatabase.inTransaction(() ->
                signUpRepo.findDueIds(OPEN_STATUSES, NOW, Limit.of(LARGE_BATCH)));
        List<UUID> first = moduleDatabase.inTransaction(() ->
                signUpRepo.findDueIds(OPEN_STATUSES, NOW, Limit.of(ONE_ROW)));

        assertThat(all).containsExactly(oldest, middle, newest);
        assertThat(first).containsExactly(oldest);
    }

    /**
     * Verifies a due sign-up is claimed once: the attempt is counted and it is held until the lease ends, so a second
     * claim before then changes nothing.
     */
    @Test
    void claimHoldsSignUpUntilLeaseEnds() {
        UUID id = signUpDueAt(NOW);

        int claimed = claim(id, NOW);
        int again = claim(id, NOW.plus(STEP));

        assertThat(claimed).isEqualTo(ONE_ROW);
        assertThat(again).isEqualTo(NO_ROWS_CHANGED);
        SignUp signUp = read(id);
        assertThat(signUp.getAttempts()).isEqualTo(FIRST_ATTEMPT);
        assertThat(signUp.getNextAttemptAt()).isEqualTo(NOW.plus(LEASE));
        assertThat(signUp.getUpdatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a sign-up whose lease ran out (its run stopped) is claimed again, as the next attempt.
     */
    @Test
    void claimRetakesExpiredLease() {
        UUID id = signUpDueAt(NOW);
        claim(id, NOW);
        Instant afterLease = NOW.plus(LEASE);

        assertThat(claim(id, afterLease)).isEqualTo(ONE_ROW);
        assertThat(read(id).getAttempts()).isEqualTo(SECOND_ATTEMPT);
    }

    /**
     * Verifies a sign-up that is not yet due, or no longer open, is not claimed.
     */
    @Test
    void claimSkipsNotDueAndClosed() {
        UUID notDue = signUpDueAt(NOW.plus(STEP));
        UUID completed = signUpDueAt(NOW);
        setStatus(completed, SignUpStatus.COMPLETED);

        assertThat(claim(notDue, NOW)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(claim(completed, NOW)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(read(notDue).getAttempts()).isZero();
    }

    /**
     * Verifies {@code advance} moves the sign-up only from the expected status and on the run's attempt.
     */
    @Test
    void advanceIsConditionalOnStatusAndAttempt() {
        UUID id = signUpDueAt(NOW);
        claim(id, NOW);
        Instant later = NOW.plus(STEP);

        int wrongFrom = advance(id, SignUpStatus.BUSINESS_CREATED, SignUpStatus.LOCATION_CREATED, FIRST_ATTEMPT, later);
        int wrongAttempt = advance(id, SignUpStatus.USER_CREATED, SignUpStatus.BUSINESS_CREATED, SECOND_ATTEMPT, later);
        int moved = advance(id, SignUpStatus.USER_CREATED, SignUpStatus.BUSINESS_CREATED, FIRST_ATTEMPT, later);

        assertThat(wrongFrom).isEqualTo(NO_ROWS_CHANGED);
        assertThat(wrongAttempt).isEqualTo(NO_ROWS_CHANGED);
        assertThat(moved).isEqualTo(ONE_ROW);
        SignUp signUp = read(id);
        assertThat(signUp.getStatus()).isEqualTo(SignUpStatus.BUSINESS_CREATED);
        assertThat(signUp.getUpdatedAt()).isEqualTo(later);
    }

    /**
     * Verifies {@code markRetry} makes the sign-up due at the given time on the run's attempt, and changes nothing on
     * another attempt.
     */
    @Test
    void markRetryIsConditionalOnAttempt() {
        UUID id = signUpDueAt(NOW);
        claim(id, NOW);
        Instant nextAttemptAt = NOW.plus(RETRY_DELAY);

        int stale = moduleDatabase.inTransaction(() ->
                signUpRepo.markRetry(id, NOW, SECOND_ATTEMPT, OPEN_STATUSES, nextAttemptAt));
        int marked = moduleDatabase.inTransaction(() ->
                signUpRepo.markRetry(id, NOW, FIRST_ATTEMPT, OPEN_STATUSES, nextAttemptAt));

        assertThat(stale).isEqualTo(NO_ROWS_CHANGED);
        assertThat(marked).isEqualTo(ONE_ROW);
        SignUp signUp = read(id);
        assertThat(signUp.getNextAttemptAt()).isEqualTo(nextAttemptAt);
        assertThat(signUp.getStatus()).isEqualTo(SignUpStatus.USER_CREATED);
    }

    /**
     * Verifies {@code markFailed} closes the sign-up on the run's attempt, after which it is neither due nor claimed.
     */
    @Test
    void markFailedClosesSignUp() {
        UUID id = signUpDueAt(NOW);
        claim(id, NOW);
        Instant afterLease = NOW.plus(LEASE);

        int stale = moduleDatabase.inTransaction(() ->
                signUpRepo.markFailed(id, NOW, SignUpStatus.FAILED.name(), SECOND_ATTEMPT, OPEN_STATUSES));
        int marked = moduleDatabase.inTransaction(() ->
                signUpRepo.markFailed(id, NOW, SignUpStatus.FAILED.name(), FIRST_ATTEMPT, OPEN_STATUSES));

        assertThat(stale).isEqualTo(NO_ROWS_CHANGED);
        assertThat(marked).isEqualTo(ONE_ROW);
        assertThat(read(id).getStatus()).isEqualTo(SignUpStatus.FAILED);
        assertThat(claim(id, afterLease)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(moduleDatabase.inTransaction(() -> signUpRepo.findDueIds(OPEN_STATUSES, afterLease,
                Limit.of(ONE_ROW)))).isEmpty();
    }

    /**
     * Verifies {@code existsOpenByUserId} is true only for a user whose sign-up is still open: not once it is
     * completed or failed, and not for a user with no sign-up.
     */
    @Test
    void existsOpenByUserIdMatchesOnlyOpenSignUp() {
        UUID open = read(signUpDueAt(NOW)).getUserId();
        UUID completedSignUp = signUpDueAt(NOW);
        setStatus(completedSignUp, SignUpStatus.COMPLETED);
        UUID failedSignUp = signUpDueAt(NOW);
        setStatus(failedSignUp, SignUpStatus.FAILED);
        UUID completed = read(completedSignUp).getUserId();
        UUID failed = read(failedSignUp).getUserId();

        assertThat(existsOpen(open)).isTrue();
        assertThat(existsOpen(completed)).isFalse();
        assertThat(existsOpen(failed)).isFalse();
        assertThat(existsOpen(Ids.newId())).isFalse();
    }

    /**
     * Verifies {@code deleteCompletedBefore} deletes only {@code COMPLETED} sign-ups aged past the cut-off, and keeps a
     * completed one at the cut-off itself, plus old {@code FAILED} and open ones.
     */
    @Test
    void deleteCompletedBeforeDeletesOnlyOldCompleted() {
        Instant cutoff = NOW.minus(RETENTION);
        UUID oldCompleted = signUpDueAt(cutoff.minus(STEP));
        setStatus(oldCompleted, SignUpStatus.COMPLETED);
        UUID atCutoff = signUpDueAt(cutoff);
        setStatus(atCutoff, SignUpStatus.COMPLETED);
        UUID oldFailed = signUpDueAt(cutoff.minus(STEP));
        setStatus(oldFailed, SignUpStatus.FAILED);
        UUID oldOpen = signUpDueAt(cutoff.minus(STEP));

        int deleted = deleteCompletedBefore(LARGE_BATCH, cutoff);

        assertThat(deleted).isEqualTo(ONE_ROW);
        assertThat(exists(oldCompleted)).isFalse();
        assertThat(exists(atCutoff)).isTrue();
        assertThat(exists(oldFailed)).isTrue();
        assertThat(exists(oldOpen)).isTrue();
    }

    /**
     * Verifies {@code deleteCompletedBefore} deletes at most {@code limit} rows, oldest first, so a batch that falls
     * short tells the job the task is done.
     */
    @Test
    void deleteCompletedBeforeDeletesOldestFirstUpToLimit() {
        Instant cutoff = NOW.minus(RETENTION);
        UUID newer = signUpDueAt(cutoff.minus(STEP));
        setStatus(newer, SignUpStatus.COMPLETED);
        UUID oldest = signUpDueAt(cutoff.minus(STEP.multipliedBy(2)));
        setStatus(oldest, SignUpStatus.COMPLETED);

        int first = deleteCompletedBefore(ONE_ROW, cutoff);

        assertThat(first).isEqualTo(ONE_ROW);
        assertThat(exists(oldest)).isFalse();
        assertThat(exists(newer)).isTrue();
        assertThat(deleteCompletedBefore(LARGE_BATCH, cutoff)).isEqualTo(ONE_ROW);
        assertThat(deleteCompletedBefore(LARGE_BATCH, cutoff)).isEqualTo(NO_ROWS_CHANGED);
    }

    /**
     * Deletes up to {@code limit} {@code COMPLETED} sign-ups aged before {@code cutoff}.
     *
     * @param limit  the most rows to delete
     * @param cutoff the age cut-off
     * @return the rows deleted
     */
    private int deleteCompletedBefore(int limit, Instant cutoff) {
        return moduleDatabase.inTransaction(() ->
                signUpRepo.deleteCompletedBefore(limit, cutoff, SignUpStatus.COMPLETED.name()));
    }

    /**
     * Checks whether sign-up {@code id} is still stored.
     *
     * @param id the sign-up
     * @return {@code true} when the row exists
     */
    private boolean exists(UUID id) {
        return moduleDatabase.inTransaction(() -> signUpRepo.existsById(id));
    }

    /**
     * Checks whether user {@code userId} has an open sign-up.
     *
     * @param userId the user
     * @return {@code true} when the user's sign-up is open
     */
    private boolean existsOpen(UUID userId) {
        return moduleDatabase.inTransaction(() -> signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES));
    }

    /**
     * Writes a user and its sign-up, then makes the sign-up due at {@code dueAt}.
     *
     * @param dueAt when the sign-up is due
     * @return the sign-up's ID
     */
    private UUID signUpDueAt(Instant dueAt) {
        UUID userId = Ids.newId();
        UUID signUpId = Ids.newId();
        moduleDatabase.persist(new AppUser(userId, NOW, identity(String.format(EMAIL_FORMAT, userId)), PASSWORD_HASH));
        moduleDatabase.persist(new SignUp(signUpId, NOW, userId, Ids.newId(), BUSINESS_NAME));
        moduleDatabase.execute(SET_NEXT_ATTEMPT_AT, Map.of(PARAM_ID, signUpId, PARAM_AT, dueAt));
        return signUpId;
    }

    /**
     * Sets sign-up {@code id}'s status, for a row another run already closed.
     *
     * @param id     the sign-up
     * @param status the status to set
     */
    private void setStatus(UUID id, SignUpStatus status) {
        moduleDatabase.execute(SET_STATUS, Map.of(PARAM_ID, id, PARAM_STATUS, status.name()));
    }

    /**
     * Claims sign-up {@code id} at {@code now} for {@code LEASE}.
     *
     * @param id  the sign-up
     * @param now the claim time
     * @return the rows changed
     */
    private int claim(UUID id, Instant now) {
        return moduleDatabase.inTransaction(() -> signUpRepo.claim(id, now, now.plus(LEASE), OPEN_STATUSES));
    }

    /**
     * Moves sign-up {@code id} from {@code from} to {@code to} on {@code attempt} at {@code now}.
     *
     * @param id      the sign-up
     * @param from    the expected status
     * @param to      the new status
     * @param attempt the run's attempt
     * @param now     the update time
     * @return the rows changed
     */
    private int advance(UUID id, SignUpStatus from, SignUpStatus to, int attempt, Instant now) {
        return moduleDatabase.inTransaction(() -> signUpRepo.advance(id, to.name(), now, from.name(), attempt));
    }

    /**
     * Reads sign-up {@code id} as stored.
     *
     * @param id the sign-up
     * @return the sign-up
     */
    private SignUp read(UUID id) {
        return moduleDatabase.inTransaction(() -> signUpRepo.findById(id).orElseThrow());
    }
}
