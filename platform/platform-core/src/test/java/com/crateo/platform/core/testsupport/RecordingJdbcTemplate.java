package com.crateo.platform.core.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A {@code JdbcTemplate} that records every {@code update} instead of running it, and can be told to fail, so the
 * JDBC repositories can be unit-tested without a database.
 */
public final class RecordingJdbcTemplate extends JdbcTemplate {

    private final List<Update> updates = new ArrayList<>();
    private @Nullable RuntimeException failure;

    /**
     * Records the statement and its arguments, then throws the configured failure, if any.
     *
     * @param sql  the statement
     * @param args its arguments
     * @return {@code 1}, one row affected
     */
    @Override
    public int update(String sql, @Nullable Object... args) {
        updates.add(new Update(sql, Arrays.asList(args)));
        if (Objects.nonNull(failure)) {
            throw failure;
        }
        return 1;
    }

    /**
     * Records each row of the batch as one update, then throws the configured failure, if any.
     *
     * @param sql       the statement
     * @param batchArgs the arguments of each row
     * @return one affected row per batch row
     */
    @Override
    public int[] batchUpdate(String sql, List<? extends Object[]> batchArgs) {
        batchArgs.forEach(args -> update(sql, args));
        int[] affected = new int[batchArgs.size()];
        Arrays.fill(affected, 1);
        return affected;
    }

    /**
     * Makes every later {@code update} throw {@code exception}, as the database would.
     *
     * @param exception the exception to throw
     */
    public void failWith(RuntimeException exception) {
        this.failure = exception;
    }

    /**
     * Returns the only recorded update, asserting there was exactly one.
     *
     * @return the update
     */
    public Update single() {
        assertThat(updates).hasSize(1);
        return updates.getFirst();
    }

    /**
     * Returns every recorded update.
     *
     * @return the updates, in order
     */
    public List<Update> updates() {
        return updates;
    }

    /**
     * One recorded {@code update} call.
     *
     * @param sql  the statement
     * @param args its arguments, in order
     */
    public record Update(String sql, List<@Nullable Object> args) {
    }
}
