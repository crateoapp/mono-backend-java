package com.crateo.notification.core.adapter;

import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_MODE_PROPERTY;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;

import com.crateo.notification.api.NotificationApi;
import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.dto.result.SendEmailResult;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.platform.core.tenant.TenantContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code NotificationApi}, active while {@code crateo.modules.notification.mode} is {@code local} (the
 * default). Emails belong to users, not businesses, so it enters the system scope, then hands the command to its
 * service, which opens the transaction.
 *
 * <p>{@code @Validated}: the constraints declared on {@code NotificationApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = NOTIFICATION_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalNotificationApi implements NotificationApi {

    private final EmailDeliveryService emailDeliveryService;

    /**
     * Creates the adapter.
     *
     * @param emailDeliveryService queues emails
     */
    public LocalNotificationApi(EmailDeliveryService emailDeliveryService) {
        this.emailDeliveryService = emailDeliveryService;
    }

    @Override
    public SendEmailResult sendEmail(SendEmailCommand command) {
        return TenantContext.callAsSystem(() -> emailDeliveryService.queue(command));
    }
}
