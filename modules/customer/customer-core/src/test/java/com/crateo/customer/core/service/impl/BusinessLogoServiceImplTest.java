package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.CustomerTestFixtures.LOGO_URL;
import static com.crateo.customer.core.CustomerTestFixtures.SETTINGS;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.constant.BusinessConstants.DETAIL_BUSINESS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.storage.api.StorageApi;
import com.crateo.storage.api.dto.command.DeleteFileCommand;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.query.FileUrlQuery;
import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.api.dto.result.StoredFileResult;
import com.crateo.storage.api.enums.FilePurpose;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for {@code BusinessLogoServiceImpl}, with {@code StorageApi} and {@code BusinessService} mocked: a logo
 * is stored only at the current version, saved, and the old one deleted; a failed save deletes the new file; a failed
 * delete never fails the change; removing and linking work with and without a logo.
 */
class BusinessLogoServiceImplTest {

    private static final byte[] CONTENT = {1, 2, 3};
    private static final String CONTENT_TYPE = "image/png";
    private static final long NEW_VERSION = VERSION + 1;

    private final StorageApi storageApi = mock(StorageApi.class);
    private final BusinessService businessService = mock(BusinessService.class);
    private final BusinessLogoServiceImpl businessLogoServiceImpl =
            new BusinessLogoServiceImpl(storageApi, businessService);

    private final UUID businessId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID oldLogoFileId = Ids.newId();
    private final UUID newLogoFileId = Ids.newId();
    private final BusinessLogoEdit edit = new BusinessLogoEdit(businessId, VERSION, userId);

    /**
     * Verifies an upload at the current version stores the bytes as the user's {@code BUSINESS_LOGO}, saves the new
     * file, deletes the old one, and returns the settings with the new logo at the new version.
     */
    @Test
    void replaceStoresSavesAndDeletesTheOldLogo() {
        StoredBusinessSettings current = currentSettings(oldLogoFileId);
        stubStoreAndSave(current);

        StoredBusinessSettings saved = businessLogoServiceImpl.replaceLogo(edit, CONTENT);

        ArgumentCaptor<StoreFileCommand> stored = ArgumentCaptor.forClass(StoreFileCommand.class);
        verify(storageApi).store(stored.capture());
        StoreFileCommand command = stored.getValue();
        assertThat(command.businessId()).isEqualTo(businessId);
        assertThat(command.purpose()).isEqualTo(FilePurpose.BUSINESS_LOGO);
        assertThat(command.storedBy()).isEqualTo(userId);
        assertThat(command.content()).isEqualTo(CONTENT);
        DeleteFileCommand oldDelete = deleteCommand(oldLogoFileId);
        verify(storageApi).delete(oldDelete);
        assertThat(saved).isEqualTo(current.withLogo(newLogoFileId, NEW_VERSION));
    }

    /**
     * Verifies a first upload deletes nothing.
     */
    @Test
    void replaceWithoutOldLogoDeletesNothing() {
        StoredBusinessSettings current = currentSettings(null);
        stubStoreAndSave(current);

        StoredBusinessSettings saved = businessLogoServiceImpl.replaceLogo(edit, CONTENT);

        verify(storageApi, never()).delete(any());
        assertThat(saved.logoFileId()).isEqualTo(newLogoFileId);
    }

    /**
     * Verifies an upload on top of a newer version fails with {@code COMMON_CONFLICT} before anything is stored.
     */
    @Test
    void replaceRefusesAStaleVersionBeforeStoring() {
        StoredBusinessSettings current = StoredBusinessSettings.of(businessId, SETTINGS, NEW_VERSION, null);
        when(businessService.getSettings(businessId)).thenReturn(current);

        Throwable thrown = catchThrowable(() -> businessLogoServiceImpl.replaceLogo(edit, CONTENT));

        assertConflict(thrown);
        verifyNoInteractions(storageApi);
    }

    /**
     * Verifies a failed save deletes the file just stored, keeps the old logo, and rethrows the failure.
     */
    @Test
    void replaceDeletesTheNewFileWhenTheSaveFails() {
        when(businessService.getSettings(businessId)).thenReturn(currentSettings(oldLogoFileId));
        when(storageApi.store(any())).thenReturn(new StoredFileResult(newLogoFileId, CONTENT_TYPE, CONTENT.length));
        CrateoException conflict = new CrateoException(CommonErrorCode.CONFLICT,
                String.format(DETAIL_BUSINESS_CHANGED, businessId, VERSION));
        when(businessService.updateLogo(edit, newLogoFileId)).thenThrow(conflict);

        Throwable thrown = catchThrowable(() -> businessLogoServiceImpl.replaceLogo(edit, CONTENT));

        assertThat(thrown).isSameAs(conflict);
        DeleteFileCommand newDelete = deleteCommand(newLogoFileId);
        verify(storageApi).delete(newDelete);
        verify(storageApi, never()).delete(deleteCommand(oldLogoFileId));
    }

