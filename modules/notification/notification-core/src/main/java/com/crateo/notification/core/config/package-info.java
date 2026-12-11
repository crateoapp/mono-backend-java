/**
 * NotificationModule's configuration: its database wiring (pool, Liquibase, {@code EntityManagerFactory} and
 * transaction manager for {@code crateo_notification}), {@code @NotificationTransactional}, its settings, the email
 * template engine and the executor that sends emails after commit. Non-null by default, exceptions marked
 * {@code @Nullable}.
 */
@NullMarked
package com.crateo.notification.core.config;

import org.jspecify.annotations.NullMarked;
