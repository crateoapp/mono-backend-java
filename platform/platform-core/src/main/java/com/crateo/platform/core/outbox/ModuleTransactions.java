package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.CoreConstants.MSG_NO_MODULE_TRANSACTION;

import javax.sql.DataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Checks that a write runs inside a transaction of the module that owns {@code dataSource}, so an outbox row or a
 * processed marker always commits or rolls back with the business change. Without the check a write outside any
 * transaction would autocommit on its own, and one inside another module's transaction would use a different
 * connection; both break "the event exists if and only if the change committed".
 */
final class ModuleTransactions {

    /**
     * Not instantiable.
     */
    private ModuleTransactions() {
    }

    /**
     * Throws unless a real transaction is active and bound to {@code dataSource}, which the module's
     * {@code JpaTransactionManager} does for every transaction it starts.
     *
     * @param module     the module, for the message
     * @param dataSource the module's pool
     * @throws IllegalStateException when no transaction of the module is active
     */
    static void requireActive(String module, DataSource dataSource) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.hasResource(dataSource)) {
            throw new IllegalStateException(String.format(MSG_NO_MODULE_TRANSACTION, module));
        }
    }
}
