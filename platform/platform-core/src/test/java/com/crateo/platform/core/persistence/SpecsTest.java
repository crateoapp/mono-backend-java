package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.ACTIVE_ATTRIBUTE;
import static com.crateo.platform.core.persistence.PersistenceConstants.ID_ATTRIBUTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.jpa.domain.Specification;

/**
 * Tests {@code Specs}: the ID-range condition, an equality condition only for a non-null value, and the guards.
 */
@SuppressWarnings("unchecked")
class SpecsTest {

    private final Root<Object> root = mock(Root.class);
    private final CriteriaQuery<?> criteria = mock(CriteriaQuery.class);
    private final CriteriaBuilder builder = mock(CriteriaBuilder.class);
    private final Path<Object> path = mock(Path.class);
    private final Predicate lowerPredicate = mock(Predicate.class);
    private final Predicate upperPredicate = mock(Predicate.class);
    private final Predicate combinedPredicate = mock(Predicate.class);

    /**
     * Verifies {@code idWithin} keeps the IDs strictly above the lower bound and strictly below the upper bound.
     */
    @Test
    void idWithinBoundsIdStrictly() {
        IdRange range = new IdRange(Ids.newId(), Ids.newId());
        Path<UUID> idPath = mock(Path.class);
        when(root.<UUID>get(ID_ATTRIBUTE)).thenReturn(idPath);
        when(builder.greaterThan(idPath, range.lower())).thenReturn(lowerPredicate);
        when(builder.lessThan(idPath, range.upper())).thenReturn(upperPredicate);
        when(builder.and(lowerPredicate, upperPredicate)).thenReturn(combinedPredicate);

        Predicate predicate = Specs.idWithin(range).toPredicate(root, criteria, builder);

        assertThat(predicate).isSameAs(combinedPredicate);
    }

    /**
     * Verifies {@code equalTo} with a value compares the attribute to it.
     */
    @Test
    void equalToMatchesValue() {
        when(root.get(ACTIVE_ATTRIBUTE)).thenReturn(path);
        when(builder.equal(path, Boolean.TRUE)).thenReturn(combinedPredicate);

        Predicate predicate = Specs.equalTo(ACTIVE_ATTRIBUTE, Boolean.TRUE).toPredicate(root, criteria, builder);

        assertThat(predicate).isSameAs(combinedPredicate);
    }

    /**
     * Verifies {@code equalTo} with a {@code null} value adds no condition and never touches the query.
     */
    @Test
    void equalToNullIsUnrestricted() {
        Specification<Object> specification = Specs.equalTo(ACTIVE_ATTRIBUTE, null);

        assertThat(specification.toPredicate(root, criteria, builder)).isNull();
        verifyNoInteractions(root, builder);
    }

    /**
     * Verifies {@code atLeast} and {@code before} compare the attribute inclusively and exclusively, and add no
     * condition for a {@code null} value.
     */
    @Test
    void atLeastAndBeforeCompareTheAttribute() {
        Path<Integer> attributePath = mock(Path.class);
        when(root.<Integer>get(ACTIVE_ATTRIBUTE)).thenReturn(attributePath);
        when(builder.greaterThanOrEqualTo(attributePath, 5)).thenReturn(lowerPredicate);
        when(builder.lessThan(attributePath, 9)).thenReturn(upperPredicate);

        assertThat(Specs.<Object, Integer>atLeast(ACTIVE_ATTRIBUTE, 5).toPredicate(root, criteria, builder))
                .isSameAs(lowerPredicate);
        assertThat(Specs.<Object, Integer>before(ACTIVE_ATTRIBUTE, 9).toPredicate(root, criteria, builder))
                .isSameAs(upperPredicate);
        assertThat(Specs.<Object, Integer>atLeast(ACTIVE_ATTRIBUTE, null).toPredicate(root, criteria, builder))
                .isNull();
        assertThat(Specs.<Object, Integer>before(ACTIVE_ATTRIBUTE, null).toPredicate(root, criteria, builder))
                .isNull();
    }

    /**
     * Verifies {@code atLeast} and {@code before} reject a blank attribute with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void atLeastAndBeforeRejectBlankAttribute() {
        expectValidationFailure(() -> Specs.<Object, Integer>atLeast(" ", 1));
        expectValidationFailure(() -> Specs.<Object, Integer>before(" ", 1));
    }

    /**
     * Verifies {@code idWithin} rejects a {@code null} range with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void idWithinRejectsNullRange() {
        expectValidationFailure(() -> Specs.idWithin(null));
    }

    /**
     * Verifies {@code equalTo} rejects a blank attribute with {@code COMMON_VALIDATION_FAILED}.
     *
     * @param attribute the blank attribute
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void equalToRejectsBlankAttribute(String attribute) {
        expectValidationFailure(() -> Specs.equalTo(attribute, Boolean.TRUE));
    }

    /**
     * Asserts {@code call} fails with a {@code CrateoException} carrying {@code COMMON_VALIDATION_FAILED}.
     *
     * @param call the call with an invalid argument
     */
    private static void expectValidationFailure(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }
}