    /**
     * Verifies a failed delete of the old logo is logged, not thrown: the upload still succeeds.
     */
    @Test
    void failedOldLogoDeleteNeverFailsTheUpload() {
        StoredBusinessSettings current = currentSettings(oldLogoFileId);
        stubStoreAndSave(current);
        doThrow(new IllegalStateException()).when(storageApi).delete(any());

        StoredBusinessSettings saved = businessLogoServiceImpl.replaceLogo(edit, CONTENT);

        assertThat(saved).isEqualTo(current.withLogo(newLogoFileId, NEW_VERSION));
    }

    /**
     * Verifies removing the logo at the current version clears it, deletes the file and returns the new version.
     */
    @Test
    void removeClearsAndDeletesTheLogo() {
        StoredBusinessSettings current = currentSettings(oldLogoFileId);
        when(businessService.getSettings(businessId)).thenReturn(current);
        when(businessService.updateLogo(edit, null)).thenReturn(NEW_VERSION);

        StoredBusinessSettings saved = businessLogoServiceImpl.removeLogo(edit);

        DeleteFileCommand oldDelete = deleteCommand(oldLogoFileId);
        verify(storageApi).delete(oldDelete);
        assertThat(saved).isEqualTo(current.withLogo(null, NEW_VERSION));
    }

    /**
     * Verifies removing from a business without a logo returns it as it is and writes nothing.
     */
    @Test
    void removeWithoutLogoChangesNothing() {
        StoredBusinessSettings current = currentSettings(null);
        when(businessService.getSettings(businessId)).thenReturn(current);

        StoredBusinessSettings saved = businessLogoServiceImpl.removeLogo(edit);

        assertThat(saved).isSameAs(current);
        verify(businessService, never()).updateLogo(any(), any());
        verifyNoInteractions(storageApi);
    }

    /**
     * Verifies removing on top of a newer version fails with {@code COMMON_CONFLICT} and changes nothing.
     */
    @Test
    void removeRefusesAStaleVersion() {
        StoredBusinessSettings current = StoredBusinessSettings.of(businessId, SETTINGS, NEW_VERSION, oldLogoFileId);
        when(businessService.getSettings(businessId)).thenReturn(current);

        Throwable thrown = catchThrowable(() -> businessLogoServiceImpl.removeLogo(edit));

        assertConflict(thrown);
        verifyNoInteractions(storageApi);
    }

    /**
     * Verifies the logo's link is the one {@code StorageApi.fileUrl} gives for the business's {@code BUSINESS_LOGO}.
     */
    @Test
    void logoUrlAsksStorageForTheLink() {
        StoredBusinessSettings stored = currentSettings(oldLogoFileId);
        when(storageApi.fileUrl(new FileUrlQuery(businessId, oldLogoFileId, FilePurpose.BUSINESS_LOGO)))
                .thenReturn(new FileUrlResult(LOGO_URL, null));

        String logoUrl = businessLogoServiceImpl.logoUrl(stored);

        assertThat(logoUrl).isEqualTo(LOGO_URL);
    }

    /**
     * Verifies a business without a logo has no link, and storage is not asked.
     */
    @Test
    void logoUrlIsNullWithoutLogo() {
        String logoUrl = businessLogoServiceImpl.logoUrl(currentSettings(null));

        assertThat(logoUrl).isNull();
        verifyNoInteractions(storageApi);
    }

    /**
     * Builds the business's settings at {@code VERSION} with the logo {@code logoFileId}.
     *
     * @param logoFileId the logo, or {@code null} for none
     * @return the settings
     */
    private StoredBusinessSettings currentSettings(UUID logoFileId) {
        return StoredBusinessSettings.of(businessId, SETTINGS, VERSION, logoFileId);
    }

    /**
     * Stubs reading {@code current}, storing the new logo as {@code newLogoFileId}, and saving it at
     * {@code NEW_VERSION}.
     *
     * @param current the settings before the upload
     */
    private void stubStoreAndSave(StoredBusinessSettings current) {
        when(businessService.getSettings(businessId)).thenReturn(current);
        when(storageApi.store(any())).thenReturn(new StoredFileResult(newLogoFileId, CONTENT_TYPE, CONTENT.length));
        when(businessService.updateLogo(edit, newLogoFileId)).thenReturn(NEW_VERSION);
    }

    /**
     * Builds the command deleting the business's logo file {@code fileId}.
     *
     * @param fileId the file
     * @return the command
     */
    private DeleteFileCommand deleteCommand(UUID fileId) {
        return new DeleteFileCommand(IdempotencyKey.of(fileId), businessId, fileId, FilePurpose.BUSINESS_LOGO);
    }

    /**
     * Asserts {@code thrown} is a {@code COMMON_CONFLICT} for {@code edit}'s business and version.
     *
     * @param thrown the failure
     */
    private void assertConflict(Throwable thrown) {
        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(DETAIL_BUSINESS_CHANGED, businessId, VERSION));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.CONFLICT);
    }
}
