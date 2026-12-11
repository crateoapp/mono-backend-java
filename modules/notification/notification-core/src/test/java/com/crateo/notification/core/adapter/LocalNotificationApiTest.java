package com.crateo.notification.core.adapter;

import static com.crateo.notification.core.NotificationTestFixtures.sendEmailCommand;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.dto.result.SendEmailResult;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalNotificationApi}: it queues the email in the system scope, since an email belongs to a
 * user rather than a business, and refuses a caller that holds a business's scope.
 */
class LocalNotificationApiTest {

    private final EmailDeliveryService emailDeliveryService = mock(EmailDeliveryService.class);
    private final LocalNotificationApi localNotificationApi = new LocalNotificationApi(emailDeliveryService);

    /**
     * Verifies no test leaves a scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies {@code sendEmail} hands the command to the service inside the system scope and returns the service's
     * result.
     */
    @Test
    void queuesInTheSystemScope() {
        SendEmailCommand command = sendEmailCommand();
        SendEmailResult queued = new SendEmailResult(Ids.newId());
        when(emailDeliveryService.queue(command)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return queued;
        });

        SendEmailResult result = localNotificationApi.sendEmail(command);

        assertThat(result).isSameAs(queued);
    }

    /**
     * Verifies a caller already in the system scope, e.g. a job, is joined rather than refused.
     */
    @Test
    void joinsTheSystemScope() {
        SendEmailCommand command = sendEmailCommand();
        SendEmailResult queued = new SendEmailResult(Ids.newId());
        when(emailDeliveryService.queue(command)).thenReturn(queued);

        SendEmailResult result = TenantContext.callAsSystem(() -> localNotificationApi.sendEmail(command));

        assertThat(result).isSameAs(queued);
    }

    /**
     * Verifies a caller holding a business's scope is refused before the service runs: it must call from outside its
     * own tenant scope, as a cross-module call would.
     */
    @Test
    void refusesATenantScope() {
        SendEmailCommand command = sendEmailCommand();
        TenantId business = TenantId.of(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAs(business, () -> localNotificationApi.sendEmail(command)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(emailDeliveryService);
    }
}
