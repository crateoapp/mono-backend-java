package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.CLOCK;
import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.CustomerTestFixtures.createBusinessCommand;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.customer.core.constant.BusinessConstants.DETAIL_BUSINESS_CHANGED;
import static com.crateo.customer.core.constant.BusinessConstants.DETAIL_BUSINESS_NOT_FOUND;
import static com.crateo.customer.core.constant.BusinessConstants.OPERATION_CREATE_BUSINESS;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.api.event.BusinessLogoChanged;
import com.crateo.customer.core.entity.Business;
import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.BusinessSettingsChange;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.repo.BusinessRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.OngoingStubbing;

/**
 * Unit tests for {@code BusinessServiceImpl}: {@code create} stores the business once through
 * {@code CommandIdempotency}; {@code get} and {@code getSettings} read it or fail with {@code COMMON_NOT_FOUND};
 * {@code updateSettings} and {@code updateLogo} save and publish, or fail with {@code COMMON_CONFLICT} on a stale
 * version.
 */
class BusinessServiceImplTest {

    private static final String PADDED_NAME = "  " + BUSINESS_NAME + "  ";
    private static final int WORK_ARGUMENT = 4;
    private static final int ONE_ROW = 1;

    private final BusinessRepo businessRepo = mock(BusinessRepo.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final OutboxWriter outboxWriter = mock(OutboxWriter.class);
    private final BusinessServiceImpl businessServiceImpl =
            new BusinessServiceImpl(CLOCK, businessRepo, commandIdempotency, outboxWriter);

    /**
     * Verifies the first call runs the work under {@code OPERATION_CREATE_BUSINESS} and the command's key, saves the
     * business with the trimmed name, {@code NGN}, the creator and the clock's time, and returns its ID and that name.
     */
    @Test
    void firstCallSavesTheBusiness() {
        CreateBusinessCommand command = createBusinessCommand(PADDED_NAME);
        stubIdempotency(command).thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());

        BusinessResult result = businessServiceImpl.create(command);

        ArgumentCaptor<Business> saved = ArgumentCaptor.forClass(Business.class);
        verify(businessRepo).save(saved.capture());
        Business business = saved.getValue();
        assertThat(result).isEqualTo(new BusinessResult(command.businessId(), BUSINESS_NAME));
        assertThat(business.getId()).isEqualTo(command.businessId());
        assertThat(business.getName()).isEqualTo(BUSINESS_NAME);
        assertThat(business.getCurrency()).isEqualTo(DEFAULT_CURRENCY);
        assertThat(business.getCreatedBy()).isEqualTo(command.createdBy());
        assertThat(business.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a repeat returns the result {@code CommandIdempotency} stored and never saves a second business.
     */
    @Test
    void repeatReturnsStoredResultWithoutSaving() {
        CreateBusinessCommand command = createBusinessCommand(BUSINESS_NAME);
        BusinessResult stored = new BusinessResult(command.businessId(), BUSINESS_NAME);
        stubIdempotency(command).thenReturn(stored);

        BusinessResult result = businessServiceImpl.create(command);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(businessRepo);
    }

    /**
     * Verifies {@code get} returns the projection {@code findResultById} reads for the query's business.
     */
    @Test
    void getReturnsTheStoredBusiness() {
        BusinessQuery query = new BusinessQuery(Ids.newId());
        BusinessResult stored = new BusinessResult(query.businessId(), BUSINESS_NAME);
        when(businessRepo.findResultById(query.businessId())).thenReturn(Optional.of(stored));

        BusinessResult result = businessServiceImpl.get(query);

        assertThat(result).isSameAs(stored);
    }

    /**
     * Verifies {@code get} fails with {@code COMMON_NOT_FOUND} and {@code DETAIL_BUSINESS_NOT_FOUND} when no business
     * has the query's ID.
     */
    @Test
    void getRefusesAnUnknownBusiness() {
        BusinessQuery query = new BusinessQuery(Ids.newId());
        when(businessRepo.findResultById(query.businessId())).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> businessServiceImpl.get(query));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_BUSINESS_NOT_FOUND, query.businessId()));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.NOT_FOUND);
    }

    /**
     * Verifies {@code getSettings} reads the business by ID and returns its settings.
     */
    @Test
    void getSettingsReadsTheBusiness() {
        UUID businessId = Ids.newId();
        Business business = new Business(businessId, NOW, Ids.newId(), DEFAULT_CURRENCY, BUSINESS_NAME);
        when(businessRepo.findById(businessId)).thenReturn(Optional.of(business));

        StoredBusinessSettings stored = businessServiceImpl.getSettings(businessId);

        assertThat(stored).isEqualTo(StoredBusinessSettings.from(business));
    }

    /**
     * Verifies {@code getSettings} fails with {@code COMMON_NOT_FOUND} and {@code DETAIL_BUSINESS_NOT_FOUND} for an
     * unknown business.
     */
    @Test
    void getSettingsRefusesAnUnknownBusiness() {
        UUID businessId = Ids.newId();
        when(businessRepo.findById(businessId)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> businessServiceImpl.getSettings(businessId));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_BUSINESS_NOT_FOUND, businessId));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.NOT_FOUND);
    }

    /**
     * Verifies a save at the stored version updates the row with the clock's time and the user, writes
     * {@code BusinessProfileChanged} to the outbox at the next version, and returns the settings at that version with
     * the logo read back.
     */
    @Test
    void updateSettingsSavesAndPublishes() {
        BusinessSettingsChange change = new BusinessSettingsChange(Ids.newId(), VERSION, Ids.newId(), SETTINGS);
        UUID logoFileId = Ids.newId();
        when(businessRepo.updateSettings(change.businessId(), NOW, VERSION, change.updatedBy(), SETTINGS))
                .thenReturn(ONE_ROW);
        when(businessRepo.findLogoFileIdById(change.businessId())).thenReturn(Optional.of(logoFileId));

        StoredBusinessSettings saved = businessServiceImpl.updateSettings(change);

        long nextVersion = VERSION + 1;
        assertThat(saved).isEqualTo(StoredBusinessSettings.of(change.businessId(), SETTINGS, nextVersion, logoFileId));
        verify(outboxWriter).write(SETTINGS.changedEvent(change.businessId()), nextVersion);
    }

    /**
     * Verifies a save for a business without a logo returns the settings with no logo.
     */
    @Test
    void updateSettingsWithoutLogo() {
        BusinessSettingsChange change = new BusinessSettingsChange(Ids.newId(), VERSION, Ids.newId(), SETTINGS);
        when(businessRepo.updateSettings(change.businessId(), NOW, VERSION, change.updatedBy(), SETTINGS))
                .thenReturn(ONE_ROW);
        when(businessRepo.findLogoFileIdById(change.businessId())).thenReturn(Optional.empty());

        StoredBusinessSettings saved = businessServiceImpl.updateSettings(change);

        assertThat(saved.logoFileId()).isNull();
    }

    /**
     * Verifies a logo change at the stored version updates the row with the clock's time and the user, writes
     * {@code BusinessLogoChanged} to the outbox at the next version, and returns that version.
     */
    @Test
    void updateLogoSavesAndPublishes() {
        BusinessLogoEdit edit = new BusinessLogoEdit(Ids.newId(), VERSION, Ids.newId());
        UUID logoFileId = Ids.newId();
        when(businessRepo.updateLogo(edit.businessId(), NOW, VERSION, edit.updatedBy(), logoFileId))
                .thenReturn(ONE_ROW);

        long newVersion = businessServiceImpl.updateLogo(edit, logoFileId);

        assertThat(newVersion).isEqualTo(VERSION + 1);
        verify(outboxWriter).write(new BusinessLogoChanged(edit.businessId(), logoFileId), VERSION + 1);
    }

    /**
     * Verifies a logo change on top of a newer version fails with {@code COMMON_CONFLICT} and
     * {@code DETAIL_BUSINESS_CHANGED}, and publishes nothing.
     */
    @Test
    void updateLogoRefusesAStaleVersion() {
        BusinessLogoEdit edit = new BusinessLogoEdit(Ids.newId(), VERSION, Ids.newId());
        when(businessRepo.updateLogo(edit.businessId(), NOW, VERSION, edit.updatedBy(), null))
                .thenReturn(NO_ROWS_CHANGED);

        Throwable thrown = catchThrowable(() -> businessServiceImpl.updateLogo(edit, null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_BUSINESS_CHANGED, edit.businessId(), VERSION));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.CONFLICT);
        verifyNoInteractions(outboxWriter);
    }

    /**
     * Verifies a save on top of a newer version fails with {@code COMMON_CONFLICT} and
     * {@code DETAIL_BUSINESS_CHANGED}, and publishes nothing.
     */
    @Test
    void updateSettingsRefusesAStaleVersion() {
        BusinessSettingsChange change = new BusinessSettingsChange(Ids.newId(), VERSION, Ids.newId(), SETTINGS);
        when(businessRepo.updateSettings(change.businessId(), NOW, VERSION, change.updatedBy(), SETTINGS))
                .thenReturn(NO_ROWS_CHANGED);

        Throwable thrown = catchThrowable(() -> businessServiceImpl.updateSettings(change));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_BUSINESS_CHANGED, change.businessId(), VERSION));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.CONFLICT);
        verifyNoInteractions(outboxWriter);
    }

    /**
     * Starts stubbing {@code CommandIdempotency.call} for exactly this command's operation, key, request and result
     * type, so a call with anything else returns {@code null} and fails the test.
     *
     * @param command the command
     * @return the stubbing to complete
     */
    private OngoingStubbing<BusinessResult> stubIdempotency(CreateBusinessCommand command) {
        return when(commandIdempotency.call(eq(OPERATION_CREATE_BUSINESS), eq(command.idempotencyKey()), eq(command),
                eq(BusinessResult.class), any()));
    }
}
