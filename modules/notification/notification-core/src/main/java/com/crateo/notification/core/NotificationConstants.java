package com.crateo.notification.core;

/**
 * Constants private to the notification module. Names carry the {@code NOTIFICATION_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class NotificationConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String NOTIFICATION_MODULE = "notification";
    public static final String NOTIFICATION_CORE_PACKAGE = "com.crateo.notification.core";
    public static final String NOTIFICATION_DATA_SOURCE = "notificationDataSource";
    public static final String NOTIFICATION_LIQUIBASE = "notificationLiquibase";
    public static final String NOTIFICATION_ENTITY_MANAGER_FACTORY = "notificationEntityManagerFactory";
    public static final String NOTIFICATION_TRANSACTION_MANAGER = "notificationTransactionManager";
    public static final String NOTIFICATION_PROCESSED_EVENTS = "notificationProcessedEvents";

    /**
     * Not instantiable.
     */
    private NotificationConstants() {
    }
}
