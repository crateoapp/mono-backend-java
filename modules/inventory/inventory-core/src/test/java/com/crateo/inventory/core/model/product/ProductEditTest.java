package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.InventoryTestFixtures.COST_PRICE;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.InventoryTestFixtures.productDetails;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_COST_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_DETAILS;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ProductEdit}: the cost is optional and invalid arguments are refused.
 */
class ProductEditTest {

    private static final UUID PRODUCT_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final long BELOW_MIN_VERSION = MIN_AGGREGATE_VERSION - 1;
    private static final long NEGATIVE_AMOUNT = -1L;

    /**
     * Verifies an edit at the first version may leave the cost out.
     */
    @Test
    void costIsOptional() {
        ProductEdit edit = new ProductEdit(PRODUCT_ID, MIN_AGGREGATE_VERSION, UPDATED_BY, productDetails(), null);

        assertThat(edit.costPrice()).isNull();
        assertThat(edit.version()).isEqualTo(MIN_AGGREGATE_VERSION);
    }

    /**
     * Verifies a {@code null} product, user or details, a negative version or a negative cost is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        ProductDetails details = productDetails();

        assertValidationFailure(() -> new ProductEdit(null, VERSION, UPDATED_BY, details, COST_PRICE),
                String.format(MSG_REQUIRED, FIELD_PRODUCT_ID));
        assertValidationFailure(() -> new ProductEdit(PRODUCT_ID, BELOW_MIN_VERSION, UPDATED_BY, details, COST_PRICE),
                String.format(MSG_AT_LEAST, FIELD_VERSION, MIN_AGGREGATE_VERSION, BELOW_MIN_VERSION));
        assertValidationFailure(() -> new ProductEdit(PRODUCT_ID, VERSION, null, details, COST_PRICE),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> new ProductEdit(PRODUCT_ID, VERSION, UPDATED_BY, null, COST_PRICE),
                String.format(MSG_REQUIRED, FIELD_DETAILS));
        assertValidationFailure(() -> new ProductEdit(PRODUCT_ID, VERSION, UPDATED_BY, details, NEGATIVE_AMOUNT),
                String.format(MSG_AT_LEAST, FIELD_COST_PRICE, MIN_AMOUNT, NEGATIVE_AMOUNT));
    }
}
