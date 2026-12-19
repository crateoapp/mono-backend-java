package com.crateo.order.core.repo;

import static com.crateo.order.api.OrderApiConstants.ORDER_MODULE;
import static com.crateo.order.core.constant.OrderConstants.ORDER_CORE_PACKAGE;

import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.entity.PurchaseOrderLine;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;

/**
 * The one order {@code ModuleDatabase} every order repository integration test shares, started on first use.
 */
final class OrderDatabase {

    private static final List<Class<?>> ENTITIES_CHILDREN_FIRST = List.of(PurchaseOrderLine.class, PurchaseOrder.class);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(ORDER_MODULE, ORDER_CORE_PACKAGE, ENTITIES_CHILDREN_FIRST);

    /**
     * Not instantiable.
     */
    private OrderDatabase() {
    }

    /**
     * Returns the shared order database, starting it on first use.
     *
     * @return the database
     */
    static ModuleDatabase get() {
        return INSTANCE;
    }
}
