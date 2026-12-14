/**
 * StorageModule's configuration: its database wiring (pool, Liquibase, {@code EntityManagerFactory} and transaction
 * manager for {@code crateo_storage}), {@code @StorageTransactional}, its settings and the S3 client. Non-null by
 * default, exceptions marked {@code @Nullable}.
 */
@NullMarked
package com.crateo.storage.core.config;

import org.jspecify.annotations.NullMarked;
