package com.crateo.customer.core.model;

import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_EMAIL;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NOTES;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_PHONE;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.CustomerTestFixtures.supplier;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.core.entity.Supplier;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredSupplier}: it reads every value of a {@code Supplier}.
 */
class StoredSupplierTest {

    private static final UUID UPDATED_BY = Ids.newId();
    private static final Instant LATER = NOW.plusSeconds(60);

    /**
     * Verifies a new supplier reads as stored, with no last editor yet.
     */
    @Test
    void readsANewSupplier() {
        Supplier supplier = supplier(Ids.newId());

        StoredSupplier stored = StoredSupplier.from(supplier);

        assertThat(stored.id()).isEqualTo(supplier.getId());
        assertThat(stored.name()).isEqualTo(SUPPLIER_NAME);
        assertThat(stored.phone()).isEqualTo(SUPPLIER_PHONE);
        assertThat(stored.email()).isEqualTo(SUPPLIER_EMAIL);
        assertThat(stored.address()).isEqualTo(SUPPLIER_ADDRESS);
        assertThat(stored.tin()).isEqualTo(TIN);
        assertThat(stored.notes()).isEqualTo(SUPPLIER_NOTES);
        assertThat(stored.active()).isTrue();
        assertThat(stored.version()).isZero();
        assertThat(stored.createdAt()).isEqualTo(NOW);
        assertThat(stored.createdBy()).isEqualTo(supplier.getCreatedBy());
        assertThat(stored.updatedAt()).isEqualTo(NOW);
        assertThat(stored.updatedBy()).isNull();
    }

    /**
     * Verifies a deactivated supplier reads as inactive, with the user and time of the change.
     */
    @Test
    void readsAChangedSupplier() {
        Supplier supplier = supplier(Ids.newId());
        supplier.changeActive(false, UPDATED_BY, LATER);

        StoredSupplier stored = StoredSupplier.from(supplier);

        assertThat(stored.active()).isFalse();
        assertThat(stored.updatedAt()).isEqualTo(LATER);
        assertThat(stored.updatedBy()).isEqualTo(UPDATED_BY);
    }
}
