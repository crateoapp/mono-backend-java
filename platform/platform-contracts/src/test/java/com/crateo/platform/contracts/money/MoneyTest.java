package com.crateo.platform.contracts.money;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertCrateoFailure;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_FACTOR;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_OTHER;
import static com.crateo.platform.contracts.money.MoneyConstants.MSG_CURRENCY_MISMATCH;
import static com.crateo.platform.contracts.money.MoneyConstants.MSG_UNKNOWN_CURRENCY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code Money}: currency validation, exact integer arithmetic in kobo, overflow detection,
 * currency-mismatch rejection and banker's rounding for fractional factors such as VAT.
 */
class MoneyTest {

    private static final String NGN = "NGN";
    private static final String USD = "USD";
    private static final long AMOUNT = 150_000L;
    private static final long OTHER_AMOUNT = 50_000L;
    private static final long QUANTITY = 3L;
    private static final long DOUBLE = 2L;

    /**
     * Verifies {@code of} keeps the minor units and currency.
     */
    @Test
    void ofKeepsMinorUnitsAndCurrency() {
        Money money = Money.of(AMOUNT, NGN);

        assertThat(money.minor()).isEqualTo(AMOUNT);
        assertThat(money.currency()).isEqualTo(NGN);
    }

    /**
     * Verifies {@code zero} is zero, neither positive nor negative.
     */
    @Test
    void zeroIsZero() {
        Money zero = Money.zero(NGN);

        assertThat(zero.minor()).isZero();
        assertThat(zero.isZero()).isTrue();
        assertThat(zero.isPositive()).isFalse();
        assertThat(zero.isNegative()).isFalse();
    }

    /**
     * Verifies two amounts with the same minor units and currency are equal values.
     */
    @Test
    void sameAmountAndCurrencyAreEqual() {
        assertThat(Money.of(AMOUNT, NGN))
                .isEqualTo(Money.of(AMOUNT, NGN))
                .hasSameHashCodeAs(Money.of(AMOUNT, NGN))
                .isNotEqualTo(Money.of(AMOUNT, USD));
    }

