package com.crateo.platform.core.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import javax.sql.DataSource;
import liquibase.Scope;
import liquibase.exception.LiquibaseException;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.core.io.DefaultResourceLoader;

/**
 * Unit tests for the two failure paths of {@code AnalyticsDisabledSpringLiquibase.afterPropertiesSet}; no database is
 * needed. The success path is covered by
 * {@code ModulePersistenceIntegrationTest}.
 */
class AnalyticsDisabledSpringLiquibaseTest {

    private static final String CHANGELOG = "classpath:db/changelog/alpha/db.changelog-master.yaml";
    private static final String CONNECTION_REFUSED = "connection refused";
    private static final String SCOPE_FAILED = "scope failed";

    /**
     * Verifies a {@code LiquibaseException} raised by the run (here from a failed connection) is rethrown as is,
     * not wrapped a second time: the exception must originate in {@code SpringLiquibase}.
     *
     * @throws SQLException never; declared by the mocked {@code getConnection}
     */
    @Test
    void rethrowsLiquibaseFailureUnwrapped() throws SQLException {
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenThrow(new SQLException(CONNECTION_REFUSED));
        AnalyticsDisabledSpringLiquibase liquibase = liquibaseOver(dataSource);

        assertThatThrownBy(liquibase::afterPropertiesSet)
                .isInstanceOf(LiquibaseException.class)
                .satisfies(thrown -> assertThat(thrown.getStackTrace()[0].getClassName())
                        .as("created by SpringLiquibase itself, not by the wrapping catch")
                        .isEqualTo(SpringLiquibase.class.getName()))
                .hasRootCauseInstanceOf(SQLException.class)
                .hasRootCauseMessage(CONNECTION_REFUSED);
    }

    /**
     * Verifies a non-Liquibase checked exception from Liquibase's {@code Scope} (the reason the {@code catch} exists:
     * {@code Scope.child} declares {@code throws Exception}) is wrapped in a {@code LiquibaseException} that keeps it
     * as the cause. {@code Scope.child} is stubbed, because {@code SpringLiquibase} already wraps everything its own
     * run throws, so no real run reaches this path.
     */
    @Test
    void wrapsOtherScopeFailureWithCause() {
        Exception failure = new Exception(SCOPE_FAILED);
        AnalyticsDisabledSpringLiquibase liquibase = liquibaseOver(mock(DataSource.class));

        try (MockedStatic<Scope> scope = mockStatic(Scope.class)) {
            scope.when(() -> Scope.child(anyString(), any(), any(Scope.ScopedRunner.class))).thenThrow(failure);

            assertThatThrownBy(liquibase::afterPropertiesSet)
                    .isExactlyInstanceOf(LiquibaseException.class)
                    .hasCause(failure);
        }
    }

    /**
     * Builds the Liquibase bean as {@code ModulePersistenceFactory} does, over {@code dataSource}.
     *
     * @param dataSource the data source the run connects through
     * @return the configured bean
     */
    private static AnalyticsDisabledSpringLiquibase liquibaseOver(DataSource dataSource) {
        AnalyticsDisabledSpringLiquibase liquibase = new AnalyticsDisabledSpringLiquibase();
        liquibase.setDataSource(dataSource);
        liquibase.setChangeLog(CHANGELOG);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        return liquibase;
    }
}
