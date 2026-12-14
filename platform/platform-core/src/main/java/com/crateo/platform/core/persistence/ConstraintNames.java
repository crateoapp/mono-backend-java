package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ERROR;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.hibernate.dialect.MySQLDialect;
import org.hibernate.exception.spi.ViolatedConstraintNameExtractor;

/**
 * Reads the name of the constraint MySQL reported as violated, with Hibernate's MySQL parser. Spring translates the
 * JDBC error itself, so the cause chain holds the {@code SQLException} but not Hibernate's own exception. Static, so
 * the constraint is documentation and the {@code Guards} check enforces it.
 */
public final class ConstraintNames {

    private static final ViolatedConstraintNameExtractor MYSQL_EXTRACTOR =
            new MySQLDialect().getViolatedConstraintNameExtractor();

    /**
     * Not instantiable.
     */
    private ConstraintNames() {
    }

    /**
     * Returns the constraint named by the first {@code SQLException} in {@code error}'s causes that names one, as
     * MySQL reports it, possibly prefixed with the table (e.g. {@code product.ux_product_business_sku}). O(d) in the
     * depth of the cause chain.
     *
     * @param error the error, usually a {@code DataIntegrityViolationException}
     * @return the constraint's name, or empty when no cause names one
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code error} is null
     */
    public static Optional<String> of(@NotNull Throwable error) {
        Guards.requireNonNull(error, FIELD_ERROR);
        return Stream.iterate(error, Objects::nonNull, Throwable::getCause)
                .filter(SQLException.class::isInstance)
                .map(cause -> MYSQL_EXTRACTOR.extractConstraintName((SQLException) cause))
                .filter(Objects::nonNull)
                .findFirst();
    }
}
