package com.crateo.inventory.core.dto.request.category;

import static com.crateo.inventory.core.InventoryTestFixtures.BLANK;
import static com.crateo.inventory.core.InventoryTestFixtures.CATEGORY_NAME;
import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.constant.category.CategoryConstants.MAX_CATEGORY_NAME_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.page.CursorPageRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the Jakarta constraints on {@code CategoryReq} and {@code CategoryUpdateReq}, which turn a bad body into a
 * {@code 400}, and the filter {@code CategoryPageReq} binds.
 */
class CategoryReqTest {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATOR_FACTORY.getValidator();
    private static final Long NEGATIVE_VERSION = -1L;
    private static final String NAME_CHARACTER = "a";
    private static final String TOO_LONG_NAME = NAME_CHARACTER.repeat(MAX_CATEGORY_NAME_LENGTH + 1);

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeFactory() {
        VALIDATOR_FACTORY.close();
    }

    /**
     * Verifies a create body passes with a name, and is refused with a blank or too long one.
     */
    @Test
    void createBodyNeedsAName() {
        assertThat(VALIDATOR.validate(new CategoryReq(CATEGORY_NAME))).isEmpty();
        assertThat(VALIDATOR.validate(new CategoryReq(BLANK))).isNotEmpty();
        assertThat(VALIDATOR.validate(new CategoryReq(TOO_LONG_NAME))).isNotEmpty();
    }

    /**
     * Verifies an update body passes with a version and name, and is refused when either is missing or invalid.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void updateBodyNeedsVersionAndName() {
        assertThat(VALIDATOR.validate(new CategoryUpdateReq(VERSION, CATEGORY_NAME))).isEmpty();
        assertThat(VALIDATOR.validate(new CategoryUpdateReq(null, CATEGORY_NAME))).isNotEmpty();
        assertThat(VALIDATOR.validate(new CategoryUpdateReq(NEGATIVE_VERSION, CATEGORY_NAME))).isNotEmpty();
        assertThat(VALIDATOR.validate(new CategoryUpdateReq(VERSION, BLANK))).isNotEmpty();
        assertThat(VALIDATOR.validate(new CategoryUpdateReq(VERSION, TOO_LONG_NAME))).isNotEmpty();
    }

    /**
     * Verifies the list query starts without a filter on the first page, and keeps the filter it is given.
     */
    @Test
    void pageQueryBindsItsFilter() {
        CategoryPageReq query = new CategoryPageReq();
        assertThat(query.getActive()).isNull();
        assertThat(query.pageRequest()).isEqualTo(CursorPageRequest.first());

        query.setActive(false);

        assertThat(VALIDATOR.validate(query)).isEmpty();
        assertThat(query.getActive()).isFalse();
    }
}
