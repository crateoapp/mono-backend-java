package com.crateo.platform.security.actor;

import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.security.authentication.CrateoAuthentication;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The current actor is the user whose access token authenticated the current request. Work with no such request
 * (Kafka consumers, scheduled jobs, public routes) has no actor and counts as a system action.
 */
public class SecurityCurrentActor implements CurrentActor {

    @Override
    public @NonNull Optional<UUID> userId() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof CrateoAuthentication authentication
                ? Optional.of(authentication.crateoPrincipal().userId())
                : Optional.empty();
    }
}
