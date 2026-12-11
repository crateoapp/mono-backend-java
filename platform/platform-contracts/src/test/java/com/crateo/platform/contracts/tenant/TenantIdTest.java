package com.crateo.platform.contracts.tenant;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_UUID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.Constants.SYSTEM_TENANT_ID;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code TenantId}: construction, the system tenant, parsing from text and rejection of missing or
 * malformed IDs.
 */
class TenantIdTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final String SURROUNDING_SPACE = " ";

    /**
     * Verifies {@code of} wraps the UUID and {@code toString} prints it unchanged.
     */
    @Test
    void ofWrapsUuid() {
        TenantId tenant = TenantId.of(BUSINESS_ID);

        assertThat(tenant.value()).isEqualTo(BUSINESS_ID);
        assertThat(tenant).hasToString(BUSINESS_ID.toString()).isEqualTo(TenantId.of(BUSINESS_ID));
    }

    /**
     * Verifies {@code system} is the tenant of {@code SYSTEM_TENANT_ID}, the all-zero UUID no business can have.
     */
    @Test
    void systemWrapsSystemTenantId() {
        assertThat(TenantId.system().value()).isEqualTo(SYSTEM_TENANT_ID);
        assertThat(TenantId.system()).isEqualTo(TenantId.of(SYSTEM_TENANT_ID));
    }

    /**
     * Verifies a {@code null} UUID is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullValue() {
        assertValidationFailure(() -> TenantId.of(null), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }

    /**
     * Verifies {@code parse} accepts the canonical form, ignoring surrounding whitespace.
     */
    @Test
    void parseAcceptsCanonicalFormAndTrims() {
        String text = SURROUNDING_SPACE + BUSINESS_ID + SURROUNDING_SPACE;

        assertThat(TenantId.parse(text)).isEqualTo(TenantId.of(BUSINESS_ID));
    }

    /**
     * Verifies {@code parse} rejects {@code null}, empty and whitespace-only text with {@code MSG_BLANK}.
     *
     * @param text the blank text
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void parseRejectsBlank(String text) {
        assertValidationFailure(() -> TenantId.parse(text), String.format(MSG_BLANK, FIELD_BUSINESS_ID));
    }

    /**
     * Verifies {@code parse} rejects malformed text without echoing it, and keeps the JDK's exception as cause.
     *
     * @param text the malformed text
     */
    @ParameterizedTest
    @ValueSource(strings = {"not-a-uuid", "0190b1f2-7c3a-7000-8000"})
    void parseRejectsMalformedText(String text) {
        CrateoException exception = assertValidationFailure(() -> TenantId.parse(text),
                String.format(MSG_INVALID_UUID, FIELD_BUSINESS_ID));

        assertThat(exception).hasCauseInstanceOf(IllegalArgumentException.class);
    }
}
