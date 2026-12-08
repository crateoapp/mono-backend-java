package com.crateo.platform.core.retention;

import static com.crateo.platform.core.CoreConstants.FIELD_DATA_SOURCE;
import static com.crateo.platform.core.CoreConstants.FIELD_MODULE;
import static com.crateo.platform.core.retention.RetentionConstants.FIELD_RETAINED_TABLE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import javax.sql.DataSource;

/**
 * The shared base of a module's components that write a {@code RetainedTable}: holds and checks the module, its pool
 * and the table, so each component only passes them to this constructor.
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
     * Checks and stores the module, its pool and the table the subclass writes.
     *
     * @param module        the module, e.g. {@code order}
     * @param dataSource    the module's pool, whose transaction every write must join
     * @param retainedTable the table the subclass writes
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank, or
     *                         {@code dataSource} or {@code retainedTable} is null
     */
    protected AbstractRetainedRecords(@NotBlank String module, @NotNull DataSource dataSource,
                                      @NotNull RetainedTable retainedTable) {
        Guards.requireNotBlank(module, FIELD_MODULE);
        Guards.requireNonNull(dataSource, FIELD_DATA_SOURCE);
        Guards.requireNonNull(retainedTable, FIELD_RETAINED_TABLE);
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
