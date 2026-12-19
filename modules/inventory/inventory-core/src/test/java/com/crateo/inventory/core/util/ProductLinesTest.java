package com.crateo.inventory.core.util;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.crateo.platform.contracts.id.Ids;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ProductLines}: a product may be on one line only.
 */
class ProductLinesTest {

    /**
     * Verifies no lines and lines of different products are accepted.
     */
    @Test
    void acceptsDistinctProducts() {
        assertThatCode(() -> ProductLines.requireDistinct(List.of())).doesNotThrowAnyException();
        assertThatCode(() -> ProductLines.requireDistinct(List.of(Ids.newId(), Ids.newId())))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies a repeated product is rejected naming it, wherever the repeat is.
     */
    @Test
    void rejectsARepeatedProduct() {
        UUID repeated = Ids.newId();

        assertValidationFailure(() -> ProductLines.requireDistinct(List.of(repeated, Ids.newId(), repeated)),
                String.format(DETAIL_PRODUCT_REPEATED, repeated));
    }
}
