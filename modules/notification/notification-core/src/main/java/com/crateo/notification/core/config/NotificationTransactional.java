package com.crateo.notification.core.config;

import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_TRANSACTION_MANAGER;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.core.annotation.AliasFor;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code @Transactional} bound to the notification module's transaction manager. Use this in the notification module
 * instead of a plain {@code @Transactional}: with one transaction manager per module and none of them primary, a plain
 * one fails on its first call (no unique transaction manager) rather than silently using another module's database.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Transactional(transactionManager = NOTIFICATION_TRANSACTION_MANAGER)
public @interface NotificationTransactional {

    /**
     * Marks the transaction read-only; use {@code true} for queries.
     *
     * @return {@code true} for a read-only transaction
     */
    @AliasFor(annotation = Transactional.class, attribute = "readOnly")
    boolean readOnly() default false;

    /**
     * The isolation level for this transaction. {@code Isolation.DEFAULT} keeps the pool's {@code READ_COMMITTED},
     * which suits almost every case. It applies only when this annotation starts the transaction: a method that joins
     * an existing transaction runs at that transaction's level. Hibernate's dialect sets the level on the connection
     * at the start and resets it before the connection returns to the pool. To guard one row (stock balance, invoice
     * counter), lock it with {@code SELECT ... FOR UPDATE} or {@code @Version} instead of raising the level:
     * {@code REPEATABLE_READ} brings back MySQL's gap locks and {@code SERIALIZABLE} makes every read a locking read.
     *
     * @return the isolation level
     */
    @AliasFor(annotation = Transactional.class, attribute = "isolation")
    Isolation isolation() default Isolation.DEFAULT;
}
