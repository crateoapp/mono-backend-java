package com.crateo.notification.core.repo;

import static com.crateo.notification.core.NotificationTestFixtures.NOW;
import static com.crateo.notification.core.NotificationTestFixtures.PARAMS;
import static com.crateo.notification.core.NotificationTestFixtures.PROPERTIES;
import static com.crateo.notification.core.NotificationTestFixtures.RECIPIENT;
import static com.crateo.notification.core.NotificationTestFixtures.TEMPLATE;
import static com.crateo.notification.core.constant.EmailConstants.DUE_STATUSES;
import static com.crateo.notification.core.constant.EmailConstants.FIRST_ATTEMPT;
import static com.crateo.notification.core.constant.EmailConstants.MAX_LAST_ERROR_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.notification.core.entity.EmailDelivery;
import com.crateo.notification.core.enums.EmailDeliveryStatus;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs {@code EmailDeliveryRepo} against the real notification schema; starting the database also validates the
 * {@code EmailDelivery} mapping against changeSet {@code notification-001-create-email-delivery}. Covers the due
 * lookup, the claim and its lease, and the completion updates fenced by status and attempt.
 */
@Tag(INTEGRATION)
class EmailDeliveryRepoIntegrationTest {

    private static final int ONE_ROW = 1;
    private static final int SECOND_ATTEMPT = 2;
    private static final int ROOMY_LIMIT = 10;
    private static final int ONE = 1;
    private static final Duration MINUTE = Duration.ofMinutes(1);
    private static final Duration TWO_MINUTES = Duration.ofMinutes(2);
    /** Long enough ago that a claim made then has a lease that ran out before {@code TWO_MINUTES} ago. */
    private static final Duration LONG_AGO = Duration.ofMinutes(10);
    private static final String ERROR = "org.springframework.mail.MailSendException: mail server unavailable";
    private static final String LONG_ERROR_CHARACTER = "e";
    private static final TypeReference<Map<String, String>> PARAMS_TYPE = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final Duration lease = PROPERTIES.email().lease();
    private final ModuleDatabase moduleDatabase = NotificationDatabase.get();
    private final EmailDeliveryRepo emailDeliveryRepo = moduleDatabase.repository(EmailDeliveryRepo.class);

