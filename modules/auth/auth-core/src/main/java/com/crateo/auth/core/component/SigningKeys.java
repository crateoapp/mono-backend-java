package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.TokenConstants.EMPTY;
import static com.crateo.auth.core.constant.TokenConstants.EPHEMERAL_KEY_ID_FORMAT;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_PROPERTIES;
import static com.crateo.auth.core.constant.TokenConstants.MIN_RSA_KEY_BITS;
import static com.crateo.auth.core.constant.TokenConstants.MSG_DUPLICATE_SIGNING_KEY;
import static com.crateo.auth.core.constant.TokenConstants.MSG_INVALID_SIGNING_KEY;
import static com.crateo.auth.core.constant.TokenConstants.MSG_NO_SIGNING_KEY;
import static com.crateo.auth.core.constant.TokenConstants.MSG_WEAK_SIGNING_KEY;
import static com.crateo.auth.core.constant.TokenConstants.PEM_ARMOR;
import static com.crateo.auth.core.constant.TokenConstants.RSA_ALGORITHM;

import com.crateo.auth.core.config.AuthProperties.SigningKey;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.id.Ids;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.validation.constraints.NotNull;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.collections4.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The RSA keys that sign tokens (design doc §8: RS256, rotated, {@code kid} in the header). The first configured key
 * signs; every configured key's public half is published in the JWKS, so tokens signed by a key being retired stay
 * valid until they expire. To rotate: add the new key first, deploy, and remove the old one once the longest-lived
 * token it signed has expired (the access-token lifetime, 15 minutes by default). Refresh tokens are opaque, not
 * signed, so they survive a rotation.
 *
 * <p>With no key configured, startup fails, unless {@code crateo.auth.keys.ephemeral} is on: then one key is generated
 * in memory, for local runs and tests only, because every instance would sign with a different key.
 */
@Component
public class SigningKeys {

    private static final Logger log = LoggerFactory.getLogger(SigningKeys.class);

    private final RSAKey active;
    private final JWKSet publicKeys;

    /**
     * Loads the configured keys, or generates an ephemeral one when allowed.
     *
     * @param properties the auth settings
     * @throws IllegalStateException when no key is configured and ephemeral keys are off, or a key is not a PKCS#8
     *                               PEM RSA private key of at least {@code MIN_RSA_KEY_BITS} bits, or two keys share an
     *                               ID; the message never contains key material
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public SigningKeys(@NotNull AuthProperties properties) {
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        List<RSAKey> keys = load(properties.keys());
        this.active = keys.getFirst();
        this.publicKeys = new JWKSet(keys.stream().map(RSAKey::toPublicJWK).map(JWK.class::cast).toList());
        log.info("Signing tokens with key {}; publishing {} public key(s)", active.getKeyID(), keys.size());
    }

    /**
     * Returns the key that signs new tokens, with its private half.
     *
     * @return the active key
     */
    public RSAKey active() {
        return active;
    }

    /**
     * Returns the public half of every configured key, for the JWKS endpoint and for checking selection tokens.
     *
     * @return the public keys
     */
    public JWKSet publicKeys() {
        return publicKeys;
    }

    /**
     * Returns the configured keys, or one ephemeral key when none is configured and that is allowed.
     *
     * @param keys the key settings
     * @return the keys, the signing one first
     * @throws IllegalStateException when no key can be used
     */
    private static List<RSAKey> load(AuthProperties.Keys keys) {
        if (CollectionUtils.isNotEmpty(keys.signing())) {
            requireUniqueIds(keys.signing());
            return keys.signing().stream().map(SigningKeys::parse).toList();
        }
        if (!keys.ephemeral()) {
            throw new IllegalStateException(MSG_NO_SIGNING_KEY);
        }
        return List.of(ephemeral());
    }

    /**
     * Checks no two keys share an ID, since the JWKS and the {@code kid} header would be ambiguous.
     *
     * @param keys the configured keys
     * @throws IllegalStateException naming the first repeated ID
     */
    private static void requireUniqueIds(List<SigningKey> keys) {
        Set<String> ids = HashSet.newHashSet(keys.size());
        keys.stream()
                .map(SigningKey::id)
                .filter(id -> !ids.add(id))
                .findFirst()
                .ifPresent(id -> {
                    throw new IllegalStateException(String.format(MSG_DUPLICATE_SIGNING_KEY, id));
                });
    }

    /**
     * Parses one PKCS#8 PEM RSA private key and derives its public half.
     *
     * @param key the configured key
     * @return the key as a JWK, with its private half
     * @throws IllegalStateException when the PEM is not an RSA private key, or the key is too short
     */
    private static RSAKey parse(SigningKey key) {
        try {
            byte[] der = Base64.getDecoder().decode(PEM_ARMOR.matcher(key.privateKey()).replaceAll(EMPTY));
            KeyFactory factory = KeyFactory.getInstance(RSA_ALGORITHM);
            if (!(factory.generatePrivate(new PKCS8EncodedKeySpec(der)) instanceof RSAPrivateCrtKey privateKey)) {
                throw new IllegalStateException(String.format(MSG_INVALID_SIGNING_KEY, key.id()));
            }
            RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
                    new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
            requireStrong(key.id(), publicKey);
            return jwk(key.id(), new KeyPair(publicKey, privateKey));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException(String.format(MSG_INVALID_SIGNING_KEY, key.id()), e);
        }
    }

    /**
     * Checks the key has at least {@code MIN_RSA_KEY_BITS} bits.
     *
     * @param id        the key ID, for the message
     * @param publicKey the key
     * @throws IllegalStateException when it is shorter
     */
    private static void requireStrong(String id, RSAPublicKey publicKey) {
        int bits = publicKey.getModulus().bitLength();
        if (bits < MIN_RSA_KEY_BITS) {
            throw new IllegalStateException(String.format(MSG_WEAK_SIGNING_KEY, id, bits, MIN_RSA_KEY_BITS));
        }
    }

    /**
     * Generates an in-memory key for local runs and tests.
     *
     * @return the key
     * @throws IllegalStateException when the JVM has no RSA, which every Java platform must provide
     */
    private static RSAKey ephemeral() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(RSA_ALGORITHM);
            generator.initialize(MIN_RSA_KEY_BITS);
            String id = String.format(EPHEMERAL_KEY_ID_FORMAT, Ids.newId());
            log.warn("No signing key configured: generated ephemeral key {}. Never run more than one instance like "
                    + "this; configure crateo.auth.keys.signing outside local runs and tests", id);
            return jwk(id, generator.generateKeyPair());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(MSG_NO_SIGNING_KEY, e);
        }
    }

    /**
     * Wraps a key pair as an RS256 signing JWK.
     *
     * @param id   the {@code kid}
     * @param pair the key pair
     * @return the JWK, with its private half
     */
    private static RSAKey jwk(String id, KeyPair pair) {
        return new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey(pair.getPrivate())
                .keyID(id)
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
    }
}
