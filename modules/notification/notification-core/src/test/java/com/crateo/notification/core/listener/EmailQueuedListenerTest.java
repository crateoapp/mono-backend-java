package com.crateo.notification.core.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.notification.core.model.EmailQueuedEvent;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.tenant.TenantContext;
import jakarta.validation.ConstraintViolationException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code EmailQueuedListener}: it sends the queued email in the system scope, leaves no scope behind, and
 * rejects a {@code null} event through the Spring proxy. When it runs (after commit, on the email pool) is Spring's
 * part, set by its annotations.
 */
class EmailQueuedListenerTest {

    private final EmailDeliveryService emailDeliveryService = mock(EmailDeliveryService.class);
    private final EmailQueuedListener emailQueuedListener = new EmailQueuedListener(emailDeliveryService);

    /**
     * Verifies the event's delivery is handed to {@code deliver} inside the system scope, which is cleared again
     * afterwards.
     */
    @Test
    void deliversInTheSystemScope() {
        UUID deliveryId = Ids.newId();
        doAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return null;
        }).when(emailDeliveryService).deliver(deliveryId);

        emailQueuedListener.onEmailQueued(new EmailQueuedEvent(deliveryId));

        verify(emailDeliveryService).deliver(deliveryId);
        assertThat(TenantContext.isSystem()).isFalse();
    }

    /**
     * Verifies a {@code null} event is rejected through method validation before the service runs.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullEvent() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(EmailQueuedListener.class, () -> emailQueuedListener)
                .run(context -> {
                    EmailQueuedListener proxiedEmailQueuedListener = context.getBean(EmailQueuedListener.class);

                    assertThatThrownBy(() -> proxiedEmailQueuedListener.onEmailQueued(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    verifyNoInteractions(emailDeliveryService);
                });
    }
}
