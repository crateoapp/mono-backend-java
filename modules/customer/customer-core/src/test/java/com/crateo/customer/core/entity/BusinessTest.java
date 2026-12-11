package com.crateo.customer.core.entity;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_NAME;
import static com.crateo.customer.api.CustomerApiConstants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.customer.core.constant.CustomerConstants.FIELD_CREATED_BY;
import static com.crateo.customer.core.constant.CustomerConstants.FIELD_ID;
import static com.crateo.customer.core.constant.CustomerConstants.FIELD_NOW;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for the {@code Business} entity: what the constructor stores and the arguments it refuses.
 */
class BusinessTest {

    private static final UUID ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final Currency OTHER_CURRENCY = Currency.getInstance("USD");
    private static final String NAME_CHARACTER = "a";
    private static final long NEW_VERSION = 0L;

    /**
     * Verifies a new business holds its ID, name, currency and creator, with both timestamps at creation time.
     */
    @Test
    void storesWhatItIsGiven() {
        Business business = new Business(ID, NOW, CREATED_BY, DEFAULT_CURRENCY, BUSINESS_NAME);

        assertThat(business.getId()).isEqualTo(ID);
        assertThat(business.getName()).isEqualTo(BUSINESS_NAME);
        assertThat(business.getCurrency()).isEqualTo(DEFAULT_CURRENCY);
        assertThat(business.getCreatedBy()).isEqualTo(CREATED_BY);
        assertThat(business.getCreatedAt()).isEqualTo(NOW);
        assertThat(business.getUpdatedAt()).isEqualTo(NOW);
        assertThat(business.getVersion()).isEqualTo(NEW_VERSION);
        assertThat(business.isNew()).isTrue();
    }

    /**
     * Verifies the currency is kept by its ISO code, so any currency reads back as the same {@code Currency}.
     */
    @Test
    void currencyRoundTripsThroughItsCode() {
        Business business = new Business(ID, NOW, CREATED_BY, OTHER_CURRENCY, BUSINESS_NAME);

        assertThat(business.getCurrency()).isEqualTo(OTHER_CURRENCY);
    }

    /**
     * Verifies a {@code null} ID, time, creator or currency is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new Business(null, NOW, CREATED_BY, DEFAULT_CURRENCY, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Business(ID, null, CREATED_BY, DEFAULT_CURRENCY, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new Business(ID, NOW, null, DEFAULT_CURRENCY, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new Business(ID, NOW, CREATED_BY, null, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_CURRENCY));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only name is rejected with {@code MSG_BLANK}.
     *
     * @param name the blank name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void rejectsBlankName(String name) {
        assertValidationFailure(() -> new Business(ID, NOW, CREATED_BY, DEFAULT_CURRENCY, name),
                String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Verifies a name one character over {@code MAX_BUSINESS_NAME_LENGTH} is rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void rejectsOverMaximumLength() {
        int length = MAX_BUSINESS_NAME_LENGTH + 1;
        String name = NAME_CHARACTER.repeat(length);

        assertValidationFailure(() -> new Business(ID, NOW, CREATED_BY, DEFAULT_CURRENCY, name),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_BUSINESS_NAME_LENGTH, length));
    }
}
