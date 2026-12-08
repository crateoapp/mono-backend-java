package com.crateo.verification.core;

/**
 * Constants private to the verification module. Names carry the {@code VERIFICATION_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class VerificationConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String VERIFICATION_MODULE = "verification";
    public static final String VERIFICATION_CORE_PACKAGE = "com.crateo.verification.core";
    public static final String VERIFICATION_DATA_SOURCE = "verificationDataSource";
    public static final String VERIFICATION_LIQUIBASE = "verificationLiquibase";
    public static final String VERIFICATION_ENTITY_MANAGER_FACTORY = "verificationEntityManagerFactory";
    public static final String VERIFICATION_TRANSACTION_MANAGER = "verificationTransactionManager";
    public static final String VERIFICATION_COMMAND_IDEMPOTENCY = "verificationCommandIdempotency";

    /**
     * Not instantiable.
     */
    private VerificationConstants() {
    }
}
