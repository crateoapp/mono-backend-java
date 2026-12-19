package com.crateo.customer.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.core.dto.request.AddressReq;
import com.crateo.customer.core.dto.request.BusinessSettingsReq;
import com.crateo.customer.core.model.BusinessAddress;
import com.crateo.customer.core.entity.Supplier;
import com.crateo.customer.core.model.BusinessSettings;
import com.crateo.customer.core.model.SupplierDetails;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/**
 * Shared values and helpers for CustomerModule's tests: a fixed clock, a business name, a full set of business
 * settings, and an assertion for {@code CrateoException} validation failures.
 */
public final class CustomerTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String BUSINESS_NAME = "Okafor Distribution";
    public static final String LEGAL_NAME = "Okafor Distribution Limited";
    public static final String TIN = "12345678-0001";
    public static final String INVOICE_PREFIX = "OKD-24";
    public static final String LINE1 = "12 Creek Road";
    public static final String LINE2 = "Block C";
    public static final String CITY = "Apapa";
    public static final String REGION = "Lagos";
    public static final String POSTAL_CODE = "102272";
    public static final String COUNTRY_CODE = "NG";
    public static final long VERSION = 3L;
    public static final BusinessAddress ADDRESS =
            new BusinessAddress(LINE1, LINE2, CITY, REGION, POSTAL_CODE, COUNTRY_CODE);
    public static final BusinessSettings SETTINGS =
            new BusinessSettings(BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, ADDRESS);
    public static final String LOGO_URL = "http://localhost:9090/crateo-files/public/logo";
    public static final String SUPPLIER_NAME = "Dangote Foods";
    public static final String SUPPLIER_PHONE = "0803 123 4567";
    public static final String SUPPLIER_EMAIL = "sales@dangote.example";
    public static final String SUPPLIER_ADDRESS = "5 Marina Road, Lagos";
    public static final String SUPPLIER_NOTES = "Delivers on Tuesdays";

    /**
     * Not instantiable.
     */
    private CustomerTestFixtures() {
    }

    /**
     * Builds a valid command for a new business named {@code name}, with a fresh key, business and creator.
     *
     * @param name the business name, as a caller sends it
     * @return the command
     */
    public static CreateBusinessCommand createBusinessCommand(String name) {
        return new CreateBusinessCommand(IdempotencyKey.of(Ids.newId()), Ids.newId(), name, Ids.newId());
    }

    /**
     * Builds the address request matching {@code ADDRESS}.
     *
     * @return the request
     */
    public static AddressReq addressReq() {
        return new AddressReq(LINE1, LINE2, CITY, REGION, POSTAL_CODE, COUNTRY_CODE);
    }

    /**
     * Builds the settings request matching {@code SETTINGS} at {@code VERSION}.
     *
     * @return the request
     */
    public static BusinessSettingsReq settingsReq() {
        return new BusinessSettingsReq(VERSION, BUSINESS_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, addressReq());
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    public static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Builds details with every value set: {@code SUPPLIER_NAME}, {@code SUPPLIER_PHONE}, {@code SUPPLIER_EMAIL},
     * {@code SUPPLIER_ADDRESS}, {@code TIN} and {@code SUPPLIER_NOTES}.
     *
     * @return the details
     */
    public static SupplierDetails supplierDetails() {
        return new SupplierDetails(SUPPLIER_NAME, SUPPLIER_PHONE, SUPPLIER_EMAIL, SUPPLIER_ADDRESS, TIN,
                SUPPLIER_NOTES);
    }

    /**
     * Builds an active supplier of {@code businessId} with {@code supplierDetails()}, created at {@code NOW}.
     *
     * @param businessId the business, the tenant
     * @return the supplier
     */
    public static Supplier supplier(UUID businessId) {
        return new Supplier(Ids.newId(), NOW, Ids.newId(), businessId, supplierDetails());
    }
}