    /**
     * Empties {@code email_delivery}, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies a new delivery reads back with every column intact, its parameters as the same JSON object.
     */
    @Test
    void saveRoundTrips() {
        UUID id = queued(NOW);

        EmailDelivery found = read(id);

        assertThat(found.getTemplate()).isEqualTo(TEMPLATE);
        assertThat(found.getRecipient()).isEqualTo(RECIPIENT);
        assertThat(jsonMapper.readValue(found.getParams(), PARAMS_TYPE)).isEqualTo(PARAMS);
        assertThat(found.getStatus()).isEqualTo(EmailDeliveryStatus.PENDING);
        assertThat(found.getAttempts()).isZero();
        assertThat(found.getNextAttemptAt()).isEqualTo(NOW);
        assertThat(found.getLastError()).isNull();
        assertThat(found.getSentAt()).isNull();
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getUpdatedAt()).isEqualTo(NOW);
        assertThat(found.isNew()).isFalse();
    }

    /**
     * Verifies {@code findDueIds} returns the due {@code PENDING} and lease-expired {@code SENDING} emails, oldest
     * first by {@code next_attempt_at}, up to the limit, and never one that is not yet due, sent or failed. The
     * expired lease was claimed {@code LONG_AGO}, so it has been due since then plus the lease, before the others.
     */
    @Test
    void findDueIdsReturnsDueOldestFirst() {
        UUID expiredLease = queued(NOW.minus(LONG_AGO));
        UUID older = queued(NOW.minus(TWO_MINUTES));
        UUID newer = queued(NOW.minus(MINUTE));
        queued(NOW.plus(MINUTE));
        UUID sent = queued(NOW.minus(MINUTE));
        UUID failed = queued(NOW.minus(MINUTE));
        claim(expiredLease, NOW.minus(LONG_AGO));
        claim(sent, NOW);
        moduleDatabase.inTransaction(() -> emailDeliveryRepo.markSent(sent, NOW, EmailDeliveryStatus.SENT.name(),
                FIRST_ATTEMPT, EmailDeliveryStatus.SENDING.name()));
        claim(failed, NOW);
        moduleDatabase.inTransaction(() -> emailDeliveryRepo.markFailed(failed, NOW,
                EmailDeliveryStatus.FAILED.name(), FIRST_ATTEMPT, EmailDeliveryStatus.SENDING.name(), ERROR));

        List<UUID> due = moduleDatabase.inTransaction(() ->
                emailDeliveryRepo.findDueIds(DUE_STATUSES, NOW, Limit.of(ROOMY_LIMIT)));
        List<UUID> first = moduleDatabase.inTransaction(() ->
                emailDeliveryRepo.findDueIds(DUE_STATUSES, NOW, Limit.of(ONE)));

        assertThat(due).containsExactly(expiredLease, older, newer);
        assertThat(first).containsExactly(expiredLease);
    }

    /**
     * Verifies the claim takes a due email once: it becomes {@code SENDING} on attempt 1, held until the lease runs
     * out, and a second claim before then changes nothing.
     */
    @Test
    void claimTakesADueEmailOnce() {
        UUID id = queued(NOW);

        int claimed = claim(id, NOW);
        int again = claim(id, NOW);

        assertThat(claimed).isEqualTo(ONE_ROW);
        assertThat(again).isEqualTo(NO_ROWS_CHANGED);
        EmailDelivery found = read(id);
        assertThat(found.getStatus()).isEqualTo(EmailDeliveryStatus.SENDING);
        assertThat(found.getAttempts()).isEqualTo(FIRST_ATTEMPT);
        assertThat(found.getNextAttemptAt()).isEqualTo(NOW.plus(lease));
        assertThat(found.getUpdatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a claim whose lease ran out, e.g. of a sender that stopped mid-send, can be taken again, as the next
     * attempt.
     */
    @Test
    void claimRetakesAnExpiredLease() {
        UUID id = queued(NOW);
        claim(id, NOW);
        Instant leaseOver = NOW.plus(lease);

        int claimed = claim(id, leaseOver);

        assertThat(claimed).isEqualTo(ONE_ROW);
        assertThat(read(id).getAttempts()).isEqualTo(SECOND_ATTEMPT);
    }

    /**
     * Verifies an email not yet due cannot be claimed.
     */
    @Test
    void claimSkipsAnEmailNotYetDue() {
        UUID id = queued(NOW.plus(MINUTE));

        assertThat(claim(id, NOW)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(read(id).getStatus()).isEqualTo(EmailDeliveryStatus.PENDING);
    }

    /**
     * Verifies {@code markSent} records the send and clears the parameters, which may hold a secret.
     */
    @Test
    void markSentClearsParams() {
        UUID id = queued(NOW);
        claim(id, NOW);

        int changed = moduleDatabase.inTransaction(() -> emailDeliveryRepo.markSent(id, NOW,
                EmailDeliveryStatus.SENT.name(), FIRST_ATTEMPT, EmailDeliveryStatus.SENDING.name()));

        assertThat(changed).isEqualTo(ONE_ROW);
        EmailDelivery found = read(id);
        assertThat(found.getStatus()).isEqualTo(EmailDeliveryStatus.SENT);
        assertThat(found.getParams()).isNull();
        assertThat(found.getLastError()).isNull();
        assertThat(found.getSentAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a completion update for an older attempt changes nothing once another sender has claimed the email
     * again, so the newer sender's outcome stands.
     */
    @Test
    void completionIsFencedByAttempt() {
        UUID id = queued(NOW);
        claim(id, NOW);
        claim(id, NOW.plus(lease));

        int changed = moduleDatabase.inTransaction(() -> emailDeliveryRepo.markSent(id, NOW,
                EmailDeliveryStatus.SENT.name(), FIRST_ATTEMPT, EmailDeliveryStatus.SENDING.name()));

        assertThat(changed).isEqualTo(NO_ROWS_CHANGED);
        EmailDelivery found = read(id);
        assertThat(found.getStatus()).isEqualTo(EmailDeliveryStatus.SENDING);
        assertThat(found.getAttempts()).isEqualTo(SECOND_ATTEMPT);
    }

    /**
     * Verifies {@code markRetry} puts the email back to {@code PENDING} at the retry time, keeping its parameters and
     * the error, and it is claimable again only from then.
     */
    @Test
    void markRetrySchedulesTheNextAttempt() {
        UUID id = queued(NOW);
        claim(id, NOW);
        Instant retryAt = NOW.plus(MINUTE);

        int changed = moduleDatabase.inTransaction(() -> emailDeliveryRepo.markRetry(id, NOW, FIRST_ATTEMPT,
                EmailDeliveryStatus.PENDING.name(), EmailDeliveryStatus.SENDING.name(), ERROR, retryAt));

        assertThat(changed).isEqualTo(ONE_ROW);
        EmailDelivery found = read(id);
        assertThat(found.getStatus()).isEqualTo(EmailDeliveryStatus.PENDING);
        assertThat(found.getNextAttemptAt()).isEqualTo(retryAt);
        assertThat(found.getLastError()).isEqualTo(ERROR);
        assertThat(found.getParams()).isNotNull();
        assertThat(claim(id, NOW)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(claim(id, retryAt)).isEqualTo(ONE_ROW);
    }

    /**
     * Verifies {@code markFailed} records the error, clears the parameters, and the email is never claimed again.
     */
    @Test
    void markFailedEndsTheEmail() {
        UUID id = queued(NOW);
        claim(id, NOW);

        int changed = moduleDatabase.inTransaction(() -> emailDeliveryRepo.markFailed(id, NOW,
                EmailDeliveryStatus.FAILED.name(), FIRST_ATTEMPT, EmailDeliveryStatus.SENDING.name(), ERROR));

        assertThat(changed).isEqualTo(ONE_ROW);
        EmailDelivery found = read(id);
        assertThat(found.getStatus()).isEqualTo(EmailDeliveryStatus.FAILED);
        assertThat(found.getParams()).isNull();
        assertThat(found.getLastError()).isEqualTo(ERROR);
        assertThat(claim(id, NOW.plus(lease))).isEqualTo(NO_ROWS_CHANGED);
    }

    /**
     * Verifies an error exactly {@code MAX_LAST_ERROR_LENGTH} long fits {@code last_error}.
     */
    @Test
    void lastErrorHoldsItsMaximumLength() {
        UUID id = queued(NOW);
        claim(id, NOW);
        String longError = LONG_ERROR_CHARACTER.repeat(MAX_LAST_ERROR_LENGTH);

        moduleDatabase.inTransaction(() -> emailDeliveryRepo.markFailed(id, NOW, EmailDeliveryStatus.FAILED.name(),
                FIRST_ATTEMPT, EmailDeliveryStatus.SENDING.name(), longError));

        assertThat(read(id).getLastError()).isEqualTo(longError);
    }

    /**
     * Stores a new {@code PENDING} delivery created, and due, at {@code createdAt}.
     *
     * @param createdAt the creation time
     * @return its ID
     */
    private UUID queued(Instant createdAt) {
        UUID id = Ids.newId();
        moduleDatabase.persist(new EmailDelivery(id, createdAt, jsonMapper.writeValueAsString(PARAMS), TEMPLATE,
                RECIPIENT));
        return id;
    }

    /**
     * Claims {@code id} at {@code now}, with the default lease, as a sender would.
     *
     * @param id  the delivery
     * @param now the time of the claim
     * @return the rows the claim changed
     */
    private int claim(UUID id, Instant now) {
        return moduleDatabase.inTransaction(() -> emailDeliveryRepo.claim(id, now,
                EmailDeliveryStatus.SENDING.name(), now.plus(lease), DUE_STATUSES));
    }

    /**
     * Reads {@code id} in a new transaction, so it reflects every committed update.
     *
     * @param id the delivery
     * @return the row
     */
    private EmailDelivery read(UUID id) {
        return moduleDatabase.inTransaction(() -> emailDeliveryRepo.findById(id)).orElseThrow();
    }
}
