package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ATTRIBUTE;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_RANGE;
import static com.crateo.platform.core.persistence.PersistenceConstants.ID_ATTRIBUTE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Building blocks for the JPA {@code Specification}s of every module's filtered queries; a module's
 * {@code <Entity>Specs} combines them. Static, so the constraints are documentation and the {@code Guards} checks
 * enforce them.
 */
public final class Specs {

    /**
     * Not instantiable.
     */
    private Specs() {
    }

    /**
     * Matches the rows whose ID lies strictly between {@code range}'s bounds, the page {@code IdCursors.bounds} asked
     * for.
     *
     * @param range the page's ID bounds
     * @param <T>   the entity type
     * @return the condition
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code range} is null
     */
    public static <T> Specification<T> idWithin(@NotNull IdRange range) {
        Guards.requireNonNull(range, FIELD_RANGE);
        return (root, criteria, builder) -> builder.and(
                builder.greaterThan(root.<UUID>get(ID_ATTRIBUTE), range.lower()),
                builder.lessThan(root.<UUID>get(ID_ATTRIBUTE), range.upper()));
    }

    /**
     * Matches the rows whose {@code attribute} equals {@code value}, or every row when {@code value} is {@code null}.
     *
     * @param attribute the entity attribute
     * @param value     the value to match, or {@code null} for no condition
     * @param <T>       the entity type
     * @return the condition
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code attribute} is blank
     */
    public static <T> Specification<T> equalTo(@NotBlank String attribute, @Nullable Object value) {
        Guards.requireNotBlank(attribute, FIELD_ATTRIBUTE);
        if (Objects.isNull(value)) {
            return Specification.unrestricted();
        }
        return (root, criteria, builder) -> builder.equal(root.get(attribute), value);
    }

    /**
     * Matches the rows whose {@code attribute} is at or after {@code value}, or every row when {@code value} is
     * {@code null}.
     *
     * @param attribute the entity attribute, of a comparable type
     * @param value     the lower limit, inclusive, or {@code null} for no condition
     * @param <T>       the entity type
     * @param <V>       the attribute's type
     * @return the condition
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code attribute} is blank
     */
    public static <T, V extends Comparable<? super V>> Specification<T> atLeast(
            @NotBlank String attribute,
            @Nullable V value
    ) {
        Guards.requireNotBlank(attribute, FIELD_ATTRIBUTE);
        if (Objects.isNull(value)) {
            return Specification.unrestricted();
        }
        return (root, criteria, builder) -> builder.greaterThanOrEqualTo(root.<V>get(attribute), value);
    }

    /**
     * Matches the rows whose {@code attribute} is before {@code value}, or every row when {@code value} is
     * {@code null}.
     *
     * @param attribute the entity attribute, of a comparable type
     * @param value     the upper limit, exclusive, or {@code null} for no condition
     * @param <T>       the entity type
     * @param <V>       the attribute's type
     * @return the condition
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code attribute} is blank
     */
    public static <T, V extends Comparable<? super V>> Specification<T> before(
            @NotBlank String attribute,
            @Nullable V value
    ) {
        Guards.requireNotBlank(attribute, FIELD_ATTRIBUTE);
        if (Objects.isNull(value)) {
            return Specification.unrestricted();
        }
        return (root, criteria, builder) -> builder.lessThan(root.<V>get(attribute), value);
    }
}
