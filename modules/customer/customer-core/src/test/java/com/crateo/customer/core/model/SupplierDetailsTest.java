package com.crateo.customer.core.model;

import static com.crateo.customer.api.CustomerApiConstants.FIELD_ADDRESS;
import static com.crateo.customer.api.CustomerApiConstants.FIELD_TIN;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_EMAIL;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NOTES;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_PHONE;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.assertValidationFailure;
import static com.crateo.customer.core.CustomerTestFixtures.supplierDetails;
import static com.crateo.customer.core.constant.BusinessConstants.MAX_TIN_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_NOTES;
import static com.crateo.customer.core.constant.SupplierConstants.FIELD_PHONE;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_ADDRESS_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_NOTES_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_PHONE_LENGTH;
import static com.crateo.customer.core.constant.SupplierConstants.MAX_SUPPLIER_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code SupplierDetails}: how it normalizes what it is given and the values it refuses.
 */
class SupplierDetailsTest {

    private static final String UNNORMALIZED_NAME = "  Dangote \t  Foods ";
    private static final String BLANK = "   ";
    private static final String FILLER = "9";
    private static final String BAD_PHONE = "call me";
    private static final String BAD_EMAIL = "not-an-email";
    private static final String TEXT_FILLER = "a";

    /**
     * Verifies every value is kept as given when it is already clean.
     */
    @Test
    void keepsCleanValues() {
        SupplierDetails details = supplierDetails();

        assertThat(details.name()).isEqualTo(SUPPLIER_NAME);
        assertThat(details.phone()).isEqualTo(SUPPLIER_PHONE);
        assertThat(details.email()).isEqualTo(SUPPLIER_EMAIL);
        assertThat(details.address()).isEqualTo(SUPPLIER_ADDRESS);
        assertThat(details.tin()).isEqualTo(TIN);
        assertThat(details.notes()).isEqualTo(SUPPLIER_NOTES);
    }

    /**
     * Verifies the name loses surrounding whitespace and each run of whitespace in it becomes one space, and the
     * optional values are trimmed.
     */
    @Test
    void normalizesTheText() {
        SupplierDetails details = new SupplierDetails(UNNORMALIZED_NAME, "  " + SUPPLIER_PHONE + " ",
                " " + SUPPLIER_EMAIL + " ", " " + SUPPLIER_ADDRESS, TIN + " ", SUPPLIER_NOTES + "  ");

        assertThat(details).isEqualTo(supplierDetails());
    }

    /**
     * Verifies an optional value that is {@code null}, empty or blank is kept as {@code null}.
     *
     * @param blank the value
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {BLANK})
    void blankOptionalValuesBecomeNull(String blank) {
        SupplierDetails details = new SupplierDetails(SUPPLIER_NAME, blank, blank, blank, blank, blank);

        assertThat(details.phone()).isNull();
        assertThat(details.email()).isNull();
        assertThat(details.address()).isNull();
        assertThat(details.tin()).isNull();
        assertThat(details.notes()).isNull();
    }

    /**
     * Verifies a {@code null}, empty or blank name is rejected with {@code MSG_BLANK}.
     *
     * @param name the name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {BLANK})
    void rejectsBlankName(String name) {
        assertValidationFailure(() -> new SupplierDetails(name, null, null, null, null, null),
                String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Verifies a name longer than {@code MAX_SUPPLIER_NAME_LENGTH} after normalizing is rejected, and one of exactly
     * that length is accepted.
     */
    @Test
    void limitsTheNameLength() {
        String longest = TEXT_FILLER.repeat(MAX_SUPPLIER_NAME_LENGTH);
        String tooLong = longest + TEXT_FILLER;

        assertThat(new SupplierDetails(longest, null, null, null, null, null).name()).isEqualTo(longest);
        assertValidationFailure(() -> new SupplierDetails(tooLong, null, null, null, null, null),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_SUPPLIER_NAME_LENGTH, tooLong.length()));
    }

    /**
     * Verifies each optional value longer than its column is rejected with {@code MSG_MAX_LENGTH} naming it.
     */
    @Test
    void limitsTheOptionalLengths() {
        assertValidationFailure(() -> withPhone(FILLER.repeat(MAX_PHONE_LENGTH + 1)),
                String.format(MSG_MAX_LENGTH, FIELD_PHONE, MAX_PHONE_LENGTH, MAX_PHONE_LENGTH + 1));
        assertValidationFailure(() -> new SupplierDetails(SUPPLIER_NAME, null, TEXT_FILLER.repeat(MAX_EMAIL_LENGTH + 1),
                null, null, null), String.format(MSG_MAX_LENGTH, FIELD_EMAIL, MAX_EMAIL_LENGTH, MAX_EMAIL_LENGTH + 1));
        assertValidationFailure(() -> new SupplierDetails(SUPPLIER_NAME, null, null,
                TEXT_FILLER.repeat(MAX_ADDRESS_LENGTH + 1), null, null),
                String.format(MSG_MAX_LENGTH, FIELD_ADDRESS, MAX_ADDRESS_LENGTH, MAX_ADDRESS_LENGTH + 1));
        assertValidationFailure(() -> new SupplierDetails(SUPPLIER_NAME, null, null, null,
                TEXT_FILLER.repeat(MAX_TIN_LENGTH + 1), null),
                String.format(MSG_MAX_LENGTH, FIELD_TIN, MAX_TIN_LENGTH, MAX_TIN_LENGTH + 1));
        assertValidationFailure(() -> new SupplierDetails(SUPPLIER_NAME, null, null, null, null,
                TEXT_FILLER.repeat(MAX_NOTES_LENGTH + 1)),
                String.format(MSG_MAX_LENGTH, FIELD_NOTES, MAX_NOTES_LENGTH, MAX_NOTES_LENGTH + 1));
    }

    /**
     * Verifies a phone number or email address that is not shaped like one is rejected with
     * {@code MSG_INVALID_FORMAT}.
     */
    @Test
    void refusesMalformedPhoneAndEmail() {
        assertValidationFailure(() -> withPhone(BAD_PHONE), String.format(MSG_INVALID_FORMAT, FIELD_PHONE));
        assertValidationFailure(() -> new SupplierDetails(SUPPLIER_NAME, null, BAD_EMAIL, null, null, null),
                String.format(MSG_INVALID_FORMAT, FIELD_EMAIL));
    }

    /**
     * Verifies phone numbers in the usual local and international shapes are accepted.
     *
     * @param phone the phone number
     */
    @ParameterizedTest
    @ValueSource(strings = {"08031234567", "0803 123 4567", "+234 (803) 123-4567", "1234567"})
    void acceptsUsualPhoneShapes(String phone) {
        assertThat(withPhone(phone).phone()).isEqualTo(phone);
    }

    /**
     * Builds details with only a name and {@code phone}.
     *
     * @param phone the phone number
     * @return the details
     */
    private static SupplierDetails withPhone(String phone) {
        return new SupplierDetails(SUPPLIER_NAME, phone, null, null, null, null);
    }
}
