package com.crateo.customer.core.dto.response;

import static com.crateo.customer.core.CustomerTestFixtures.supplier;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.core.entity.Supplier;
import com.crateo.customer.core.model.StoredSupplier;
import com.crateo.platform.contracts.id.Ids;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SupplierRes}: it carries every value of a {@code StoredSupplier}.
 */
class SupplierResTest {

    /**
     * Verifies the response carries each value of the stored supplier.
     */
    @Test
    void carriesEveryStoredValue() {
        Supplier supplier = supplier(Ids.newId());
        StoredSupplier stored = StoredSupplier.from(supplier);

        SupplierRes res = SupplierRes.from(stored);

        assertThat(res.id()).isEqualTo(stored.id());
        assertThat(res.name()).isEqualTo(stored.name());
        assertThat(res.phone()).isEqualTo(stored.phone());
        assertThat(res.email()).isEqualTo(stored.email());
        assertThat(res.address()).isEqualTo(stored.address());
        assertThat(res.tin()).isEqualTo(stored.tin());
        assertThat(res.notes()).isEqualTo(stored.notes());
        assertThat(res.active()).isEqualTo(stored.active());
        assertThat(res.version()).isEqualTo(stored.version());
        assertThat(res.createdAt()).isEqualTo(stored.createdAt());
        assertThat(res.createdBy()).isEqualTo(stored.createdBy());
        assertThat(res.updatedAt()).isEqualTo(stored.updatedAt());
        assertThat(res.updatedBy()).isEqualTo(stored.updatedBy());
    }
}
