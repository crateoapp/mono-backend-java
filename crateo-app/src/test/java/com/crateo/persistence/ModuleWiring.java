package com.crateo.persistence;

import com.crateo.ai.core.AiConstants;
import com.crateo.ai.core.persistence.AiTransactional;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.constant.AuthConstants;
import com.crateo.customer.api.CustomerApiConstants;
import com.crateo.customer.core.config.CustomerTransactional;
import com.crateo.customer.core.constant.CustomerConstants;
import com.crateo.inventory.core.config.InventoryTransactional;
import com.crateo.inventory.core.constant.InventoryConstants;
import com.crateo.notification.core.config.NotificationTransactional;
import com.crateo.notification.core.constant.NotificationConstants;
import com.crateo.order.api.OrderApiConstants;
import com.crateo.order.core.constant.OrderConstants;
import com.crateo.order.core.config.OrderTransactional;
import com.crateo.report.core.ReportConstants;
import com.crateo.report.core.persistence.ReportTransactional;
import com.crateo.transaction.core.TransactionConstants;
import com.crateo.transaction.core.persistence.TransactionTransactional;
import com.crateo.storage.core.config.StorageTransactional;
import com.crateo.storage.core.constant.StorageConstants;
import com.crateo.verification.core.config.VerificationTransactional;
import com.crateo.verification.core.constant.VerificationConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.lang.annotation.Annotation;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The persistence bean names and {@code @<Module>Transactional} annotation of one module, taken from the module's
 * own constants, so the wiring tests check exactly what each module declares.
 *
 * @param module                   the module name, e.g. {@code inventory}
 * @param dataSource               the bean name of the module's pool
 * @param liquibase                the bean name of the module's Liquibase run
 * @param entityManagerFactory     the bean name of the module's {@code EntityManagerFactory}
 * @param transactionManager       the bean name of the module's transaction manager
 * @param transactionalAnnotation  the module's {@code @<Module>Transactional} annotation
 * @param outboxWriter             the bean name of the module's {@code OutboxWriter}, or {@code null} when the module
 *                                 produces no events
 * @param processedEvents          the bean name of the module's {@code ProcessedEvents}, or {@code null} when the
 *                                 module consumes no events
 * @param commandIdempotency       the bean name of the module's {@code CommandIdempotency}, or {@code null} when the
 *                                 module takes no commands from other modules
 */
