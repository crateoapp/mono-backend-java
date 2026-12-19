package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code TenantEntity}, {@code MasterDataEntity} and {@code NamedMasterDataEntity}, through a minimal
 * subclass: what the constructors store, the arguments they refuse, and what {@code touch}, {@code changeActive} and
 * {@code changeName} change.
 */
class MasterDataEntityTest {

    private static final UUID ID = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(60);
    private static final String NAME = "Main";
    private static final String NEW_NAME = "Branch";
    private static final String NAME_CHARACTER = "n";
    private static final int MAX_NAME_LENGTH = 10;
    private static final long NEW_VERSION = 0L;

    /**
     * Verifies a new row holds what it was given, is active, has both timestamps at creation time and no updater.
     */
    @Test
    void storesWhatItIsGiven() {
        Sample sample = sample(NAME);

        assertThat(sample.getId()).isEqualTo(ID);
        assertThat(sample.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(sample.getName()).isEqualTo(NAME);
        assertThat(sample.isActive()).isTrue();
        assertThat(sample.getCreatedBy()).isEqualTo(CREATED_BY);
        assertThat(sample.getCreatedAt()).isEqualTo(NOW);
        assertThat(sample.getUpdatedAt()).isEqualTo(NOW);
        assertThat(sample.getUpdatedBy()).isNull();
        assertThat(sample.getVersion()).isEqualTo(NEW_VERSION);
        assertThat(sample.isNew()).isTrue();
    }

    /**
     * Verifies a {@code null} ID, time, creator or business is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new Sample(null, NOW, CREATED_BY, BUSINESS_ID, NAME),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Sample(ID, null, CREATED_BY, BUSINESS_ID, NAME),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new Sample(ID, NOW, null, BUSINESS_ID, NAME),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new Sample(ID, NOW, CREATED_BY, null, NAME),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only name is rejected at creation with {@code MSG_BLANK}.
     *
     * @param name the blank name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankName(String name) {
        assertValidationFailure(() -> sample(name), String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Verifies a name exactly at the limit is accepted and one character more is rejected with
     * {@code MSG_MAX_LENGTH}.
     */
    @Test
    void limitsNameLength() {
        String longest = NAME_CHARACTER.repeat(MAX_NAME_LENGTH);
        String tooLong = NAME_CHARACTER.repeat(MAX_NAME_LENGTH + 1);

        assertThat(sample(longest).getName()).isEqualTo(longest);
        assertValidationFailure(() -> sample(tooLong),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_NAME_LENGTH, MAX_NAME_LENGTH + 1));
    }

    /**
     * Verifies {@code changeName} sets the name and records the updater and time.
     */
    @Test
    void changeNameStoresNameAndStamp() {
        Sample sample = sample(NAME);

        sample.rename(NEW_NAME, UPDATED_BY, LATER);

        assertThat(sample.getName()).isEqualTo(NEW_NAME);
        assertThat(sample.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(sample.getUpdatedAt()).isEqualTo(LATER);
    }

    /**
     * Verifies {@code changeName} refuses a blank or too long name, a {@code null} updater or time, and changes
     * nothing when it does.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeNameRefusesBadArgumentsAndKeepsTheRow() {
        Sample sample = sample(NAME);
        String tooLong = NAME_CHARACTER.repeat(MAX_NAME_LENGTH + 1);

        assertValidationFailure(() -> sample.rename(null, UPDATED_BY, LATER), String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> sample.rename(tooLong, UPDATED_BY, LATER),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_NAME_LENGTH, MAX_NAME_LENGTH + 1));
        assertValidationFailure(() -> sample.rename(NEW_NAME, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> sample.rename(NEW_NAME, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(sample.getName()).isEqualTo(NAME);
        assertThat(sample.getUpdatedBy()).isNull();
        assertThat(sample.getUpdatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code changeActive} stores the state and the stamp, both ways.
     */
    @Test
    void changeActiveStoresTheState() {
        Sample sample = sample(NAME);

        sample.changeActive(false, UPDATED_BY, LATER);

        assertThat(sample.isActive()).isFalse();
        assertThat(sample.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(sample.getUpdatedAt()).isEqualTo(LATER);

        sample.changeActive(true, UPDATED_BY, LATER);

        assertThat(sample.isActive()).isTrue();
    }

    /**
     * Verifies {@code changeActive} and {@code touch} refuse a {@code null} updater or time and change nothing.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeActiveAndTouchRefuseNullStamp() {
        Sample sample = sample(NAME);

        assertValidationFailure(() -> sample.changeActive(false, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> sample.changeActive(false, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> sample.touch(null, LATER), String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> sample.touch(UPDATED_BY, null), String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(sample.isActive()).isTrue();
        assertThat(sample.getUpdatedBy()).isNull();
    }

    /**
     * Verifies {@code touch} records the updater and time without changing anything else.
     */
    @Test
    void touchRecordsTheStamp() {
        Sample sample = sample(NAME);

        sample.touch(UPDATED_BY, LATER);

        assertThat(sample.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(sample.getUpdatedAt()).isEqualTo(LATER);
        assertThat(sample.getCreatedAt()).isEqualTo(NOW);
        assertThat(sample.isActive()).isTrue();
    }

    /**
     * Verifies a {@code TenantEntity} alone keeps its key and tenant and refuses a {@code null} of either.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void tenantEntityKeepsKeyAndTenant() {
        Bare bare = new Bare(ID, BUSINESS_ID);

        assertThat(bare.getId()).isEqualTo(ID);
        assertThat(bare.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertValidationFailure(() -> new Bare(null, BUSINESS_ID), String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Bare(ID, null), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }

    /**
     * Builds a sample named {@code name}, every other argument valid.
     *
     * @param name the name
     * @return the sample
     */
    private static Sample sample(String name) {
        return new Sample(ID, NOW, CREATED_BY, BUSINESS_ID, name);
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and the message {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    private static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * A named row with a 10-character name limit.
     */
    private static final class Sample extends NamedMasterDataEntity {

        /**
         * Creates a sample.
         *
         * @param id         the key
         * @param now        the creation time
         * @param createdBy  the creator
         * @param businessId the tenant
         * @param name       the name
         */
        Sample(UUID id, Instant now, UUID createdBy, UUID businessId, String name) {
            super(id, now, createdBy, businessId, name, MAX_NAME_LENGTH);
        }

        /**
         * Renames the sample through {@code changeName}.
         *
         * @param name      the new name
         * @param updatedBy the user making the change
         * @param now       the change time
         */
        void rename(String name, UUID updatedBy, Instant now) {
            changeName(name, MAX_NAME_LENGTH, updatedBy, now);
        }
    }

    /**
     * A row with only a key and a tenant.
     */
    private static final class Bare extends TenantEntity {

        /**
         * Creates a bare row.
         *
         * @param id         the key
         * @param businessId the tenant
         */
        Bare(UUID id, UUID businessId) {
            super(id, businessId);
        }
    }
}
