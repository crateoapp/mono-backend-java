package com.crateo.persistence;

import com.crateo.ai.core.AiConstants;
import com.crateo.ai.core.persistence.AiTransactional;
import com.crateo.auth.core.AuthConstants;
import com.crateo.auth.core.persistence.AuthTransactional;
import com.crateo.customer.core.CustomerConstants;
import com.crateo.customer.core.persistence.CustomerTransactional;
import com.crateo.inventory.core.InventoryConstants;
import com.crateo.inventory.core.persistence.InventoryTransactional;
import com.crateo.notification.core.NotificationConstants;
import com.crateo.notification.core.persistence.NotificationTransactional;
import com.crateo.order.core.OrderConstants;
import com.crateo.order.core.persistence.OrderTransactional;
import com.crateo.report.core.ReportConstants;
import com.crateo.report.core.persistence.ReportTransactional;
import com.crateo.transaction.core.TransactionConstants;
import com.crateo.transaction.core.persistence.TransactionTransactional;
import com.crateo.verification.core.VerificationConstants;
import com.crateo.verification.core.persistence.VerificationTransactional;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

import java.lang.annotation.Annotation;
import java.util.List;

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
 */
public record ModuleWiring(
        @NotBlank String module,
        @NotBlank String dataSource,
        @NotBlank String liquibase,
        @NotBlank String entityManagerFactory,
        @NotBlank String transactionManager,
        @NotNull Class<? extends Annotation> transactionalAnnotation
) {

    /** All nine modules, in the order AGENTS.md lists them. */
    public static final List<ModuleWiring> ALL = List.of(
            new ModuleWiring(AuthConstants.AUTH_MODULE, AuthConstants.AUTH_DATA_SOURCE, AuthConstants.AUTH_LIQUIBASE,
                    AuthConstants.AUTH_ENTITY_MANAGER_FACTORY, AuthConstants.AUTH_TRANSACTION_MANAGER,
                    AuthTransactional.class),
            new ModuleWiring(CustomerConstants.CUSTOMER_MODULE, CustomerConstants.CUSTOMER_DATA_SOURCE, CustomerConstants.CUSTOMER_LIQUIBASE,
                    CustomerConstants.CUSTOMER_ENTITY_MANAGER_FACTORY, CustomerConstants.CUSTOMER_TRANSACTION_MANAGER,
                    CustomerTransactional.class),
            new ModuleWiring(OrderConstants.ORDER_MODULE, OrderConstants.ORDER_DATA_SOURCE, OrderConstants.ORDER_LIQUIBASE,
                    OrderConstants.ORDER_ENTITY_MANAGER_FACTORY, OrderConstants.ORDER_TRANSACTION_MANAGER,
                    OrderTransactional.class),
            new ModuleWiring(InventoryConstants.INVENTORY_MODULE, InventoryConstants.INVENTORY_DATA_SOURCE, InventoryConstants.INVENTORY_LIQUIBASE,
                    InventoryConstants.INVENTORY_ENTITY_MANAGER_FACTORY, InventoryConstants.INVENTORY_TRANSACTION_MANAGER,
                    InventoryTransactional.class),
            new ModuleWiring(TransactionConstants.TRANSACTION_MODULE, TransactionConstants.TRANSACTION_DATA_SOURCE, TransactionConstants.TRANSACTION_LIQUIBASE,
                    TransactionConstants.TRANSACTION_ENTITY_MANAGER_FACTORY, TransactionConstants.TRANSACTION_TRANSACTION_MANAGER,
                    TransactionTransactional.class),
            new ModuleWiring(ReportConstants.REPORT_MODULE, ReportConstants.REPORT_DATA_SOURCE, ReportConstants.REPORT_LIQUIBASE,
                    ReportConstants.REPORT_ENTITY_MANAGER_FACTORY, ReportConstants.REPORT_TRANSACTION_MANAGER,
                    ReportTransactional.class),
            new ModuleWiring(AiConstants.AI_MODULE, AiConstants.AI_DATA_SOURCE, AiConstants.AI_LIQUIBASE,
                    AiConstants.AI_ENTITY_MANAGER_FACTORY, AiConstants.AI_TRANSACTION_MANAGER,
                    AiTransactional.class),
            new ModuleWiring(NotificationConstants.NOTIFICATION_MODULE, NotificationConstants.NOTIFICATION_DATA_SOURCE, NotificationConstants.NOTIFICATION_LIQUIBASE,
                    NotificationConstants.NOTIFICATION_ENTITY_MANAGER_FACTORY, NotificationConstants.NOTIFICATION_TRANSACTION_MANAGER,
                    NotificationTransactional.class),
            new ModuleWiring(VerificationConstants.VERIFICATION_MODULE, VerificationConstants.VERIFICATION_DATA_SOURCE, VerificationConstants.VERIFICATION_LIQUIBASE,
                    VerificationConstants.VERIFICATION_ENTITY_MANAGER_FACTORY, VerificationConstants.VERIFICATION_TRANSACTION_MANAGER,
                    VerificationTransactional.class));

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