public record ModuleWiring(
        @NotBlank String module,
        @NotBlank String dataSource,
        @NotBlank String liquibase,
        @NotBlank String entityManagerFactory,
        @NotBlank String transactionManager,
        @NotNull Class<? extends Annotation> transactionalAnnotation,
        @Nullable String outboxWriter,
        @Nullable String processedEvents,
        @Nullable String commandIdempotency
) {

    /** All ten modules, in the order AGENTS.md lists them. */
    public static final List<ModuleWiring> ALL = List.of(
            new ModuleWiring(AuthConstants.AUTH_MODULE, AuthConstants.AUTH_DATA_SOURCE, AuthConstants.AUTH_LIQUIBASE,
                    AuthConstants.AUTH_ENTITY_MANAGER_FACTORY, AuthConstants.AUTH_TRANSACTION_MANAGER,
                    AuthTransactional.class, AuthConstants.AUTH_OUTBOX_WRITER, null,
                    AuthConstants.AUTH_COMMAND_IDEMPOTENCY),
            new ModuleWiring(CustomerApiConstants.CUSTOMER_MODULE, CustomerConstants.CUSTOMER_DATA_SOURCE,
                    CustomerConstants.CUSTOMER_LIQUIBASE, CustomerConstants.CUSTOMER_ENTITY_MANAGER_FACTORY,
                    CustomerConstants.CUSTOMER_TRANSACTION_MANAGER, CustomerTransactional.class,
                    CustomerConstants.CUSTOMER_OUTBOX_WRITER, CustomerConstants.CUSTOMER_PROCESSED_EVENTS,
                    CustomerConstants.CUSTOMER_COMMAND_IDEMPOTENCY),
            new ModuleWiring(OrderApiConstants.ORDER_MODULE, OrderConstants.ORDER_DATA_SOURCE,
                    OrderConstants.ORDER_LIQUIBASE, OrderConstants.ORDER_ENTITY_MANAGER_FACTORY,
                    OrderConstants.ORDER_TRANSACTION_MANAGER, OrderTransactional.class,
                    OrderConstants.ORDER_OUTBOX_WRITER, OrderConstants.ORDER_PROCESSED_EVENTS,
                    OrderConstants.ORDER_COMMAND_IDEMPOTENCY),
            new ModuleWiring(InventoryConstants.INVENTORY_MODULE, InventoryConstants.INVENTORY_DATA_SOURCE,
                    InventoryConstants.INVENTORY_LIQUIBASE, InventoryConstants.INVENTORY_ENTITY_MANAGER_FACTORY,
                    InventoryConstants.INVENTORY_TRANSACTION_MANAGER, InventoryTransactional.class,
                    InventoryConstants.INVENTORY_OUTBOX_WRITER, InventoryConstants.INVENTORY_PROCESSED_EVENTS,
                    InventoryConstants.INVENTORY_COMMAND_IDEMPOTENCY),
            new ModuleWiring(TransactionConstants.TRANSACTION_MODULE, TransactionConstants.TRANSACTION_DATA_SOURCE,
                    TransactionConstants.TRANSACTION_LIQUIBASE,
                    TransactionConstants.TRANSACTION_ENTITY_MANAGER_FACTORY,
                    TransactionConstants.TRANSACTION_TRANSACTION_MANAGER, TransactionTransactional.class,
                    TransactionConstants.TRANSACTION_OUTBOX_WRITER, TransactionConstants.TRANSACTION_PROCESSED_EVENTS,
                    TransactionConstants.TRANSACTION_COMMAND_IDEMPOTENCY),
            new ModuleWiring(ReportConstants.REPORT_MODULE, ReportConstants.REPORT_DATA_SOURCE,
                    ReportConstants.REPORT_LIQUIBASE, ReportConstants.REPORT_ENTITY_MANAGER_FACTORY,
                    ReportConstants.REPORT_TRANSACTION_MANAGER, ReportTransactional.class,
                    null, ReportConstants.REPORT_PROCESSED_EVENTS, null),
            new ModuleWiring(AiConstants.AI_MODULE, AiConstants.AI_DATA_SOURCE, AiConstants.AI_LIQUIBASE,
                    AiConstants.AI_ENTITY_MANAGER_FACTORY, AiConstants.AI_TRANSACTION_MANAGER,
                    AiTransactional.class, null, null, null),
            new ModuleWiring(NotificationConstants.NOTIFICATION_MODULE, NotificationConstants.NOTIFICATION_DATA_SOURCE,
                    NotificationConstants.NOTIFICATION_LIQUIBASE,
                    NotificationConstants.NOTIFICATION_ENTITY_MANAGER_FACTORY,
                    NotificationConstants.NOTIFICATION_TRANSACTION_MANAGER, NotificationTransactional.class,
                    null, NotificationConstants.NOTIFICATION_PROCESSED_EVENTS,
                    NotificationConstants.NOTIFICATION_COMMAND_IDEMPOTENCY),
            new ModuleWiring(VerificationConstants.VERIFICATION_MODULE, VerificationConstants.VERIFICATION_DATA_SOURCE,
                    VerificationConstants.VERIFICATION_LIQUIBASE,
                    VerificationConstants.VERIFICATION_ENTITY_MANAGER_FACTORY,
                    VerificationConstants.VERIFICATION_TRANSACTION_MANAGER, VerificationTransactional.class,
                    null, null, VerificationConstants.VERIFICATION_COMMAND_IDEMPOTENCY),
            new ModuleWiring(StorageConstants.STORAGE_MODULE, StorageConstants.STORAGE_DATA_SOURCE,
                    StorageConstants.STORAGE_LIQUIBASE, StorageConstants.STORAGE_ENTITY_MANAGER_FACTORY,
                    StorageConstants.STORAGE_TRANSACTION_MANAGER, StorageTransactional.class,
                    null, null, StorageConstants.STORAGE_COMMAND_IDEMPOTENCY));

    /**
     * Returns the module name, used as the parameterized test's display name.
     *
     * @return the {@code module}
     */
    @NonNull
    @Override
    public String toString() {
        return module;
    }
}
