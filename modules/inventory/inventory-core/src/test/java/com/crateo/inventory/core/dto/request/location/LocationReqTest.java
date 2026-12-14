package com.crateo.inventory.core.dto.request.location;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.BRANCH_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.dto.request.StatusReq;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the Jakarta constraints on {@code LocationReq}, {@code LocationUpdateReq} and {@code StatusReq}, which
 * turn a bad body into a {@code 400}, and the filters {@code LocationPageReq} binds.
 */
class LocationReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final Long NEGATIVE_VERSION = -1L;
    private static final String NAME_CHARACTER = "a";
    private static final String TOO_LONG_NAME = NAME_CHARACTER.repeat(MAX_LOCATION_NAME_LENGTH + 1);
    private static final LocationType TYPE = LocationType.BRANCH;

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a create body passes with a name and type, and is refused with a blank or too long name or no type.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void createBodyNeedsNameAndType() {
        assertThat(VALIDATOR.validate(new LocationReq(BRANCH_NAME, TYPE))).isEmpty();
        assertThat(VALIDATOR.validate(new LocationReq(BLANK, TYPE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new LocationReq(TOO_LONG_NAME, TYPE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new LocationReq(BRANCH_NAME, null))).isNotEmpty();
    }

    /**
     * Verifies an update body passes with a version, name and type, and is refused when any is missing or invalid.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void updateBodyNeedsVersionNameAndType() {
        assertThat(VALIDATOR.validate(new LocationUpdateReq(VERSION, BRANCH_NAME, TYPE))).isEmpty();
        assertThat(VALIDATOR.validate(new LocationUpdateReq(null, BRANCH_NAME, TYPE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new LocationUpdateReq(NEGATIVE_VERSION, BRANCH_NAME, TYPE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new LocationUpdateReq(VERSION, BLANK, TYPE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new LocationUpdateReq(VERSION, TOO_LONG_NAME, TYPE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new LocationUpdateReq(VERSION, BRANCH_NAME, null))).isNotEmpty();
    }

    /**
     * Verifies a status body passes with a version and state, and is refused when either is missing or the version
     * is negative.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void statusBodyNeedsVersionAndState() {
        assertThat(VALIDATOR.validate(new StatusReq(VERSION, false))).isEmpty();
        assertThat(VALIDATOR.validate(new StatusReq(null, false))).isNotEmpty();
        assertThat(VALIDATOR.validate(new StatusReq(NEGATIVE_VERSION, false))).isNotEmpty();
        assertThat(VALIDATOR.validate(new StatusReq(VERSION, null))).isNotEmpty();
    }

    /**
     * Verifies the list query starts without filters on the first page, and keeps the filters it is given.
     */
    @Test
    void pageQueryBindsItsFilters() {
        LocationPageReq query = new LocationPageReq();
        assertThat(query.getActive()).isNull();
        assertThat(query.getType()).isNull();
        assertThat(query.pageRequest()).isEqualTo(CursorPageRequest.first());

        query.setActive(true);
        query.setType(TYPE);

        assertThat(VALIDATOR.validate(query)).isEmpty();
        assertThat(query.getActive()).isTrue();
        assertThat(query.getType()).isEqualTo(TYPE);
    }
}
