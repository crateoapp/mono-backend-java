package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.category.CategoryConstants.MAX_CATEGORY_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for the {@code Category} entity: what the constructor, {@code rename} and {@code changeActive} store, and
 * the arguments they refuse.
 */
class CategoryTest {

    private static final UUID ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID UPDATED_BY = Ids.newId();
    private static final String NAME_CHARACTER = "a";
    private static final String NEW_NAME = "Beverages";
    private static final long NEW_VERSION = 0L;
    private static final Instant LATER = NOW.plusSeconds(60);

    /**
     * Verifies a new category holds what it was given, starts active, and has both timestamps at creation time.
     */
    @Test
    void storesWhatItIsGiven() {
        Category category = category(CATEGORY_NAME);

        assertThat(category.getId()).isEqualTo(ID);
        assertThat(category.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(category.getName()).isEqualTo(CATEGORY_NAME);
        assertThat(category.isActive()).isTrue();
        assertThat(category.getCreatedBy()).isEqualTo(CREATED_BY);
        assertThat(category.getCreatedAt()).isEqualTo(NOW);
        assertThat(category.getUpdatedAt()).isEqualTo(NOW);
        assertThat(category.getUpdatedBy()).isNull();
        assertThat(category.getVersion()).isEqualTo(NEW_VERSION);
        assertThat(category.isNew()).isTrue();
    }

    /**
     * Verifies a {@code null} ID, time, creator or business is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new Category(null, NOW, CREATED_BY, BUSINESS_ID, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Category(ID, null, CREATED_BY, BUSINESS_ID, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new Category(ID, NOW, null, BUSINESS_ID, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new Category(ID, NOW, CREATED_BY, null, CATEGORY_NAME),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only name is rejected with {@code MSG_BLANK}.
     *
     * @param name the blank name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {BLANK})
    void rejectsBlankName(String name) {
        assertValidationFailure(() -> category(name), String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Verifies a name of {@code MAX_CATEGORY_NAME_LENGTH} is accepted and one character more is rejected.
     */
    @Test
    void enforcesMaximumNameLength() {
        int length = MAX_CATEGORY_NAME_LENGTH + 1;

        assertThat(category(NAME_CHARACTER.repeat(MAX_CATEGORY_NAME_LENGTH)).getName())
                .hasSize(MAX_CATEGORY_NAME_LENGTH);
        assertValidationFailure(() -> category(NAME_CHARACTER.repeat(length)),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_CATEGORY_NAME_LENGTH, length));
    }

    /**
     * Verifies {@code rename} stores the new name, the user and the time, and keeps the rest.
     */
    @Test
    void renameStoresTheChange() {
        Category category = category(CATEGORY_NAME);

        category.rename(NEW_NAME, UPDATED_BY, LATER);

        assertThat(category.getName()).isEqualTo(NEW_NAME);
        assertThat(category.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(category.getUpdatedAt()).isEqualTo(LATER);
        assertThat(category.getCreatedAt()).isEqualTo(NOW);
        assertThat(category.isActive()).isTrue();
    }

    /**
     * Verifies {@code rename} refuses a blank or too long name, and a {@code null} user or time, keeping the name.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void renameRejectsInvalidArguments() {
        Category category = category(CATEGORY_NAME);
        int length = MAX_CATEGORY_NAME_LENGTH + 1;
        String tooLong = NAME_CHARACTER.repeat(length);

        assertValidationFailure(() -> category.rename(BLANK, UPDATED_BY, LATER), String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> category.rename(tooLong, UPDATED_BY, LATER),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_CATEGORY_NAME_LENGTH, length));
        assertValidationFailure(() -> category.rename(NEW_NAME, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> category.rename(NEW_NAME, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(category.getName()).isEqualTo(CATEGORY_NAME);
    }

    /**
     * Verifies {@code changeActive} deactivates and reactivates, recording the user and the time.
     */
    @Test
    void changeActiveStoresTheState() {
        Category category = category(CATEGORY_NAME);

        category.changeActive(false, UPDATED_BY, LATER);
        boolean afterDeactivation = category.isActive();
        category.changeActive(true, UPDATED_BY, LATER);

        assertThat(afterDeactivation).isFalse();
        assertThat(category.isActive()).isTrue();
        assertThat(category.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(category.getUpdatedAt()).isEqualTo(LATER);
    }

    /**
     * Verifies {@code changeActive} refuses a {@code null} user or time and leaves the category active.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeActiveRejectsNullArguments() {
        Category category = category(CATEGORY_NAME);

        assertValidationFailure(() -> category.changeActive(false, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> category.changeActive(false, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(category.isActive()).isTrue();
    }

    /**
     * Builds a category named {@code name}, every other argument valid.
     *
     * @param name the name
     * @return the category
     */
    private static Category category(String name) {
        return new Category(ID, NOW, CREATED_BY, BUSINESS_ID, name);
    }
}
