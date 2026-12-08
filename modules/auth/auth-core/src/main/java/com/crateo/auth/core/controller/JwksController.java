package com.crateo.auth.core.controller;

import static com.crateo.auth.core.constant.AuthWebConstants.AUTH_PUBLIC_PATH;
import static com.crateo.auth.core.constant.AuthWebConstants.JWKS_CACHE_SECONDS;
import static com.crateo.auth.core.constant.AuthWebConstants.JWKS_PATH;

import com.crateo.auth.core.component.SigningKeys;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Publishes the public half of every signing key as a JWK set, where {@code crateo.security.jwt.jwk-set-uri} points.
 * Every module validates access tokens against it.
 */
@RestController
@RequestMapping(AUTH_PUBLIC_PATH)
public class JwksController {

    private final SigningKeys keys;

    /**
     * Creates the controller.
     *
     * @param keys the signing keys
     */
    public JwksController(@NotNull SigningKeys keys) {
        this.keys = keys;
    }

    /**
     * Returns the public keys, cacheable for a few minutes so a new key is picked up soon after it is added.
     *
     * @return the JWK set as JSON
     */
    @GetMapping(JWKS_PATH)
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(JWKS_CACHE_SECONDS)).cachePublic())
                .body(keys.publicKeys().toJSONObject());
    }
}
