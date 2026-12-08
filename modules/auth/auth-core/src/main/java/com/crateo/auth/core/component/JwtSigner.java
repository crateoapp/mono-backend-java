package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.TokenConstants.FIELD_CLAIMS;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_ENCODER;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_KEYS;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Signs JWTs with the active key: RS256, with its {@code kid} in the header so a verifier picks the right public key
 * from the JWKS.
 */
@Component
public class JwtSigner {

    private final JwtEncoder encoder;
    private final String keyId;

    /**
     * Creates the signer.
     *
     * @param encoder the encoder holding the active key
     * @param keys    the signing keys, for the active key's ID
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public JwtSigner(@NotNull JwtEncoder encoder, @NotNull SigningKeys keys) {
        Guards.requireNonNull(encoder, FIELD_ENCODER);
        Guards.requireNonNull(keys, FIELD_KEYS);
        this.encoder = encoder;
        this.keyId = keys.active().getKeyID();
    }

    /**
     * Signs {@code claims}.
     *
     * @param claims the claims
     * @return the compact JWT
     * @throws org.springframework.security.oauth2.jwt.JwtEncodingException when signing fails
     * @throws com.crateo.platform.contracts.error.CrateoException          with {@code COMMON_VALIDATION_FAILED} when
     *                                                                      {@code claims} is null
     */
    public String sign(@NotNull JwtClaimsSet claims) {
        Guards.requireNonNull(claims, FIELD_CLAIMS);
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
