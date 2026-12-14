package com.crateo.platform.core.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.sql.BatchUpdateException;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Tests {@code ConstraintNames}: the name MySQL reports for a duplicate key, found below Spring's and the batch's
 * wrappers, and no name for other errors.
 */
class ConstraintNamesTest {

    private static final String MYSQL_DUPLICATE_KEY = "Duplicate entry '%s' for key '%s'";
    private static final String SQL_STATE_CONSTRAINT = "23000";
    private static final int MYSQL_DUPLICATE_KEY_CODE = 1062;
    private static final int MYSQL_SYNTAX_ERROR_CODE = 1064;
    private static final String VALUE = "coke-35cl";
    private static final String QUALIFIED_NAME = "product.ux_product_business_sku";
    private static final String NAME = "ux_product_business_sku";
    private static final String OTHER_ERROR = "You have an error in your SQL syntax";

    /**
     * Verifies the name of a duplicate key is read through Spring's wrapper and the batch exception, table prefix
     * included, as MySQL reports it.
     */
    @Test
    void readsDuplicateKeyThroughWrappers() {
        SQLException duplicate = duplicateKey(QUALIFIED_NAME);
        BatchUpdateException batch = new BatchUpdateException(duplicate.getMessage(), SQL_STATE_CONSTRAINT,
                MYSQL_DUPLICATE_KEY_CODE, new long[0], duplicate);
        DataIntegrityViolationException error = new DataIntegrityViolationException(duplicate.getMessage(), batch);

        assertThat(ConstraintNames.of(error)).hasValueSatisfying(name -> assertThat(name).endsWith(NAME));
    }

    /**
     * Verifies an unqualified name is read as it is.
     */
    @Test
    void readsUnqualifiedName() {
        assertThat(ConstraintNames.of(duplicateKey(NAME))).contains(NAME);
    }

    /**
     * Verifies an SQL error that names no constraint gives no name.
     */
    @Test
    void otherSqlErrorHasNoName() {
        SQLException syntax = new SQLException(OTHER_ERROR, SQL_STATE_CONSTRAINT, MYSQL_SYNTAX_ERROR_CODE);

        assertThat(ConstraintNames.of(new DataIntegrityViolationException(OTHER_ERROR, syntax))).isEmpty();
    }

    /**
     * Verifies an error with no {@code SQLException} among its causes gives no name.
     */
    @Test
    void errorWithoutSqlCauseHasNoName() {
        assertThat(ConstraintNames.of(new DataIntegrityViolationException(OTHER_ERROR))).isEmpty();
    }

    /**
     * Verifies a {@code null} error is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void rejectsNullError() {
        assertThatThrownBy(() -> ConstraintNames.of(null))
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }

    /**
     * Builds the error MySQL raises for a duplicate key on {@code constraint}.
     *
     * @param constraint the unique index
     * @return the error
     */
    private static SQLException duplicateKey(String constraint) {
        return new SQLIntegrityConstraintViolationException(String.format(MYSQL_DUPLICATE_KEY, VALUE, constraint),
                SQL_STATE_CONSTRAINT, MYSQL_DUPLICATE_KEY_CODE);
    }
}
