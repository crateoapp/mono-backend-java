package com.crateo.customer.api.event;

import static com.crateo.customer.api.CustomerApiConstants.AGGREGATE_BUSINESS;
import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_PROFILE_CHANGED_VERSION;
import static com.crateo.customer.api.CustomerApiConstants.EVENT_BUSINESS_PROFILE_CHANGED;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_ADDRESS;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_CITY;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_COUNTRY_CODE;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_INVOICE_PREFIX;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LEGAL_NAME;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_LINE1;
import static com.crateo.customer.api.CustomerApiConstants.TOPIC_BUSINESS_PROFILE_CHANGED;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code BusinessProfileChanged} and its {@code Address}: the event's routing metadata and the
 * arguments both constructors refuse.
 */
class BusinessProfileChangedTest {

    private static final UUID BUSINESS_ID = Ids.newId();
    private static final String NAME = "Okafor Distribution";
    private static final String LEGAL_NAME = "Okafor Distribution Limited";
    private static final String TIN = "12345678-0001";
    private static final String INVOICE_PREFIX = "INV";
    private static final String LINE1 = "12 Creek Road";
    private static final String CITY = "Apapa";
    private static final String COUNTRY_CODE = "NG";
    private static final BusinessProfileChanged.Address ADDRESS =
            new BusinessProfileChanged.Address(LINE1, null, CITY, null, null, COUNTRY_CODE);

    /**
     * Verifies the event keeps its settings and is routed by its business: type, version, aggregate and topic come
     * from {@code CustomerApiConstants}, the aggregate ID is the business ID.
     */
    @Test
    void describesItsRouting() {
        BusinessProfileChanged event =
                new BusinessProfileChanged(BUSINESS_ID, NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, ADDRESS);

        assertThat(event.tin()).isEqualTo(TIN);
        assertThat(event.vatRegistered()).isTrue();
        assertThat(event.address()).isEqualTo(ADDRESS);
        assertThat(event.eventType()).isEqualTo(EVENT_BUSINESS_PROFILE_CHANGED);
        assertThat(event.eventVersion()).isEqualTo(BUSINESS_PROFILE_CHANGED_VERSION);
        assertThat(event.aggregateType()).isEqualTo(AGGREGATE_BUSINESS);
        assertThat(event.aggregateId()).isEqualTo(BUSINESS_ID.toString());
        assertThat(event.topic()).isEqualTo(TOPIC_BUSINESS_PROFILE_CHANGED);
    }

    /**
     * Verifies a business without a TIN is accepted, since only VAT-registered ones need one.
     */
    @Test
    void acceptsNoTin() {
        BusinessProfileChanged event =
                new BusinessProfileChanged(BUSINESS_ID, NAME, LEGAL_NAME, null, false, INVOICE_PREFIX, ADDRESS);

        assertThat(event.tin()).isNull();
    }

    /**
     * Verifies a {@code null} business ID or address is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(
                () -> new BusinessProfileChanged(null, NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, ADDRESS),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(
                () -> new BusinessProfileChanged(BUSINESS_ID, NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, null),
                String.format(MSG_REQUIRED, FIELD_ADDRESS));
    }

    /**
     * Verifies a blank name, legal name or invoice prefix is rejected with {@code MSG_BLANK} naming it.
     *
     * @param blank the blank value
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void rejectsBlankText(String blank) {
        assertValidationFailure(
                () -> new BusinessProfileChanged(BUSINESS_ID, blank, LEGAL_NAME, TIN, true, INVOICE_PREFIX, ADDRESS),
                String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(
                () -> new BusinessProfileChanged(BUSINESS_ID, NAME, blank, TIN, true, INVOICE_PREFIX, ADDRESS),
                String.format(MSG_BLANK, FIELD_LEGAL_NAME));
        assertValidationFailure(
                () -> new BusinessProfileChanged(BUSINESS_ID, NAME, LEGAL_NAME, TIN, true, blank, ADDRESS),
                String.format(MSG_BLANK, FIELD_INVOICE_PREFIX));
    }

    /**
     * Verifies the address refuses a blank first line, city or country code with {@code MSG_BLANK} naming it.
     *
     * @param blank the blank value
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void addressRejectsBlankRequiredParts(String blank) {
        assertValidationFailure(() -> new BusinessProfileChanged.Address(blank, null, CITY, null, null, COUNTRY_CODE),
                String.format(MSG_BLANK, FIELD_LINE1));
        assertValidationFailure(() -> new BusinessProfileChanged.Address(LINE1, null, blank, null, null, COUNTRY_CODE),
                String.format(MSG_BLANK, FIELD_CITY));
        assertValidationFailure(() -> new BusinessProfileChanged.Address(LINE1, null, CITY, null, null, blank),
                String.format(MSG_BLANK, FIELD_COUNTRY_CODE));
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    private static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
