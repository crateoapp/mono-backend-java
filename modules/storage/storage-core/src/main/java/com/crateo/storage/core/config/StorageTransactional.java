package com.crateo.storage.core.config;

import static com.crateo.storage.core.constant.StorageConstants.STORAGE_TRANSACTION_MANAGER;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.core.annotation.AliasFor;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code @Transactional} bound to the storage module's transaction manager. Use this in the storage module instead of
 * a plain {@code @Transactional}: with one transaction manager per module and none of them primary, a plain one fails
 * on its first call rather than silently using another module's database.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Transactional(transactionManager = STORAGE_TRANSACTION_MANAGER)
public @interface StorageTransactional {

    /**
     * Marks the transaction read-only; use {@code true} for queries.
     *
     * @return {@code true} for a read-only transaction
     */
    @AliasFor(annotation = Transactional.class, attribute = "readOnly")
    boolean readOnly() default false;

    /**
     * The isolation level for this transaction; {@code Isolation.DEFAULT} keeps the pool's {@code READ_COMMITTED}.
     *
     * @return the isolation level
     */
    @AliasFor(annotation = Transactional.class, attribute = "isolation")
    Isolation isolation() default Isolation.DEFAULT;
}
