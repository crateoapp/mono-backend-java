package com.crateo.storage.core.adapter;

import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_MODE_PROPERTY;

import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.storage.api.StorageApi;
import com.crateo.storage.api.dto.command.DeleteFileCommand;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.query.FileUrlQuery;
import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.api.dto.result.StoredFileResult;
import com.crateo.storage.core.service.StoredFileService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code StorageApi}, active while {@code crateo.modules.storage.mode} is {@code local} (the default).
 * Runs each call in the named business's {@code TenantContext} scope, as a remote service would.
 *
 * <p>{@code @Validated}: the constraints declared on {@code StorageApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = STORAGE_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalStorageApi implements StorageApi {

    private final StoredFileService storedFileService;

    /**
     * Creates the adapter.
     *
     * @param storedFileService stores, links and deletes files
     */
    public LocalStorageApi(StoredFileService storedFileService) {
        this.storedFileService = storedFileService;
    }

    @Override
    public StoredFileResult store(StoreFileCommand command) {
        return TenantContext.callAs(TenantId.of(command.businessId()), () -> storedFileService.store(command));
    }

    @Override
    public FileUrlResult fileUrl(FileUrlQuery query) {
        return TenantContext.callAs(TenantId.of(query.businessId()), () -> storedFileService.fileUrl(query));
    }

    @Override
    public void delete(DeleteFileCommand command) {
        TenantContext.runAs(TenantId.of(command.businessId()), () -> storedFileService.delete(command));
    }
}
