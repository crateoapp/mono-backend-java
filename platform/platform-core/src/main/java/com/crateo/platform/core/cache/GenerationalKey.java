package com.crateo.platform.core.cache;

import static com.crateo.platform.core.cache.CacheConstants.FIELD_KEY;
import static com.crateo.platform.core.cache.CacheConstants.GENERATIONAL_KEY_PATTERN;
import static com.crateo.platform.core.cache.CacheConstants.GENERATIONAL_KEY_REGEX;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * A key for {@code GenerationalCachingTemplateService}: {@code crateo:<module>:cache:<key>}, built with its
 * {@code getGenerationalKey}. That service takes only this type, and {@code CachingTemplateService} refuses any key
 * with the {@code cache} segment, so one key can't be used with both. Glob characters ({@code * ? [ ]}) are refused:
 * only {@code removeByPattern} takes a glob.
 *
 * @param value the full key
 */
public record GenerationalKey(@NotBlank @Pattern(regexp = GENERATIONAL_KEY_REGEX) String value) {

    /**
     * Checks {@code value}. Bean Validation doesn't run when a record is built, so these checks make sure no invalid
     * {@code GenerationalKey} exists.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is blank, not of the form
     *                         {@code crateo:<module>:cache:<key>}, has a glob character, or ends in a {@code gen}
     *                         segment, which would make it another key's generation counter
     */
    public GenerationalKey {
        Guards.requireNotBlank(value, FIELD_KEY);
        Guards.requireMatches(value, GENERATIONAL_KEY_PATTERN, FIELD_KEY);
    }
}
