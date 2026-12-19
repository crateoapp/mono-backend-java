package com.crateo.customer.core.repo;

import static com.crateo.customer.api.CustomerApiConstants.CUSTOMER_MODULE;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_CORE_PACKAGE;

import com.crateo.customer.core.entity.Business;
import com.crateo.customer.core.entity.Supplier;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;

/**
 * The one customer {@code ModuleDatabase} every customer repository integration test shares, started on first use.
 */
final class CustomerDatabase {

    private static final List<Class<?>> ENTITIES_CHILDREN_FIRST = List.of(Supplier.class, Business.class);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(CUSTOMER_MODULE, CUSTOMER_CORE_PACKAGE, ENTITIES_CHILDREN_FIRST);

    /**
     * Not instantiable.
     */
    private CustomerDatabase() {
    }

    /**
     * Returns the shared customer database, starting it on first use.
     *
     * @return the database
     */
    static ModuleDatabase get() {
        return INSTANCE;
    }
}
