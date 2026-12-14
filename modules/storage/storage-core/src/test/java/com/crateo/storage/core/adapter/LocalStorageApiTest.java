package com.crateo.storage.core.adapter;

import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.KEY;
import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.StorageTestFixtures.storeCommand;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.storage.api.dto.command.DeleteFileCommand;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.query.FileUrlQuery;
import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.api.dto.result.StoredFileResult;
import com.crateo.storage.core.service.StoredFileService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalStorageApi}: each call runs in the named business's tenant scope, a caller already in
 * that scope is joined, and one holding another business's or the system scope is refused.
 */
class LocalStorageApiTest {

    private static final String URL = "https://crateo-files.s3.af-south-1.amazonaws.com/public/a/b";
    private static final Optional<TenantId> EXPECTED_SCOPE = Optional.of(TenantId.of(BUSINESS_ID));

    private final StoredFileService storedFileService = mock(StoredFileService.class);
    private final LocalStorageApi localStorageApi = new LocalStorageApi(storedFileService);
    private final UUID fileId = Ids.newId();
    private final StoreFileCommand storeCommand = storeCommand(png(LOGO_SIDE, LOGO_SIDE));
    private final FileUrlQuery query = new FileUrlQuery(BUSINESS_ID, fileId, PURPOSE);
    private final DeleteFileCommand deleteCommand = new DeleteFileCommand(KEY, BUSINESS_ID, fileId, PURPOSE);

    /**
     * Verifies no test leaves a tenant scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies {@code store} hands the command to the service inside the business's scope and returns its result.
     */
    @Test
    void storesInItsTenantScope() {
        StoredFileResult stored = new StoredFileResult(fileId, CONTENT_TYPE_PNG, storeCommand.content().length);
        when(storedFileService.store(storeCommand)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(EXPECTED_SCOPE);
            return stored;
        });

        assertThat(localStorageApi.store(storeCommand)).isSameAs(stored);
    }

    /**
     * Verifies {@code fileUrl} hands the query to the service inside the business's scope and returns its link.
     */
    @Test
    void linksInItsTenantScope() {
        FileUrlResult link = new FileUrlResult(URL, null);
        when(storedFileService.fileUrl(query)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(EXPECTED_SCOPE);
            return link;
        });

        assertThat(localStorageApi.fileUrl(query)).isSameAs(link);
    }

    /**
     * Verifies {@code delete} hands the command to the service inside the business's scope.
     */
    @Test
    void deletesInItsTenantScope() {
        doAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(EXPECTED_SCOPE);
            return null;
        }).when(storedFileService).delete(deleteCommand);

        localStorageApi.delete(deleteCommand);

        verify(storedFileService).delete(deleteCommand);
    }

    /**
     * Verifies a caller already in the same business's scope is joined by every call.
     */
    @Test
    void joinsTheSameTenantScope() {
        TenantContext.runAs(TenantId.of(BUSINESS_ID), () -> {
            localStorageApi.store(storeCommand);
            localStorageApi.fileUrl(query);
            localStorageApi.delete(deleteCommand);
        });

        verify(storedFileService).store(storeCommand);
        verify(storedFileService).fileUrl(query);
        verify(storedFileService).delete(deleteCommand);
    }

    /**
     * Verifies every call refuses a caller holding another business's scope before the service runs.
     */
    @Test
    void refusesAnotherTenantScope() {
        TenantId otherBusiness = TenantId.of(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness, () -> localStorageApi.store(storeCommand)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness, () -> localStorageApi.fileUrl(query)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness, () -> localStorageApi.delete(deleteCommand)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(storedFileService);
    }

    /**
     * Verifies every call refuses a caller holding the system scope before the service runs.
     */
    @Test
    void refusesTheSystemScope() {
        assertThatThrownBy(() -> TenantContext.runAsSystem(() -> localStorageApi.store(storeCommand)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TenantContext.runAsSystem(() -> localStorageApi.fileUrl(query)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TenantContext.runAsSystem(() -> localStorageApi.delete(deleteCommand)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(storedFileService);
    }
}
