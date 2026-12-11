package com.crateo.notification.api.dto.result;

import static com.crateo.notification.api.NotificationApiConstants.FIELD_DELIVERY_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The result of {@code NotificationApi.sendEmail}.
 *
 * @param deliveryId the ID of the stored email delivery, for support and tracing
 */
public record SendEmailResult(@NotNull UUID deliveryId) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code deliveryId} is null
     */
    public SendEmailResult {
        Guards.requireNonNull(deliveryId, FIELD_DELIVERY_ID);
    }
}
