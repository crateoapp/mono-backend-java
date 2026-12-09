package com.crateo.platform.core.retention;

import javax.sql.DataSource;

/**
 * The shared base of a module's components that write a {@code RetainedTable}: holds the module, its pool and the
 * table, so each component only passes them to this constructor.
 *
 * <p>The accessors must stay non-final. The subclasses are {@code @Validated} beans, so Spring proxies them by
 * subclassing, and the proxy is built without running a constructor, so its own fields are null. A non-final accessor
 * is passed through to the real object; a final one would run on the proxy and return null.
 */
public abstract class AbstractRetainedRecords implements RetainedRecords {

    private final String module;
    private final DataSource dataSource;
    private final RetainedTable retainedTable;

    /**
     * Stores the module, its pool and the table the subclass writes.
     *
     * @param module        the module, e.g. {@code order}
     * @param dataSource    the module's pool, whose transaction every write must join
     * @param retainedTable the table the subclass writes
     */
    protected AbstractRetainedRecords(String module, DataSource dataSource, RetainedTable retainedTable) {
        this.module = module;
        this.dataSource = dataSource;
        this.retainedTable = retainedTable;
    }

    @Override
    public String module() {
        return module;
    }

    @Override
    public DataSource dataSource() {
        return dataSource;
    }

    @Override
    public RetainedTable retainedTable() {
        return retainedTable;
    }
}
