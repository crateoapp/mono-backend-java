package com.crateo.platform.security.actor;

import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.security.authentication.CrateoAuthentication;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * The current actor is the user whose access token authenticated the current request. Work with no such request
 * (Kafka consumers, scheduled jobs, public routes) has no actor and counts as a system action.
 *
 * <p>Registered only in a servlet web application: without one there are no requests, so platform code finds no
 * {@code CurrentActor} at all and treats work as a system action.
 */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityCurrentActor implements CurrentActor {

    @Override
    public @NonNull Optional<UUID> userId() {
        return CrateoAuthentication.currentPrincipal().map(CrateoPrincipal::userId);
    }
}
