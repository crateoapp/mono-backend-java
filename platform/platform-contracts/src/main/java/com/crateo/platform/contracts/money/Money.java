package com.crateo.platform.contracts.money;

import static com.crateo.platform.contracts.money.MoneyConstants.CURRENCY_CODE_REGEX;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_FACTOR;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_OTHER;
import static com.crateo.platform.contracts.money.MoneyConstants.MINOR_UNIT_SCALE;
import static com.crateo.platform.contracts.money.MoneyConstants.MONEY_ROUNDING;
import static com.crateo.platform.contracts.money.MoneyConstants.MSG_CURRENCY_MISMATCH;
import static com.crateo.platform.contracts.money.MoneyConstants.MSG_UNKNOWN_CURRENCY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.Currency;

/**
 * An amount of money in minor units (kobo for {@code NGN}) with an ISO 4217 currency code.
 * Never a float: arithmetic is exact on {@code long} and throws {@link ArithmeticException} on overflow
 * instead of wrapping. Amounts in different currencies are never combined.
 *
 * @param minor    the amount in minor units; may be negative (e.g. a reversal)
 * @param currency the upper-case ISO 4217 code, e.g. {@code NGN}
 */
public record Money(
    long minor,

    @NotBlank @Pattern(regexp = CURRENCY_CODE_REGEX)
    String currency
) {

    /**
     * Validates the record: {@code currency} must be a known upper-case ISO 4217 code.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code currency} is blank or unknown
     */
    public Money {
        Guards.requireNotBlank(currency, FIELD_CURRENCY);
        requireIsoCurrency(currency);
    }

    /**
     * Creates an amount of {@code minor} units in {@code currency}.
     *
     * @param minor    the amount in minor units
     * @param currency the ISO 4217 code
     * @return the new {@code Money}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code currency} is blank or unknown
     */
    public static Money of(long minor, @NotBlank @Pattern(regexp = CURRENCY_CODE_REGEX) String currency) {
        return new Money(minor, currency);
    }

    /**
     * Creates a zero amount in {@code currency}.
     *
     * @param currency the ISO 4217 code
     * @return zero in {@code currency}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code currency} is blank or unknown
     */
    public static Money zero(@NotBlank @Pattern(regexp = CURRENCY_CODE_REGEX) String currency) {
        return new Money(0L, currency);
    }

    /**
     * Adds {@code other} to this amount.
     *
     * @param other the amount to add, in the same currency
     * @return the sum
     * @throws CrateoException with {@code COMMON_CURRENCY_MISMATCH} when the currencies differ
     * @throws ArithmeticException when the sum overflows a {@code long}
     */
    public Money plus(@NotNull Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(minor, other.minor), currency);
    }

    /**
     * Subtracts {@code other} from this amount.
     *
     * @param other the amount to subtract, in the same currency
     * @return the difference
     * @throws CrateoException with {@code COMMON_CURRENCY_MISMATCH} when the currencies differ
     * @throws ArithmeticException when the difference overflows a {@code long}
     */
    public Money minus(@NotNull Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(minor, other.minor), currency);
    }

    /**
     * Returns this amount with its sign flipped.
     *
     * @return the negated amount
     * @throws ArithmeticException when {@code minor} is {@code Long.MIN_VALUE}
     */
    public Money negate() {
        return new Money(Math.negateExact(minor), currency);
    }

    /**
     * Multiplies this amount by a whole {@code quantity}, e.g. a unit price times base units.
     *
     * @param quantity the multiplier
     * @return the product
     * @throws ArithmeticException when the product overflows a {@code long}
     */
    public Money times(long quantity) {
        return new Money(Math.multiplyExact(minor, quantity), currency);
    }

    /**
     * Multiplies this amount by a decimal {@code factor} (e.g. a {@code 0.075} VAT rate) and rounds the
     * result to whole minor units with {@code HALF_EVEN} (banker's rounding).
     *
     * @param factor the decimal multiplier
     * @return the rounded product
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code factor} is null
     * @throws ArithmeticException when the rounded product does not fit in a {@code long}
     */
    public Money times(@NotNull BigDecimal factor) {
        Guards.requireNonNull(factor, FIELD_FACTOR);
        long product = BigDecimal.valueOf(minor)
                .multiply(factor)
                .setScale(MINOR_UNIT_SCALE, MONEY_ROUNDING)
                .longValueExact();
        return new Money(product, currency);
    }

    /**
     * Tells whether this amount is zero.
     *
     * @return {@code true} when {@code minor} is zero
     */
    public boolean isZero() {
        return minor == 0L;
    }

    /**
     * Tells whether this amount is below zero.
     *
     * @return {@code true} when {@code minor} is negative
     */
    public boolean isNegative() {
        return minor < 0L;
    }

    /**
     * Tells whether this amount is above zero.
     *
     * @return {@code true} when {@code minor} is positive
     */
    public boolean isPositive() {
        return minor > 0L;
    }

    /**
     * Tells whether this amount is greater than {@code other}.
     *
     * @param other the amount to compare with, in the same currency
     * @return {@code true} when this amount is strictly greater
     * @throws CrateoException with {@code COMMON_CURRENCY_MISMATCH} when the currencies differ
     */
    public boolean isGreaterThan(@NotNull Money other) {
        requireSameCurrency(other);
        return minor > other.minor;
    }

    /**
     * Checks that {@code other} is non-null and uses the same currency as this amount.
     *
     * @param other the amount being combined with this one
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code other} is null, or with
     *                         {@code COMMON_CURRENCY_MISMATCH} when the currencies differ
     */
    private void requireSameCurrency(Money other) {
        Guards.requireNonNull(other, FIELD_OTHER);
        if (!currency.equals(other.currency)) {
            throw new CrateoException(CommonErrorCode.CURRENCY_MISMATCH,
                    String.format(MSG_CURRENCY_MISMATCH, currency, other.currency));
        }
    }

    /**
     * Checks that {@code code} is a known ISO 4217 code. {@code Currency.getInstance} is case-sensitive,
     * so lower-case codes are rejected too.
     *
     * @param code the currency code to check
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code code} is unknown,
     *                         keeping the JDK exception as the cause
     */
    private static void requireIsoCurrency(String code) {
        try {
            Currency.getInstance(code);
        } catch (IllegalArgumentException e) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(MSG_UNKNOWN_CURRENCY, code), e);
        }
    }
}
