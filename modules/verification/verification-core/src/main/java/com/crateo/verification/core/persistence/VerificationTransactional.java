package com.crateo.verification.core.persistence;

import static com.crateo.verification.core.VerificationConstants.VERIFICATION_TRANSACTION_MANAGER;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.core.annotation.AliasFor;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code @Transactional} bound to the verification module's transaction manager. Use this in the verification module
 * instead of a plain {@code @Transactional}: with one transaction manager per module and none of them primary, a plain
 * one fails on its first call (no unique transaction manager) rather than silently using another module's database.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Transactional(transactionManager = VERIFICATION_TRANSACTION_MANAGER)
public @interface VerificationTransactional {

    /**
     * Marks the transaction read-only; use {@code true} for queries.
     *
     * @return {@code true} for a read-only transaction
     */
    @AliasFor(annotation = Transactional.class, attribute = "readOnly")
    boolean readOnly() default false;
}
