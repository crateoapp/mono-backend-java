package com.crateo.customer.core.repo;

import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.core.entity.Business;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code BusinessRepo} against the real customer schema; starting the database also validates the
 * {@code Business} mapping against changeSet {@code customer-001-create-business}.
 */
@Tag(INTEGRATION)
class BusinessRepoIntegrationTest {

    private static final long NEW_VERSION = 0L;

    private final ModuleDatabase moduleDatabase = CustomerDatabase.get();
    private final BusinessRepo businessRepo = moduleDatabase.repository(BusinessRepo.class);

    /**
     * Empties the customer tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies a business saved in its own tenant scope, as {@code LocalCustomerApi} runs it, reads back with every
     * column intact.
     */
    @Test
    void saveInItsTenantScopeRoundTrips() {
        UUID id = Ids.newId();
        UUID createdBy = Ids.newId();
        moduleDatabase.inTransaction(TenantId.of(id),
                () -> businessRepo.save(new Business(id, NOW, createdBy, DEFAULT_CURRENCY, BUSINESS_NAME)));

        Business found = moduleDatabase.inTransaction(() -> businessRepo.findById(id)).orElseThrow();

        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getName()).isEqualTo(BUSINESS_NAME);
        assertThat(found.getCurrency()).isEqualTo(DEFAULT_CURRENCY);
        assertThat(found.getCreatedBy()).isEqualTo(createdBy);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getUpdatedAt()).isEqualTo(NOW);
        assertThat(found.getVersion()).isEqualTo(NEW_VERSION);
        assertThat(found.isNew()).isFalse();
    }

    /**
     * Verifies {@code findById} is empty for a business that was never created.
     */
    @Test
    void findByIdIsEmptyForUnknownBusiness() {
        moduleDatabase.persist(new Business(Ids.newId(), NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));

        Optional<Business> found = moduleDatabase.inTransaction(() -> businessRepo.findById(Ids.newId()));

        assertThat(found).isEmpty();
    }

    /**
     * Verifies {@code findResultById} projects a known business's ID and stored name.
     */
    @Test
    void findResultByIdProjectsIdAndName() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));

        Optional<BusinessResult> found = moduleDatabase.inTransaction(() -> businessRepo.findResultById(id));

        assertThat(found).contains(new BusinessResult(id, BUSINESS_NAME));
    }

    /**
     * Verifies {@code findResultById} is empty for a business that was never created.
     */
    @Test
    void findResultByIdIsEmptyForUnknownBusiness() {
        moduleDatabase.persist(new Business(Ids.newId(), NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));

        Optional<BusinessResult> found = moduleDatabase.inTransaction(() -> businessRepo.findResultById(Ids.newId()));

        assertThat(found).isEmpty();
    }
}
