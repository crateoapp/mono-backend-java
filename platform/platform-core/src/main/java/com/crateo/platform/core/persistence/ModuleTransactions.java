package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import javax.sql.DataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Checks that a write runs inside a transaction of the module that owns {@code dataSource}, so an outbox row, a
 * processed marker or an idempotency record always commits or rolls back with the business change. Without the check
 * a write outside any transaction would autocommit on its own, and one inside another module's transaction would use
 * a different connection; both break "the record exists if and only if the change committed". Static, so the
 * constraints are documentation; callers check their own arguments first.
 */
public final class ModuleTransactions {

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
    public static void requireActive(@NotBlank String module, @NotNull DataSource dataSource) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.hasResource(dataSource)) {
            throw new IllegalStateException(String.format(MSG_NO_MODULE_TRANSACTION, module));
        }
    }
}
