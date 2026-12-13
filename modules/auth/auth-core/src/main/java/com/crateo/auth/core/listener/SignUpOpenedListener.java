package com.crateo.auth.core.listener;

import static com.crateo.auth.core.constant.signup.SignUpConstants.AUTH_SIGN_UP_EXECUTOR;

import com.crateo.auth.core.model.signup.SignUpOpenedEvent;
import com.crateo.auth.core.service.signup.SignUpSagaService;
import jakarta.validation.constraints.NotNull;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.validation.annotation.Validated;

/**
 * Observes {@code SignUpOpenedEvent} and runs the sign-up's saga once the transaction that wrote it has committed, on
 * the {@code authSignUpExecutor} pool, so the sign-up request never waits for other modules and takes about as long
 * whether its email already had an account. It never fires when that transaction rolls back. Anything this
 * misses (a full pool, a stopped instance, a failed step) is picked up by {@code SignUpRecoveryJob}.
 *
 * <p>{@code @Validated}: the constraint below is checked on every call through the Spring proxy.
 */
@Component
@Validated
public class SignUpOpenedListener {

    private final SignUpSagaService signUpSagaService;

    /**
     * Creates the listener.
     *
     * @param signUpSagaService runs sign-up sagas
     */
    public SignUpOpenedListener(SignUpSagaService signUpSagaService) {
        this.signUpSagaService = signUpSagaService;
    }

    /**
     * Runs the saga of {@code event}'s sign-up. The pool's threads carry no {@code TenantContext} scope, which the saga
     * needs: each of its steps sets its own. An exception reaches Spring's handler for uncaught async exceptions,
     * which logs it; the sign-up stays due for {@code SignUpRecoveryJob}.
     *
     * @param event the written sign-up
     */
    @Async(AUTH_SIGN_UP_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSignUpOpened(@NotNull SignUpOpenedEvent event) {
        signUpSagaService.resume(event.signUpId());
    }
}
