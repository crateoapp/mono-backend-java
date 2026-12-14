package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.customer.core.constant.BusinessConstants.DETAIL_BUSINESS_CHANGED;
import static com.crateo.customer.core.constant.BusinessConstants.DETAIL_BUSINESS_NOT_FOUND;
import static com.crateo.customer.core.constant.BusinessConstants.OPERATION_CREATE_BUSINESS;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_COMMAND_IDEMPOTENCY;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_OUTBOX_WRITER;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.api.event.BusinessLogoChanged;
import com.crateo.customer.core.config.CustomerTransactional;
import com.crateo.customer.core.entity.Business;
import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.model.BusinessSettings;
import com.crateo.customer.core.model.BusinessSettingsChange;
import com.crateo.customer.core.model.StoredBusinessSettings;
import com.crateo.customer.core.repo.BusinessRepo;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import java.time.Clock;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * The {@code BusinessService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class BusinessServiceImpl implements BusinessService {

    private static final Logger log = LoggerFactory.getLogger(BusinessServiceImpl.class);

    private final Clock clock;
    private final BusinessRepo businessRepo;
    private final CommandIdempotency commandIdempotency;
    private final OutboxWriter outboxWriter;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each business
     * @param businessRepo       the business rows
     * @param commandIdempotency the customer module's command idempotency
     * @param outboxWriter       the customer module's outbox
     */
    public BusinessServiceImpl(
            Clock clock,
            BusinessRepo businessRepo,
            @Qualifier(CUSTOMER_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency,
            @Qualifier(CUSTOMER_OUTBOX_WRITER) OutboxWriter outboxWriter
    ) {
        this.businessRepo = businessRepo;
        this.commandIdempotency = commandIdempotency;
        this.outboxWriter = outboxWriter;
        this.clock = clock;
    }

    @Override
    @CustomerTransactional
    public BusinessResult create(CreateBusinessCommand command) {
        return commandIdempotency.call(OPERATION_CREATE_BUSINESS, command.idempotencyKey(), command,
                BusinessResult.class, () -> {
                    String name = command.name().trim();
                    businessRepo.save(new Business(command.businessId(), clock.instant(), command.createdBy(),
                            DEFAULT_CURRENCY, name));
                    log.info("Created business {} ({}) for user {}", command.businessId(), name,
                            command.createdBy());
                    return new BusinessResult(command.businessId(), name);
                });
    }

    @Override
    @CustomerTransactional(readOnly = true)
    public BusinessResult get(BusinessQuery query) {
        return businessRepo.findResultById(query.businessId())
                .orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND,
                        String.format(DETAIL_BUSINESS_NOT_FOUND, query.businessId())));
    }

    @Override
    @CustomerTransactional(readOnly = true)
    public StoredBusinessSettings getSettings(UUID businessId) {
        return businessRepo.findById(businessId)
                .map(StoredBusinessSettings::from)
                .orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND,
                        String.format(DETAIL_BUSINESS_NOT_FOUND, businessId)));
    }

    @Override
    @CustomerTransactional
    public StoredBusinessSettings updateSettings(BusinessSettingsChange change) {
        UUID businessId = change.businessId();
        BusinessSettings settings = change.settings();
        int updated = businessRepo.updateSettings(businessId, clock.instant(), change.version(), change.updatedBy(),
                settings);
        requireChanged(updated, businessId, change.version());
        UUID logoFileId = businessRepo.findLogoFileIdById(businessId).orElse(null);
        long newVersion = Math.incrementExact(change.version());
        outboxWriter.write(settings.changedEvent(businessId), newVersion);
        log.info("Saved settings of business {} ({}) as version {} by user {}", businessId, settings.name(),
                newVersion, change.updatedBy());
        return StoredBusinessSettings.of(businessId, settings, newVersion, logoFileId);
    }

    @Override
    @CustomerTransactional
    public long updateLogo(BusinessLogoEdit edit, @Nullable UUID logoFileId) {
        UUID businessId = edit.businessId();
        int updated = businessRepo.updateLogo(businessId, clock.instant(), edit.version(), edit.updatedBy(),
                logoFileId);
        requireChanged(updated, businessId, edit.version());
        long newVersion = Math.incrementExact(edit.version());
        outboxWriter.write(new BusinessLogoChanged(businessId, logoFileId), newVersion);
        log.info("Set logo of business {} to file {} as version {} by user {}", businessId, logoFileId, newVersion,
                edit.updatedBy());
        return newVersion;
    }

    /**
     * Refuses a conditional update of business {@code businessId} that changed no row.
     *
     * @param updated    the rows the update changed
     * @param businessId the business
     * @param version    the version the update required
     * @throws CrateoException with {@code COMMON_CONFLICT} when {@code updated} is {@code NO_ROWS_CHANGED}
     */
    private static void requireChanged(int updated, UUID businessId, long version) {
        if (updated == NO_ROWS_CHANGED) {
            throw new CrateoException(CommonErrorCode.CONFLICT,
                    String.format(DETAIL_BUSINESS_CHANGED, businessId, version));
        }
    }
}
