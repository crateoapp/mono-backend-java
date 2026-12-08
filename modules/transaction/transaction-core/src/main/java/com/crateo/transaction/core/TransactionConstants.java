package com.crateo.transaction.core;

/**
 * Constants private to the transaction module. Names carry the {@code TRANSACTION_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class TransactionConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String TRANSACTION_MODULE = "transaction";
    public static final String TRANSACTION_CORE_PACKAGE = "com.crateo.transaction.core";
    public static final String TRANSACTION_DATA_SOURCE = "transactionDataSource";
    public static final String TRANSACTION_LIQUIBASE = "transactionLiquibase";
    public static final String TRANSACTION_ENTITY_MANAGER_FACTORY = "transactionEntityManagerFactory";
    public static final String TRANSACTION_TRANSACTION_MANAGER = "transactionTransactionManager";
    public static final String TRANSACTION_OUTBOX_WRITER = "transactionOutboxWriter";
    public static final String TRANSACTION_PROCESSED_EVENTS = "transactionProcessedEvents";
    public static final String TRANSACTION_COMMAND_IDEMPOTENCY = "transactionCommandIdempotency";

    /**
     * Not instantiable.
     */
    private TransactionConstants() {
    }
}
