package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.NOW;
import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.location.LocationConstants.DEFAULT_LOCATION_NAME;
import static com.crateo.inventory.core.constant.location.LocationConstants.FIELD_TYPE;
import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;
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

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for the {@code Location} entity: what the constructor and the change methods store, and the arguments
 * they refuse.
 */
class LocationTest {

    private static final UUID ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final String NAME_CHARACTER = "a";
    private static final long NEW_VERSION = 0L;
    private static final UUID UPDATED_BY = Ids.newId();
    private static final Instant LATER = NOW.plusSeconds(60);

    /**
     * Verifies a new location holds what it was given, starts active, and has both timestamps at creation time.
     */
    @Test
    void storesWhatItIsGiven() {
        Location location = location(LocationType.WAREHOUSE, DEFAULT_LOCATION_NAME);

        assertThat(location.getId()).isEqualTo(ID);
        assertThat(location.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(location.getName()).isEqualTo(DEFAULT_LOCATION_NAME);
        assertThat(location.getType()).isEqualTo(LocationType.WAREHOUSE);
        assertThat(location.isActive()).isTrue();
        assertThat(location.getCreatedBy()).isEqualTo(CREATED_BY);
        assertThat(location.getCreatedAt()).isEqualTo(NOW);
        assertThat(location.getUpdatedAt()).isEqualTo(NOW);
        assertThat(location.getVersion()).isEqualTo(NEW_VERSION);
        assertThat(location.isNew()).isTrue();
    }

    /**
     * Verifies every {@code LocationType} is kept by its name and reads back as the same constant.
     *
     * @param type the type
     */
    @ParameterizedTest
    @EnumSource(LocationType.class)
    void typeRoundTripsThroughItsName(LocationType type) {
        assertThat(location(type, DEFAULT_LOCATION_NAME).getType()).isEqualTo(type);
    }

    /**
     * Verifies a {@code null} ID, time, creator, business or type is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        LocationType type = LocationType.WAREHOUSE;
        assertValidationFailure(() -> new Location(null, NOW, CREATED_BY, BUSINESS_ID, type, DEFAULT_LOCATION_NAME),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new Location(ID, null, CREATED_BY, BUSINESS_ID, type, DEFAULT_LOCATION_NAME),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new Location(ID, NOW, null, BUSINESS_ID, type, DEFAULT_LOCATION_NAME),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new Location(ID, NOW, CREATED_BY, null, type, DEFAULT_LOCATION_NAME),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new Location(ID, NOW, CREATED_BY, BUSINESS_ID, null, DEFAULT_LOCATION_NAME),
                String.format(MSG_REQUIRED, FIELD_TYPE));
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
        assertValidationFailure(() -> location(LocationType.BRANCH, name), String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Verifies a name of {@code MAX_LOCATION_NAME_LENGTH} is accepted and one character more is rejected with
     * {@code MSG_MAX_LENGTH}.
     */
    @Test
    void enforcesMaximumNameLength() {
        int length = MAX_LOCATION_NAME_LENGTH + 1;

        assertThat(location(LocationType.BRANCH, NAME_CHARACTER.repeat(MAX_LOCATION_NAME_LENGTH)).getName())
                .hasSize(MAX_LOCATION_NAME_LENGTH);
        assertValidationFailure(() -> location(LocationType.BRANCH, NAME_CHARACTER.repeat(length)),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_LOCATION_NAME_LENGTH, length));
    }

    /**
     * Verifies {@code changeDetails} stores the new name and type, the user and the time, and keeps the rest.
     */
    @Test
    void changeDetailsStoresTheChange() {
        Location location = location(LocationType.WAREHOUSE, DEFAULT_LOCATION_NAME);

        location.changeDetails(BRANCH_NAME,LocationType.BRANCH, UPDATED_BY, LATER);

        assertThat(location.getName()).isEqualTo(BRANCH_NAME);
        assertThat(location.getType()).isEqualTo(LocationType.BRANCH);
        assertThat(location.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(location.getUpdatedAt()).isEqualTo(LATER);
        assertThat(location.getCreatedAt()).isEqualTo(NOW);
        assertThat(location.isActive()).isTrue();
    }

    /**
     * Verifies {@code changeDetails} refuses a blank or too long name, and a {@code null} type, user or time.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeDetailsRejectsInvalidArguments() {
        Location location = location(LocationType.WAREHOUSE, DEFAULT_LOCATION_NAME);
        int length = MAX_LOCATION_NAME_LENGTH + 1;
        String tooLong = NAME_CHARACTER.repeat(length);

        assertValidationFailure(() -> location.changeDetails(BLANK, LocationType.BRANCH, UPDATED_BY, LATER),
                String.format(MSG_BLANK, FIELD_NAME));
        assertValidationFailure(() -> location.changeDetails(tooLong, LocationType.BRANCH, UPDATED_BY, LATER),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_LOCATION_NAME_LENGTH, length));
        assertValidationFailure(() -> location.changeDetails(BRANCH_NAME,null, UPDATED_BY, LATER),
                String.format(MSG_REQUIRED, FIELD_TYPE));
        assertValidationFailure(() -> location.changeDetails(BRANCH_NAME,LocationType.BRANCH, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> location.changeDetails(BRANCH_NAME,LocationType.BRANCH, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(location.getName()).isEqualTo(DEFAULT_LOCATION_NAME);
    }

    /**
     * Verifies {@code changeActive} deactivates and reactivates, recording the user and the time.
     */
    @Test
    void changeActiveStoresTheState() {
        Location location = location(LocationType.WAREHOUSE, DEFAULT_LOCATION_NAME);

        location.changeActive(false, UPDATED_BY, LATER);
        boolean afterDeactivation = location.isActive();
        location.changeActive(true, UPDATED_BY, LATER);

        assertThat(afterDeactivation).isFalse();
        assertThat(location.isActive()).isTrue();
        assertThat(location.getUpdatedBy()).isEqualTo(UPDATED_BY);
        assertThat(location.getUpdatedAt()).isEqualTo(LATER);
    }

    /**
     * Verifies {@code changeActive} refuses a {@code null} user or time and leaves the location active.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void changeActiveRejectsNullArguments() {
        Location location = location(LocationType.WAREHOUSE, DEFAULT_LOCATION_NAME);

        assertValidationFailure(() -> location.changeActive(false, null, LATER),
                String.format(MSG_REQUIRED, FIELD_UPDATED_BY));
        assertValidationFailure(() -> location.changeActive(false, UPDATED_BY, null),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(location.isActive()).isTrue();
    }

    /**
     * Builds a location of {@code type} named {@code name}, every other argument valid.
     *
     * @param type the type
     * @param name the name
     * @return the location
     */
    private static Location location(LocationType type, String name) {
        return new Location(ID, NOW, CREATED_BY, BUSINESS_ID, type, name);
    }
}
