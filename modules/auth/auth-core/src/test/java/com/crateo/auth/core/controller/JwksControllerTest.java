package com.crateo.auth.core.controller;

import static com.crateo.auth.core.constant.AuthWebConstants.JWKS_CACHE_SECONDS;
import static com.crateo.auth.core.constant.session.TokenConstants.MIN_RSA_KEY_BITS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.SigningKeys;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@code JwksController}: the public key set in RFC 7517 form, cacheable by any client.
 */
class JwksControllerTest {

    private static final String KEY_ID = "test-key";

    /**
     * Verifies the body is the published key set and the response may be cached publicly for
     * {@code JWKS_CACHE_SECONDS}.
     *
     * @throws JOSEException when the key cannot be generated
     */
    @Test
    void servesPublicKeysWithCacheHeader() throws JOSEException {
        RSAKey key = new RSAKeyGenerator(MIN_RSA_KEY_BITS).keyID(KEY_ID).generate();
        JWKSet publicKeys = new JWKSet(key.toPublicJWK());
        SigningKeys signingKeys = mock(SigningKeys.class);
        when(signingKeys.publicKeys()).thenReturn(publicKeys);

        ResponseEntity<Map<String, Object>> response = new JwksController(signingKeys).jwks();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(publicKeys.toJSONObject());
        assertThat(response.getHeaders().getCacheControl()).isEqualTo(
                CacheControl.maxAge(Duration.ofSeconds(JWKS_CACHE_SECONDS)).cachePublic().getHeaderValue());
    }
}
