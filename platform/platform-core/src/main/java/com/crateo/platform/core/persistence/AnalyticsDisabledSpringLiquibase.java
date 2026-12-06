package com.crateo.platform.core.persistence;

import liquibase.Scope;
import liquibase.analytics.configuration.AnalyticsArgs;
import liquibase.exception.LiquibaseException;
import liquibase.integration.spring.SpringLiquibase;

/**
 * {@code SpringLiquibase} with Liquibase's product analytics switched off. Liquibase 5 otherwise fetches a remote
 * analytics configuration at startup and may send usage data to Liquibase. The setting is applied in a child
 * {@code Scope} around this one run, so nothing global (system properties, environment) is changed.
 */
final class AnalyticsDisabledSpringLiquibase extends SpringLiquibase {

    /**
     * Runs the changelog update, as {@code SpringLiquibase} does, inside a scope where
     * {@code liquibase.analytics.enabled} is {@code false}.
     *
     * @throws LiquibaseException when the update fails; any other exception from the scope is wrapped with its cause
     */
    @Override
    public void afterPropertiesSet() throws LiquibaseException {
        try {
            Scope.child(AnalyticsArgs.ENABLED.getKey(), Boolean.FALSE, super::afterPropertiesSet);
        } catch (LiquibaseException e) {
            throw e;
        } catch (Exception e) {
            throw new LiquibaseException(e);
        }
    }
}
