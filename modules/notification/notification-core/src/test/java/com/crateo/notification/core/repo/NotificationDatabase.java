package com.crateo.notification.core.repo;

import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_CORE_PACKAGE;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_MODULE;

import com.crateo.notification.core.entity.EmailDelivery;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;

/**
 * The one notification {@code ModuleDatabase} every notification repository integration test shares, started on
 * first use.
 */
final class NotificationDatabase {

    private static final List<Class<?>> ENTITIES_CHILDREN_FIRST = List.of(EmailDelivery.class);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(NOTIFICATION_MODULE, NOTIFICATION_CORE_PACKAGE, ENTITIES_CHILDREN_FIRST);

    /**
     * Not instantiable.
     */
    private NotificationDatabase() {
    }

    /**
     * Returns the shared notification database, starting it on first use.
     *
     * @return the database
     */
    static ModuleDatabase get() {
        return INSTANCE;
    }
}
