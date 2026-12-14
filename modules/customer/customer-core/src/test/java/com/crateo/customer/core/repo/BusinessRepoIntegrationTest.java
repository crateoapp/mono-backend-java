package com.crateo.customer.core.repo;

import static com.crateo.customer.core.CustomerTestFixtures.ADDRESS;
import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.CITY;
import static com.crateo.customer.core.CustomerTestFixtures.COUNTRY_CODE;
import static com.crateo.customer.core.CustomerTestFixtures.INVOICE_PREFIX;
import static com.crateo.customer.core.CustomerTestFixtures.LEGAL_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.LINE1;
import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.TIN;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_INVOICE_PREFIX;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.core.entity.Business;
import com.crateo.customer.core.model.BusinessAddress;
import com.crateo.customer.core.model.BusinessSettings;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code BusinessRepo} against the real customer schema; starting the database also validates the
 * {@code Business} mapping against changeSets {@code customer-001-create-business},
 * {@code customer-002-add-business-settings} and {@code customer-003-add-business-logo}.
 */
@Tag(INTEGRATION)
class BusinessRepoIntegrationTest {

    private static final long NEW_VERSION = 0L;
    private static final int ONE_ROW = 1;
    private static final Instant LATER = NOW.plusSeconds(60);
    private static final String OTHER_NAME = "Bisi Wholesale";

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
     * Verifies a new business reads back with changeSet {@code customer-002-add-business-settings}'s defaults.
     */
    @Test
    void newBusinessHasDefaultSettings() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));

        Business found = moduleDatabase.inTransaction(() -> businessRepo.findById(id)).orElseThrow();

        assertThat(found.getInvoicePrefix()).isEqualTo(DEFAULT_INVOICE_PREFIX);
        assertThat(found.isVatRegistered()).isFalse();
        assertThat(found.getLegalName()).isNull();
        assertThat(found.getAddressLine1()).isNull();
        assertThat(found.getUpdatedBy()).isNull();
        assertThat(found.getLogoFileId()).isNull();
    }

    /**
     * Verifies {@code updateSettings} at the stored version, run in the business's tenant scope as the service runs
     * it, changes one row and stores every setting, the editor, the time and the next version.
     */
    @Test
    void updateSettingsAtStoredVersionSavesEverySetting() {
        UUID id = Ids.newId();
        UUID updatedBy = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));

        int updated = moduleDatabase.inTransaction(TenantId.of(id),
                () -> businessRepo.updateSettings(id, LATER, NEW_VERSION, updatedBy, SETTINGS));

        Business found = moduleDatabase.inTransaction(() -> businessRepo.findById(id)).orElseThrow();
        assertThat(updated).isEqualTo(ONE_ROW);
        assertThat(StoredBusinessSettings.from(found))
                .isEqualTo(StoredBusinessSettings.of(id, SETTINGS, NEW_VERSION + 1, null));
        assertThat(found.getUpdatedBy()).isEqualTo(updatedBy);
        assertThat(found.getUpdatedAt()).isEqualTo(LATER);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies absent optional settings are stored as {@code NULL}.
     */
    @Test
    void updateSettingsStoresAbsentPartsAsNull() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));
        BusinessSettings settings = new BusinessSettings(BUSINESS_NAME, LEGAL_NAME, null, false, INVOICE_PREFIX,
                new BusinessAddress(LINE1, null, CITY, null, null, COUNTRY_CODE));

        moduleDatabase.inTransaction(() -> businessRepo.updateSettings(id, LATER, NEW_VERSION, Ids.newId(), settings));

        Business found = moduleDatabase.inTransaction(() -> businessRepo.findById(id)).orElseThrow();
        assertThat(StoredBusinessSettings.from(found)).isEqualTo(StoredBusinessSettings.of(id, settings,
                NEW_VERSION + 1, null));
    }

    /**
     * Verifies {@code updateLogo} at the stored version, in the business's tenant scope, changes one row and stores
     * the logo, the editor, the time and the next version, and {@code findLogoFileIdById} reads the logo back.
     */
    @Test
    void updateLogoAtStoredVersionSavesTheLogo() {
        UUID id = Ids.newId();
        UUID updatedBy = Ids.newId();
        UUID logoFileId = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));

        int updated = moduleDatabase.inTransaction(TenantId.of(id),
                () -> businessRepo.updateLogo(id, LATER, NEW_VERSION, updatedBy, logoFileId));

        Business found = moduleDatabase.inTransaction(() -> businessRepo.findById(id)).orElseThrow();
        Optional<UUID> logo = moduleDatabase.inTransaction(() -> businessRepo.findLogoFileIdById(id));
        assertThat(updated).isEqualTo(ONE_ROW);
        assertThat(found.getLogoFileId()).isEqualTo(logoFileId);
        assertThat(found.getUpdatedBy()).isEqualTo(updatedBy);
        assertThat(found.getUpdatedAt()).isEqualTo(LATER);
        assertThat(found.getVersion()).isEqualTo(NEW_VERSION + 1);
        assertThat(logo).contains(logoFileId);
    }

    /**
     * Verifies {@code updateLogo} with {@code null} clears the logo, and {@code findLogoFileIdById} is then empty.
     */
    @Test
    void updateLogoWithNullClearsTheLogo() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));
        moduleDatabase.inTransaction(() -> businessRepo.updateLogo(id, LATER, NEW_VERSION, Ids.newId(), Ids.newId()));

        int updated = moduleDatabase.inTransaction(
                () -> businessRepo.updateLogo(id, LATER, NEW_VERSION + 1, Ids.newId(), null));

        Optional<UUID> logo = moduleDatabase.inTransaction(() -> businessRepo.findLogoFileIdById(id));
        assertThat(updated).isEqualTo(ONE_ROW);
        assertThat(logo).isEmpty();
    }

    /**
     * Verifies {@code updateLogo} on top of a newer version changes nothing and reports no row changed.
     */
    @Test
    void updateLogoAtStaleVersionChangesNothing() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));
        moduleDatabase.inTransaction(() -> businessRepo.updateSettings(id, LATER, NEW_VERSION, Ids.newId(),
                SETTINGS));

        int updated = moduleDatabase.inTransaction(
                () -> businessRepo.updateLogo(id, LATER, NEW_VERSION, Ids.newId(), Ids.newId()));

        Business found = moduleDatabase.inTransaction(() -> businessRepo.findById(id)).orElseThrow();
        assertThat(updated).isEqualTo(NO_ROWS_CHANGED);
        assertThat(found.getLogoFileId()).isNull();
    }

    /**
     * Verifies {@code findLogoFileIdById} is empty for a business that was never created.
     */
    @Test
    void findLogoFileIdByIdIsEmptyForUnknownBusiness() {
        Optional<UUID> logo = moduleDatabase.inTransaction(() -> businessRepo.findLogoFileIdById(Ids.newId()));

        assertThat(logo).isEmpty();
    }

    /**
     * Verifies {@code updateSettings} on top of a newer version changes nothing and reports no row changed.
     */
    @Test
    void updateSettingsAtStaleVersionChangesNothing() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Business(id, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME));
        moduleDatabase.inTransaction(() -> businessRepo.updateSettings(id, LATER, NEW_VERSION, Ids.newId(),
                SETTINGS));
        BusinessSettings stale = new BusinessSettings(OTHER_NAME, LEGAL_NAME, TIN, true, INVOICE_PREFIX, ADDRESS);

        int updated = moduleDatabase.inTransaction(
                () -> businessRepo.updateSettings(id, LATER, NEW_VERSION, Ids.newId(), stale));

        Business found = moduleDatabase.inTransaction(() -> businessRepo.findById(id)).orElseThrow();
        assertThat(updated).isEqualTo(NO_ROWS_CHANGED);
        assertThat(found.getName()).isEqualTo(BUSINESS_NAME);
        assertThat(found.getVersion()).isEqualTo(NEW_VERSION + 1);
    }

    /**
     * Verifies {@code updateSettings} for a business that was never created reports no row changed.
     */
    @Test
    void updateSettingsForUnknownBusinessChangesNothing() {
        int updated = moduleDatabase.inTransaction(
                () -> businessRepo.updateSettings(Ids.newId(), LATER, NEW_VERSION, Ids.newId(), SETTINGS));

        assertThat(updated).isEqualTo(NO_ROWS_CHANGED);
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
