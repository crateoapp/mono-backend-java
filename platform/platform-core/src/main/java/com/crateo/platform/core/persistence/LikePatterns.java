package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_TEXT;
import static com.crateo.platform.core.persistence.PersistenceConstants.LIKE_ANY_CHAR;
import static com.crateo.platform.core.persistence.PersistenceConstants.LIKE_ANY_STRING;
import static com.crateo.platform.core.persistence.PersistenceConstants.LIKE_ESCAPE;

import com.crateo.platform.contracts.Guards;
import java.util.Arrays;
import org.apache.commons.lang3.StringUtils;

/**
 * Builds {@code LIKE} patterns from user text, so the text matches literally. A query uses the result with
 * {@code LIKE :pattern ESCAPE '!'}.
 */
public final class LikePatterns {

    private static final String[] SPECIAL = {LIKE_ESCAPE, LIKE_ANY_STRING, LIKE_ANY_CHAR};
    private static final String[] ESCAPED = Arrays.stream(SPECIAL).map(LIKE_ESCAPE::concat).toArray(String[]::new);

    /**
     * Not instantiable.
     */
    private LikePatterns() {
    }

    /**
     * Returns a pattern that matches the values that start with {@code text}, ignoring surrounding whitespace.
     * {@code %}, {@code _} and the escape character in {@code text} match themselves. A prefix pattern can use an
     * index on the column. O(n) in the length of {@code text}.
     *
     * @param text the text the value must start with
     * @return the pattern, with the escape character {@code LIKE_ESCAPE}
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code text} is null
     */
    public static String startsWith(String text) {
        Guards.requireNonNull(text, FIELD_TEXT);
        return StringUtils.replaceEach(text.trim(), SPECIAL, ESCAPED) + LIKE_ANY_STRING;
    }
}
