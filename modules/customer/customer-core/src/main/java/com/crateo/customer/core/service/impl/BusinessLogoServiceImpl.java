package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.constant.BusinessConstants.DETAIL_BUSINESS_CHANGED;

import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.service.BusinessLogoService;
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
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code BusinessLogoService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class BusinessLogoServiceImpl implements BusinessLogoService {

    private static final Logger log = LoggerFactory.getLogger(BusinessLogoServiceImpl.class);

    private final StorageApi storageApi;
    private final BusinessService businessService;

    /**
     * Creates the service.
     *
     * @param storageApi      StorageModule's port, which keeps the logo files
     * @param businessService reads the business and saves its logo
     */
    public BusinessLogoServiceImpl(StorageApi storageApi, BusinessService businessService) {
        this.storageApi = storageApi;
        this.businessService = businessService;
    }

    @Override
    public StoredBusinessSettings replaceLogo(BusinessLogoEdit edit, byte[] content) {
        StoredBusinessSettings current = currentAt(edit);
        StoreFileCommand command = new StoreFileCommand(IdempotencyKey.of(Ids.newId()), edit.businessId(),
                FilePurpose.BUSINESS_LOGO, edit.updatedBy(), content);
        StoredFileResult storedFile = storageApi.store(command);
        UUID logoFileId = storedFile.fileId();
        long newVersion;
        try {
            newVersion = businessService.updateLogo(edit, logoFileId);
        } catch (RuntimeException e) {
            deleteLogo(edit.businessId(), logoFileId);
            throw e;
        }
        deleteOldLogo(current);
        return current.withLogo(logoFileId, newVersion);
    }

    @Override
    public StoredBusinessSettings removeLogo(BusinessLogoEdit edit) {
        StoredBusinessSettings current = currentAt(edit);
        if (Objects.isNull(current.logoFileId())) {
            return current;
        }
        long newVersion = businessService.updateLogo(edit, null);
        deleteOldLogo(current);
        return current.withLogo(null, newVersion);
    }

    @Override
    public @Nullable String logoUrl(StoredBusinessSettings stored) {
        UUID logoFileId = stored.logoFileId();
        if (Objects.isNull(logoFileId)) {
            return null;
        }
        FileUrlResult fileUrl = storageApi.fileUrl(
                new FileUrlQuery(stored.businessId(), logoFileId, FilePurpose.BUSINESS_LOGO));
        return fileUrl.url();
    }

    /**
     * Reads the settings of business {@code edit.businessId()}, refusing them unless still at {@code edit.version()},
     * so no file is stored for a change bound to fail.
     *
     * @param edit the business and the version read
     * @return the current settings
     * @throws CrateoException with {@code COMMON_CONFLICT} when the version differs; with {@code COMMON_NOT_FOUND}
     *                         when the business does not exist
     */
    private StoredBusinessSettings currentAt(BusinessLogoEdit edit) {
        StoredBusinessSettings current = businessService.getSettings(edit.businessId());
        if (current.version() != edit.version()) {
            throw new CrateoException(CommonErrorCode.CONFLICT,
                    String.format(DETAIL_BUSINESS_CHANGED, edit.businessId(), edit.version()));
        }
        return current;
    }

    /**
     * Deletes the logo {@code current} pointed at before the change, if it had one.
     *
     * @param current the settings before the change
     */
    private void deleteOldLogo(StoredBusinessSettings current) {
        UUID oldLogoFileId = current.logoFileId();
        if (Objects.nonNull(oldLogoFileId)) {
            deleteLogo(current.businessId(), oldLogoFileId);
        }
    }

    /**
     * Deletes the logo file {@code logoFileId} of business {@code businessId}. A failure is logged, not thrown: the
     * business no longer points at the file, so it only leaves an orphan in storage.
     *
     * @param businessId the business
     * @param logoFileId the file to delete
     */
    private void deleteLogo(UUID businessId, UUID logoFileId) {
        DeleteFileCommand command = new DeleteFileCommand(IdempotencyKey.of(logoFileId), businessId, logoFileId,
                FilePurpose.BUSINESS_LOGO);
        try {
            storageApi.delete(command);
        } catch (RuntimeException e) {
            log.warn("Could not delete logo file {} of business {}; it stays in storage", logoFileId, businessId, e);
        }
    }
}
