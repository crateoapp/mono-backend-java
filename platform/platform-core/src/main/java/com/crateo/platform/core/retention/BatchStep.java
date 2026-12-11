package com.crateo.platform.core.retention;

/**
 * One batch of a {@code BatchedCleanupJob} task: changes (usually deletes) up to {@code limit} rows and says how many
 * it changed. A batch that changes fewer than {@code limit} rows ends the task, so the step must change rows oldest
 * first along an index and never report more than it changed.
 */
@FunctionalInterface
public interface BatchStep {

    /**
     * Changes up to {@code limit} rows, in its own short transaction.
     *
     * @param limit the most rows to change
     * @return the rows changed, from zero to {@code limit}
     * @throws org.springframework.dao.DataAccessException when the database fails
     */
    int apply(int limit);
}
