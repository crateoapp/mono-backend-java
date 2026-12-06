package com.crateo.platform.core.persistence;

import java.util.concurrent.atomic.AtomicReference;
import liquibase.analytics.configuration.AnalyticsArgs;
import liquibase.change.custom.CustomTaskChange;
import liquibase.database.Database;
import liquibase.exception.ValidationErrors;
import liquibase.resource.ResourceAccessor;
import org.jspecify.annotations.Nullable;

/**
 * Liquibase custom change used only by the test changelog: while the changelog runs, it records the value of
 * {@code liquibase.analytics.enabled} in the current Liquibase {@code Scope}, so the test can prove
 * {@code AnalyticsDisabledSpringLiquibase} switched analytics off for the run.
 */
public class AnalyticsProbeChange implements CustomTaskChange {

    private static final String CONFIRMATION = "Recorded analytics setting";
    private static final AtomicReference<@Nullable Boolean> OBSERVED = new AtomicReference<>();

    /**
     * Returns the analytics setting seen during the last run, or {@code null} when the probe has not run.
     *
     * @return the observed {@code liquibase.analytics.enabled} value
     */
    static @Nullable Boolean observed() {
        return OBSERVED.get();
    }

    /**
     * Records the current {@code liquibase.analytics.enabled} value.
     *
     * @param database the target database (unused)
     */
    @Override
    public void execute(Database database) {
        OBSERVED.set(AnalyticsArgs.ENABLED.getCurrentValue());
    }

    @Override
    public String getConfirmationMessage() {
        return CONFIRMATION;
    }

    @Override
    public void setUp() {
        /* Nothing to prepare: the probe only reads the current scope. */
    }

    @Override
    public void setFileOpener(ResourceAccessor resourceAccessor) {
        /* Reads no files. */
    }

    @Override
    public ValidationErrors validate(Database database) {
        return new ValidationErrors();
    }
}
