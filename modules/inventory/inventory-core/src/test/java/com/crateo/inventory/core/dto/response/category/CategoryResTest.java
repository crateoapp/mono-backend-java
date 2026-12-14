package com.crateo.inventory.core.dto.response.category;

import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.model.category.StoredCategory;
import com.crateo.platform.contracts.id.Ids;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CategoryRes.from}: every field of the stored category reaches the body.
 */
class CategoryResTest {

    /**
     * Verifies the body carries the category's name, state, version and audit fields.
     */
    @Test
    void fromStoredCategory() {
        StoredCategory stored = new StoredCategory(Ids.newId(), CATEGORY_NAME, false, VERSION, NOW, Ids.newId(),
                NOW.plusSeconds(1), Ids.newId());

        CategoryRes response = CategoryRes.from(stored);

        assertThat(response).isEqualTo(new CategoryRes(stored.id(), CATEGORY_NAME, false, VERSION, NOW,
                stored.createdBy(), stored.updatedAt(), stored.updatedBy()));
    }
}
