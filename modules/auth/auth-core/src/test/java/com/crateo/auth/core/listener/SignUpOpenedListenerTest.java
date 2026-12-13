package com.crateo.auth.core.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.model.signup.SignUpOpenedEvent;
import com.crateo.auth.core.service.signup.SignUpSagaService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.tenant.TenantContext;
import jakarta.validation.ConstraintViolationException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code SignUpOpenedListener}: it resumes the event's sign-up with no tenant scope held, and rejects a
 * {@code null} event through the Spring proxy. When it runs (after commit, on the sign-up pool) is Spring's part, set
 * by its annotations.
 */
class SignUpOpenedListenerTest {

    private final SignUpSagaService signUpSagaService = mock(SignUpSagaService.class);
    private final SignUpOpenedListener signUpOpenedListener = new SignUpOpenedListener(signUpSagaService);

    /**
     * Verifies the event's sign-up is handed to {@code resume} with no scope, since each saga step sets its own.
     */
    @Test
    void resumesWithNoScope() {
        UUID signUpId = Ids.newId();
        doAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEmpty();
            assertThat(TenantContext.isSystem()).isFalse();
            return null;
        }).when(signUpSagaService).resume(signUpId);

        signUpOpenedListener.onSignUpOpened(new SignUpOpenedEvent(signUpId));

        verify(signUpSagaService).resume(signUpId);
    }

    /**
     * Verifies a {@code null} event is rejected through method validation before the saga runs.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullEvent() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(SignUpOpenedListener.class, () -> signUpOpenedListener)
                .run(context -> {
                    SignUpOpenedListener proxiedSignUpOpenedListener = context.getBean(SignUpOpenedListener.class);

                    assertThatThrownBy(() -> proxiedSignUpOpenedListener.onSignUpOpened(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    verifyNoInteractions(signUpSagaService);
                });
    }
}
