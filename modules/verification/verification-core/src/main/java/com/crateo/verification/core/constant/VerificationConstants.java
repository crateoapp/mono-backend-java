package com.crateo.verification.core.constant;

/**
 * Constants shared across the verification module: its persistence wiring (names prefixed {@code VERIFICATION_} so
 * they never clash with another module's or the platform's when statically imported), its settings prefix and its
 * adapter selection. Columns shared with other modules' tables are in {@code PersistenceConstants},
 * {@code MODE_LOCAL} in {@code CoreConstants}. Feature constants live next to their feature, e.g.
 * {@code ChallengeConstants}.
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

    /* ---------- Settings ---------- */
    public static final String VERIFICATION_PROPERTIES_PREFIX = "crateo.verification";

    /* ---------- Adapter selection ---------- */
    /** Selects the verification module's port adapters; {@code local} (the default) runs them in this process. */
    public static final String VERIFICATION_MODE_PROPERTY = "crateo.modules.verification.mode";

    /**
     * Not instantiable.
     */
    private VerificationConstants() {
    }
}
