package com.crateo.auth.core.component;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Signs JWTs with the active key: RS256, with its {@code kid} in the header so a verifier picks the right public key
 * from the JWKS.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 */
@Component
@Validated
public class JwtSigner {

    private final JwtEncoder encoder;
    private final String keyId;

    /**
     * Creates the signer.
     *
     * @param encoder     the encoder holding the active key
     * @param signingKeys the signing keys, for the active key's ID
     */
    public JwtSigner(JwtEncoder encoder, SigningKeys signingKeys) {
        this.encoder = encoder;
        this.keyId = signingKeys.active().getKeyID();
    }

    /**
     * Signs {@code claims}.
     *
     * @param claims the claims
     * @return the compact JWT
     * @throws ConstraintViolationException                                  when {@code claims} is null
     * @throws org.springframework.security.oauth2.jwt.JwtEncodingException when signing fails
     */
    public String sign(@NotNull JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
