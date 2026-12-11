package com.crateo.notification.core.constant;

/**
 * Constants shared across the notification module: its persistence wiring (names prefixed {@code NOTIFICATION_} so
 * they never clash with another module's or the platform's when statically imported), its settings prefix and its
 * adapter selection. Columns every module shares are in {@code PersistenceConstants}, {@code MODE_LOCAL} in
 * {@code CoreConstants}. Feature constants live next to their feature, e.g. {@code EmailConstants}.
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
    public static final String NOTIFICATION_COMMAND_IDEMPOTENCY = "notificationCommandIdempotency";

    /* ---------- Settings ---------- */
    public static final String NOTIFICATION_PROPERTIES_PREFIX = "crateo.notification";

    /* ---------- Adapter selection ---------- */
    /** Selects the notification module's port adapters; {@code local} (the default) runs them in this process. */
    public static final String NOTIFICATION_MODE_PROPERTY = "crateo.modules.notification.mode";

    /**
     * Not instantiable.
     */
    private NotificationConstants() {
    }
}
