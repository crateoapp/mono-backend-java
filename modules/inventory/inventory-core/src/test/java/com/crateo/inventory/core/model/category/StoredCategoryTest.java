package com.crateo.inventory.core.model.category;

import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.category;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.entity.Category;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredCategory.from}: every field of the entity reaches the record.
 */
class StoredCategoryTest {

    private static final Instant LATER = NOW.plusSeconds(60);

    /**
     * Verifies a category never changed maps with no {@code updatedBy}.
     */
    @Test
    void fromNewCategory() {
        Category category = category(Ids.newId());

        StoredCategory stored = StoredCategory.from(category);

        assertThat(stored).isEqualTo(new StoredCategory(category.getId(), CATEGORY_NAME, true, VERSION, NOW,
                category.getCreatedBy(), NOW, null));
    }

    /**
     * Verifies a changed category maps with its new state, the user who changed it and when.
     */
    @Test
    void fromChangedCategory() {
        Category category = category(Ids.newId());
        UUID updatedBy = Ids.newId();
        category.changeActive(false, updatedBy, LATER);

        StoredCategory stored = StoredCategory.from(category);

        assertThat(stored).isEqualTo(new StoredCategory(category.getId(), CATEGORY_NAME, false, VERSION, NOW,
                category.getCreatedBy(), LATER, updatedBy));
    }
}
