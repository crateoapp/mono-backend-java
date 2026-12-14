package com.crateo.customer.api.event;

import static com.crateo.customer.api.CustomerApiConstants.AGGREGATE_BUSINESS;
import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_LOGO_CHANGED_VERSION;
import static com.crateo.customer.api.CustomerApiConstants.EVENT_BUSINESS_LOGO_CHANGED;
import static com.crateo.customer.api.CustomerApiConstants.TOPIC_BUSINESS_LOGO_CHANGED;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business's logo was uploaded, replaced or removed. It shares the business's aggregate version with
 * {@code BusinessProfileChanged}, so the envelope orders the two.
 *
 * @param businessId the business, also the aggregate ID and Kafka key
 * @param logoFileId the StorageModule file now holding the logo, or {@code null} once it is removed
 */
public record BusinessLogoChanged(
        @NotNull UUID businessId,
        @Nullable UUID logoFileId
) implements DomainEvent {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} is null
     */
    public BusinessLogoChanged {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
    }

    @Override
    public @NonNull String eventType() {
        return EVENT_BUSINESS_LOGO_CHANGED;
    }

    @Override
    public int eventVersion() {
        return BUSINESS_LOGO_CHANGED_VERSION;
    }

    @Override
    public @NonNull String aggregateType() {
        return AGGREGATE_BUSINESS;
    }

    @Override
    public @NonNull String aggregateId() {
        return businessId.toString();
    }

    @Override
    public @NonNull String topic() {
        return TOPIC_BUSINESS_LOGO_CHANGED;
    }
}
