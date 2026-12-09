package com.crateo.auth.core.controller;

import static com.crateo.auth.core.constant.AuthWebConstants.JWKS_CACHE_SECONDS;

import com.crateo.auth.core.component.SigningKeys;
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
@RequestMapping("/api/v1/auth/public")
public class JwksController {

    private final SigningKeys signingKeys;

    /**
     * Creates the controller.
     *
     * @param signingKeys the signing keys
     */
    public JwksController(SigningKeys signingKeys) {
        this.signingKeys = signingKeys;
    }

    /**
     * Returns the public keys, cacheable for a few minutes so a new key is picked up soon after it is added.
     *
     * @return the JWK set as JSON
     */
    @GetMapping("/.well-known/jwks.json")
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(JWKS_CACHE_SECONDS)).cachePublic())
                .body(signingKeys.publicKeys().toJSONObject());
    }
}
