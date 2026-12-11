/**
 * VerificationModule's configuration: its database wiring (pool, Liquibase, {@code EntityManagerFactory} and
 * transaction manager for {@code crateo_verification}), {@code @VerificationTransactional}, its settings and the
 * random source for tokens. Non-null by default, exceptions marked {@code @Nullable}.
 */
@NullMarked
package com.crateo.verification.core.config;

import org.jspecify.annotations.NullMarked;
