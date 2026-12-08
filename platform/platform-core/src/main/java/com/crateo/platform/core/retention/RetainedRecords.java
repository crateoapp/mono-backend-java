package com.crateo.platform.core.retention;

import javax.sql.DataSource;

/**
 * A module's component that writes one {@code RetainedTable}: its {@code OutboxWriter}, {@code ProcessedEvents} or
 * {@code CommandIdempotency}. The retention job finds every such bean, so a module whose table exists is cleaned
 * without declaring anything, and a module without the table is never asked to clean it.
 */
public interface RetainedRecords {

    /**
     * Returns the module that owns the table.
     *
     * @return the module name, e.g. {@code order}
     */
    String module();

    /**
     * Returns the module's pool, on the module's own schema.
     *
     * @return the pool
     */
    DataSource dataSource();

    /**
     * Returns the table this component writes.
     *
     * @return the table
     */
    RetainedTable retainedTable();
}
