/**
 * Per-module persistence wiring: one connection pool, {@code EntityManagerFactory}, transaction manager and
 * Liquibase run per module schema. Non-null by default, exceptions marked {@code @Nullable}.
 */
@NullMarked
package com.crateo.platform.core.persistence;

import org.jspecify.annotations.NullMarked;