    /**
     * Verifies a {@code null}, empty or whitespace currency is rejected with {@code MSG_BLANK}.
     *
     * @param currency the blank currency
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void rejectsBlankCurrency(String currency) {
        assertValidationFailure(() -> Money.of(AMOUNT, currency), String.format(MSG_BLANK, FIELD_CURRENCY));
    }

    /**
     * Verifies a currency that is not an upper-case ISO 4217 code is rejected and the JDK's exception kept as cause.
     *
     * @param currency the invalid code
     */
    @ParameterizedTest
    @ValueSource(strings = {"ngn", "NAIRA", "ZZZ", "N1"})
    void rejectsUnknownCurrency(String currency) {
        CrateoException exception = assertValidationFailure(() -> Money.of(AMOUNT, currency),
                String.format(MSG_UNKNOWN_CURRENCY, currency));

        assertThat(exception).hasCauseInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Verifies {@code plus} and {@code minus} return new values and leave the operands unchanged.
     */
    @Test
    void plusAndMinusAreExactAndImmutable() {
        Money amount = Money.of(AMOUNT, NGN);
        Money other = Money.of(OTHER_AMOUNT, NGN);

        assertThat(amount.plus(other)).isEqualTo(Money.of(AMOUNT + OTHER_AMOUNT, NGN));
        assertThat(amount.minus(other)).isEqualTo(Money.of(AMOUNT - OTHER_AMOUNT, NGN));
        assertThat(other.minus(amount).isNegative()).isTrue();
        assertThat(amount).isEqualTo(Money.of(AMOUNT, NGN));
    }

    /**
     * Verifies {@code negate} and {@code times(long)} are exact.
     */
    @Test
    void negateAndTimesQuantityAreExact() {
        Money amount = Money.of(AMOUNT, NGN);

        assertThat(amount.negate()).isEqualTo(Money.of(-AMOUNT, NGN));
        assertThat(amount.times(QUANTITY)).isEqualTo(Money.of(AMOUNT * QUANTITY, NGN));
    }

    /**
     * Verifies {@code times(BigDecimal)} rounds half to even to the kobo, e.g. 7.5% VAT on {@code 100} kobo is
     * {@code 8} but on {@code 300} kobo is {@code 22}.
     *
     * @param minor    the starting amount in kobo
     * @param factor   the multiplier
     * @param expected the expected amount in kobo
     */
    @ParameterizedTest(name = "{0} x {1} = {2}")
    @CsvSource({
        "5, 0.5, 2",
        "15, 0.5, 8",
        "-5, 0.5, -2",
        "-15, 0.5, -8",
        "100, 0.075, 8",
        "300, 0.075, 22",
        "1000, 0.075, 75",
        "1333, 0.075, 100",
        "7, 1, 7"
    })
    void timesFactorRoundsHalfEven(long minor, BigDecimal factor, long expected) {
        assertThat(Money.of(minor, NGN).times(factor)).isEqualTo(Money.of(expected, NGN));
    }

    /**
     * Verifies {@code times(BigDecimal)} rejects a {@code null} factor.
     */
    @Test
    void timesRejectsNullFactor() {
        Money amount = Money.of(AMOUNT, NGN);

        assertValidationFailure(() -> amount.times(null), String.format(MSG_REQUIRED, FIELD_FACTOR));
    }

    /**
     * Verifies every operation that could overflow a {@code long} throws instead of wrapping around.
     */
    @Test
    void overflowThrowsInsteadOfWrapping() {
        Money max = Money.of(Long.MAX_VALUE, NGN);
        Money min = Money.of(Long.MIN_VALUE, NGN);
        Money one = Money.of(1L, NGN);
        BigDecimal doubleFactor = BigDecimal.valueOf(DOUBLE);

        assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> max.plus(one));
        assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> min.minus(one));
        assertThatExceptionOfType(ArithmeticException.class).isThrownBy(min::negate);
        assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> max.times(DOUBLE));
        assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> max.times(doubleFactor));
    }

    /**
     * Verifies {@code plus}, {@code minus} and {@code isGreaterThan} refuse to combine different currencies.
     */
    @Test
    void rejectsMixedCurrencies() {
        Money naira = Money.of(AMOUNT, NGN);
        Money dollars = Money.of(AMOUNT, USD);
        String detail = String.format(MSG_CURRENCY_MISMATCH, NGN, USD);

        assertCrateoFailure(() -> naira.plus(dollars), CommonErrorCode.CURRENCY_MISMATCH, detail);
        assertCrateoFailure(() -> naira.minus(dollars), CommonErrorCode.CURRENCY_MISMATCH, detail);
        assertCrateoFailure(() -> naira.isGreaterThan(dollars), CommonErrorCode.CURRENCY_MISMATCH, detail);
    }

    /**
     * Verifies {@code plus}, {@code minus} and {@code isGreaterThan} reject a {@code null} operand.
     */
    @Test
    void rejectsNullOperand() {
        Money naira = Money.of(AMOUNT, NGN);
        String detail = String.format(MSG_REQUIRED, FIELD_OTHER);

        assertValidationFailure(() -> naira.plus(null), detail);
        assertValidationFailure(() -> naira.minus(null), detail);
        assertValidationFailure(() -> naira.isGreaterThan(null), detail);
    }

    /**
     * Verifies {@code isGreaterThan} is strict.
     */
    @Test
    void isGreaterThanIsStrict() {
        Money amount = Money.of(AMOUNT, NGN);

        assertThat(amount.isGreaterThan(Money.of(OTHER_AMOUNT, NGN))).isTrue();
        assertThat(amount.isGreaterThan(Money.of(AMOUNT, NGN))).isFalse();
        assertThat(Money.of(OTHER_AMOUNT, NGN).isGreaterThan(amount)).isFalse();
    }

    /**
     * Verifies the sign predicates.
     */
    @Test
    void signPredicates() {
        assertThat(Money.of(AMOUNT, NGN).isPositive()).isTrue();
        assertThat(Money.of(-AMOUNT, NGN).isNegative()).isTrue();
        assertThat(Money.of(AMOUNT, NGN).isZero()).isFalse();
    }
}
