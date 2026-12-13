package com.crateo.platform.core.web;

import static com.crateo.platform.contracts.page.PageConstants.DEFAULT_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.DEFAULT_SORT_DIRECTION;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_CURSOR;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MAX_CURSOR_LENGTH;
import static com.crateo.platform.contracts.page.PageConstants.MAX_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MIN_PAGE_SIZE;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code CursorPageReq}: the page request it builds, with defaults for what was omitted, and the constraints
 * on its fields.
 */
class CursorPageReqTest {

    private static final String CURSOR = "AZPxK1";
    private static final String CURSOR_CHARACTER = "x";

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    /**
     * Builds a Bean Validation validator.
     */
    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    /**
     * Verifies no parameters means the first page with {@code DEFAULT_PAGE_SIZE}, newest first.
     */
    @Test
    void emptyQueryIsFirstDefaultPage() {
        CursorPageReq query = new CursorPageReq();

        assertThat(query.pageRequest())
                .isEqualTo(new CursorPageRequest(null, DEFAULT_PAGE_SIZE, DEFAULT_SORT_DIRECTION));
        assertThat(validator.validate(query)).isEmpty();
    }

    /**
     * Verifies the parameters a client set are kept and passed on.
     */
    @Test
    void keepsGivenParameters() {
        CursorPageReq query = new CursorPageReq();
        query.setCursor(CURSOR);
        query.setSize(MAX_PAGE_SIZE);
        query.setSortDir(SortDirection.ASC);

        assertThat(query.getCursor()).isEqualTo(CURSOR);
        assertThat(query.getSize()).isEqualTo(MAX_PAGE_SIZE);
        assertThat(query.getSortDir()).isEqualTo(SortDirection.ASC);
        assertThat(query.pageRequest()).isEqualTo(new CursorPageRequest(CURSOR, MAX_PAGE_SIZE, SortDirection.ASC));
    }

    /**
     * Verifies a size outside {@code MIN_PAGE_SIZE}..{@code MAX_PAGE_SIZE} breaks the {@code size} constraint.
     */
    @Test
    void sizeOutOfRangeIsInvalid() {
        CursorPageReq query = new CursorPageReq();
        query.setSize(MIN_PAGE_SIZE - 1);

        assertThat(validator.validate(query))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly(FIELD_SIZE);
    }

    /**
     * Verifies a cursor over {@code MAX_CURSOR_LENGTH} breaks the {@code cursor} constraint.
     */
    @Test
    void overlongCursorIsInvalid() {
        CursorPageReq query = new CursorPageReq();
        query.setCursor(CURSOR_CHARACTER.repeat(MAX_CURSOR_LENGTH + 1));

        assertThat(validator.validate(query))
                .extracting(ConstraintViolation::getPropertyPath)
                .extracting(Object::toString)
                .containsExactly(FIELD_CURSOR);
    }
}
