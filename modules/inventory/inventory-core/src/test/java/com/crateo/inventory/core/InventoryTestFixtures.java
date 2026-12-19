package com.crateo.inventory.core;

import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.platform.contracts.money.MoneyConstants.DEFAULT_CURRENCY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.core.entity.Category;
import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.ProductDetails;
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
 * Shared values and helpers for InventoryModule's tests: a fixed clock, location, category, product and command
 * builders, and an assertion for {@code CrateoException} validation failures.
 */
public final class InventoryTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String BRANCH_NAME = "Ikeja shop";
    public static final String BLANK = "  ";
    public static final long VERSION = 0L;
    public static final String CATEGORY_NAME = "Soft drinks";
    public static final String SKU = "COKE-35CL";
    public static final String PRODUCT_NAME = "Coca-Cola 35cl";
    public static final String BARCODE = "5449000000996";
    public static final String BASE_UNIT_NAME = "Bottle";
    public static final String PACK_UNIT_NAME = "Crate";
    public static final long PACK_QTY = 24L;
    public static final long BASE_SELL_PRICE = 30_000L;
    public static final long PACK_SELL_PRICE = 700_000L;
    public static final long COST_PRICE = 25_000L;
    public static final long REORDER_POINT = 48L;

    /**
     * Not instantiable.
     */
    private InventoryTestFixtures() {
    }

    /**
     * Builds an active category named {@code CATEGORY_NAME} for {@code businessId}, created at {@code NOW}.
     *
     * @param businessId the business
     * @return the category
     */
    public static Category category(UUID businessId) {
        return new Category(Ids.newId(), NOW, Ids.newId(), businessId, CATEGORY_NAME);
    }

    /**
     * Builds standard-rated details with {@code SKU}, {@code PRODUCT_NAME}, {@code BARCODE} and
     * {@code REORDER_POINT}, in no category.
     *
     * @return the details
     */
    public static ProductDetails productDetails() {
        return new ProductDetails(SKU, PRODUCT_NAME, null, BARCODE, VatClass.STANDARD, REORDER_POINT);
    }

    /**
     * Builds the base unit {@code BASE_UNIT_NAME} sold at {@code BASE_SELL_PRICE}.
     *
     * @return the unit
     */
    public static NewUnit baseUnit() {
        return new NewUnit(BASE_UNIT_NAME, BASE_UNIT_QTY, BASE_SELL_PRICE);
    }

    /**
     * Builds the pack unit {@code PACK_UNIT_NAME} of {@code PACK_QTY} sold at {@code PACK_SELL_PRICE}.
     *
     * @return the unit
     */
    public static NewUnit packUnit() {
        return new NewUnit(PACK_UNIT_NAME, PACK_QTY, PACK_SELL_PRICE);
    }

    /**
     * Builds an active product of {@code businessId} with {@code productDetails()}, costing {@code COST_PRICE}, with
     * its base unit and one pack unit, created at {@code NOW}.
     *
     * @param businessId the business
     * @return the product
     */
    public static Product product(UUID businessId) {
        Product product = new Product(Ids.newId(), NOW, Ids.newId(), businessId, DEFAULT_CURRENCY, productDetails(),
                COST_PRICE);
        product.addUnit(Ids.newId(), baseUnit());
        product.addUnit(Ids.newId(), packUnit());
        return product;
    }

    /**
     * Builds a new active {@code BRANCH} named {@code BRANCH_NAME} for {@code businessId}, created at {@code NOW}.
     *
     * @param businessId the business
     * @return the location
     */
    public static Location branch(UUID businessId) {
        return new Location(Ids.newId(), NOW, Ids.newId(), businessId, LocationType.BRANCH, BRANCH_NAME);
    }

    /**
     * Builds a valid command with a fresh key, business and creator.
     *
     * @return the command
     */
    public static CreateDefaultLocationCommand createDefaultLocationCommand() {
        return new CreateDefaultLocationCommand(IdempotencyKey.of(Ids.newId()), Ids.newId(), Ids.newId());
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
}
