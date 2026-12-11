package com.crateo.platform.core.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code GenerationalKey}'s guard: only {@code crateo:<module>:cache:<key>} without a glob character,
 * and never ending in a {@code gen} segment, which would collide with another key's generation counter.
 */
class GenerationalKeyTest {

    /**
     * Verifies keys of the generational form are accepted as given, including a {@code gen} segment that is not the
     * last one.
     *
     * @param value the key
     */
    @ParameterizedTest
    @ValueSource(strings = {"crateo:auth:cache:access:1", "crateo:auth:cache:x", "crateo:auth:cache:gen:1",
        "crateo:auth:cache:a:generation"})
    void acceptsGenerationalForm(String value) {
        assertThat(new GenerationalKey(value).value()).isEqualTo(value);
    }

    /**
     * Verifies a missing or blank key, a key outside the generational form, one with a glob character, and one ending
     * in a {@code gen} segment are refused with {@code COMMON_VALIDATION_FAILED}.
     *
     * @param value the key
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "auth:cache:access:1", "crateo:auth:access:1", "crateo:auth:cache:",
        "crateo:cache:access:1", "crateo:a:b:cache:x", "crateo:auth:cache:*", "crateo:auth:cache:a?",
        "crateo:auth:cache:[ab]", "crateo:a*:cache:x", "crateo:auth:cache:gen", "crateo:auth:cache:access:1:gen"})
    void refusesOtherKeys(String value) {
        assertThatThrownBy(() -> new GenerationalKey(value)).isInstanceOfSatisfying(CrateoException.class,
                e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }
}
