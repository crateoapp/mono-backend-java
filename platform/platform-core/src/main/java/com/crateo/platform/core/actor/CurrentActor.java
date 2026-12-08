package com.crateo.platform.core.actor;

import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * Tells platform code which user the current work is done for, e.g. so the outbox can stamp {@code actorUserId} on
 * every event without callers passing it. Platform-security provides the implementation (the authenticated JWT's
 * {@code sub}); until one exists, or when none applies, platform code treats the work as a system action.
 */
public interface CurrentActor {

    /**
     * Returns the ID of the user the current work is done for: the authenticated user of the current request.
     * Empty for system work such as Kafka consumers and scheduled jobs, where no user is signed in.
     *
     * @return the user ID, or empty for system work
     */
    @NonNull Optional<UUID> userId();
}
