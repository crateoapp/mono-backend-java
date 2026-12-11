package com.crateo.notification.api;

import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.dto.result.SendEmailResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

/**
 * NotificationModule's port for other modules. Treat every call as remote: today a local adapter answers it in this
 * process, after a split an HTTP client does. The caller holds no {@code TenantContext} scope when it calls: the
 * adapter sets the scope each command needs, as a remote service would.
 */
public interface NotificationApi {

    /**
     * Queues an email from {@code command.template()} to {@code command.recipient()} and returns at once. The email is
     * sent after NotificationModule's transaction commits, off the caller's thread; a failed send is retried with
     * backoff until it is delivered or fails for good, so a return means the email will be attempted, not that it
     * arrived. Idempotent: a repeat with the same {@code idempotencyKey} and command returns the first delivery's ID
     * and sends nothing more.
     *
     * @param command what to send
     * @return the queued delivery
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    SendEmailResult sendEmail(@NotNull @Valid SendEmailCommand command);
}
