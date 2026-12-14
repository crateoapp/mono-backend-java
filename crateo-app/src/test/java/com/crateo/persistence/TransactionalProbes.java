package com.crateo.persistence;

import com.crateo.ai.core.persistence.AiTransactional;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.customer.core.config.CustomerTransactional;
import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.notification.core.config.NotificationTransactional;
import com.crateo.order.core.persistence.OrderTransactional;
import com.crateo.report.core.persistence.ReportTransactional;
import com.crateo.storage.core.config.StorageTransactional;
import com.crateo.transaction.core.persistence.TransactionTransactional;
import com.crateo.verification.core.config.VerificationTransactional;
import org.springframework.transaction.annotation.Isolation;

/**
 * One method per module, each annotated with that module's {@code @<Module>Transactional} set to
 * {@code readOnly = true} and {@code REPEATABLE_READ}. Each method is named after its module, so a test can look it
 * up and check that the attributes reach the underlying {@code @Transactional}.
 */
final class TransactionalProbes {

    /**
     * Not instantiable: only the method annotations are read.
     */
    private TransactionalProbes() {
    }

    /**
     * Carries {@code @AuthTransactional} with non-default attributes.
     */
    @AuthTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void auth() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @CustomerTransactional} with non-default attributes.
     */
    @CustomerTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void customer() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @OrderTransactional} with non-default attributes.
     */
    @OrderTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void order() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @InventoryTransactional} with non-default attributes.
     */
    @InventoryTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void inventory() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @TransactionTransactional} with non-default attributes.
     */
    @TransactionTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void transaction() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @ReportTransactional} with non-default attributes.
     */
    @ReportTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void report() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @AiTransactional} with non-default attributes.
     */
    @AiTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void ai() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @NotificationTransactional} with non-default attributes.
     */
    @NotificationTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void notification() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @VerificationTransactional} with non-default attributes.
     */
    @VerificationTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void verification() {
        /* Never called: only the annotation is read. */
    }

    /**
     * Carries {@code @StorageTransactional} with non-default attributes.
     */
    @StorageTransactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    void storage() {
        /* Never called: only the annotation is read. */
    }
}
