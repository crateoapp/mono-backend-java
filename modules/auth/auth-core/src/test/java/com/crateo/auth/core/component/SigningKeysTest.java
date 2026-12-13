package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.pem;
import static com.crateo.auth.core.constant.session.TokenConstants.EPHEMERAL_KEY_ID_FORMAT;
import static com.crateo.auth.core.constant.session.TokenConstants.MIN_RSA_KEY_BITS;
import static com.crateo.auth.core.constant.session.TokenConstants.MSG_DUPLICATE_SIGNING_KEY;
import static com.crateo.auth.core.constant.session.TokenConstants.MSG_INVALID_SIGNING_KEY;
import static com.crateo.auth.core.constant.session.TokenConstants.MSG_NO_SIGNING_KEY;
import static com.crateo.auth.core.constant.session.TokenConstants.MSG_WEAK_SIGNING_KEY;
import static com.crateo.auth.core.constant.session.TokenConstants.RSA_ALGORITHM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties.SigningKey;
import com.crateo.auth.core.config.AuthProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPrivateKeySpec;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SigningKeys}: loading configured PKCS#8 PEM keys (the first one signs, all are published),
 * the ephemeral fallback, and every way a configured key is refused at startup.
 */
class SigningKeysTest {

    private static final String ACTIVE_ID = "key-2026-12";
    private static final String OLD_ID = "key-2026-06";
    private static final String NEWLINE = "\n";
    private static final String ESCAPED_NEWLINE = "\\n";
    private static final String NOT_BASE64 = pem("%%%");
    private static final String EC_ALGORITHM = "EC";
    private static final int WEAK_KEY_BITS = 1024;
    private static final int EC_KEY_BITS = 256;
    private static final String EPHEMERAL_ID_PREFIX = String.format(EPHEMERAL_KEY_ID_FORMAT, "");

    private static KeyPair activePair;
    private static KeyPair oldPair;
    private static String activePem;
    private static String oldPem;

    /**
     * Generates the two RSA keys the tests configure, once.
     *
     * @throws GeneralSecurityException when RSA is not available
     */
    @BeforeAll
    static void generateKeys() throws GeneralSecurityException {
        activePair = generate(RSA_ALGORITHM, MIN_RSA_KEY_BITS);
        oldPair = generate(RSA_ALGORITHM, MIN_RSA_KEY_BITS);
        activePem = pemOf(activePair);
        oldPem = pemOf(oldPair);
    }

    /**
     * Verifies the first configured key signs, and every configured key is published without its private half.
     */
    @Test
    void firstConfiguredKeySignsAndAllArePublished() {
        SigningKeys signingKeys = new SigningKeys(properties(
                List.of(new SigningKey(ACTIVE_ID, activePem), new SigningKey(OLD_ID, oldPem)), false));

        RSAKey active = signingKeys.active();
        assertThat(active.getKeyID()).isEqualTo(ACTIVE_ID);
        assertThat(active.isPrivate()).isTrue();
        assertThat(active.getKeyUse()).isEqualTo(KeyUse.SIGNATURE);
        assertThat(active.getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(active.getModulus().decodeToBigInteger())
                .isEqualTo(((RSAPublicKey) activePair.getPublic()).getModulus());
        assertThat(signingKeys.publicKeys().getKeys()).extracting(JWK::getKeyID).containsExactly(ACTIVE_ID, OLD_ID);
        assertThat(signingKeys.publicKeys().getKeys()).noneMatch(JWK::isPrivate);
    }

    /**
     * Verifies a PEM whose line breaks arrive as literal {@code \n}, as from an environment variable, still loads.
     */
    @Test
    void loadsPemWithEscapedNewlines() {
        String escaped = activePem.replace(NEWLINE, ESCAPED_NEWLINE);

        SigningKeys signingKeys = new SigningKeys(properties(List.of(new SigningKey(ACTIVE_ID, escaped)), false));

        assertThat(signingKeys.active().getKeyID()).isEqualTo(ACTIVE_ID);
    }

    /**
     * Verifies that with no configured key and {@code ephemeral} on, a fresh key signs and is the only one published.
     */
    @Test
    void generatesEphemeralKeyWhenAllowed() {
        SigningKeys signingKeys = new SigningKeys(properties(List.of(), true));

        assertThat(signingKeys.active().getKeyID()).startsWith(EPHEMERAL_ID_PREFIX);
        assertThat(signingKeys.active().size()).isEqualTo(MIN_RSA_KEY_BITS);
        assertThat(signingKeys.publicKeys().getKeys()).extracting(JWK::getKeyID)
                .containsExactly(signingKeys.active().getKeyID());
    }

    /**
     * Verifies startup fails when no key is configured and {@code ephemeral} is off.
     */
    @Test
    void refusesNoKeyWithoutEphemeral() {
        assertThatIllegalStateException().isThrownBy(() -> new SigningKeys(properties(List.of(), false)))
                .withMessage(MSG_NO_SIGNING_KEY);
    }

    /**
     * Verifies startup fails when two configured keys share an id, since tokens name their key by id.
     */
    @Test
    void refusesDuplicateIds() {
        List<SigningKey> keys = List.of(new SigningKey(ACTIVE_ID, activePem), new SigningKey(ACTIVE_ID, oldPem));

        assertThatIllegalStateException().isThrownBy(() -> new SigningKeys(properties(keys, false)))
                .withMessage(String.format(MSG_DUPLICATE_SIGNING_KEY, ACTIVE_ID));
    }

    /**
     * Verifies startup fails for a key that is not Base64, naming the key but never its content.
     */
    @Test
    void refusesMalformedPem() {
        List<SigningKey> keys = List.of(new SigningKey(ACTIVE_ID, NOT_BASE64));

        assertThatIllegalStateException().isThrownBy(() -> new SigningKeys(properties(keys, false)))
                .withMessage(String.format(MSG_INVALID_SIGNING_KEY, ACTIVE_ID));
    }

    /**
     * Verifies startup fails for a valid PKCS#8 key that is not RSA.
     *
     * @throws GeneralSecurityException when EC is not available
     */
    @Test
    void refusesNonRsaKey() throws GeneralSecurityException {
        List<SigningKey> keys = List.of(new SigningKey(ACTIVE_ID, pemOf(generate(EC_ALGORITHM, EC_KEY_BITS))));

        assertThatIllegalStateException().isThrownBy(() -> new SigningKeys(properties(keys, false)))
                .withMessage(String.format(MSG_INVALID_SIGNING_KEY, ACTIVE_ID));
    }

    /**
     * Verifies startup fails for an RSA private key without its CRT parameters, from which the public half can't be
     * derived.
     *
     * @throws GeneralSecurityException when RSA is not available
     */
    @Test
    void refusesRsaKeyWithoutCrtParameters() throws GeneralSecurityException {
        RSAPrivateCrtKey full = (RSAPrivateCrtKey) activePair.getPrivate();
        PrivateKey bare = KeyFactory.getInstance(RSA_ALGORITHM)
                .generatePrivate(new RSAPrivateKeySpec(full.getModulus(), full.getPrivateExponent()));
        String pem = pemOf(bare);

        assertThatIllegalStateException()
                .isThrownBy(() -> new SigningKeys(properties(List.of(new SigningKey(ACTIVE_ID, pem)), false)))
                .withMessage(String.format(MSG_INVALID_SIGNING_KEY, ACTIVE_ID));
    }

    /**
     * Verifies startup fails for an RSA key shorter than {@code MIN_RSA_KEY_BITS}.
     *
     * @throws GeneralSecurityException when RSA is not available
     */
    @Test
    void refusesWeakKey() throws GeneralSecurityException {
        List<SigningKey> keys = List.of(new SigningKey(ACTIVE_ID, pemOf(generate(RSA_ALGORITHM, WEAK_KEY_BITS))));

        assertThatIllegalStateException().isThrownBy(() -> new SigningKeys(properties(keys, false)))
                .withMessage(String.format(MSG_WEAK_SIGNING_KEY, ACTIVE_ID, WEAK_KEY_BITS, MIN_RSA_KEY_BITS));
    }

    /**
     * Returns auth settings carrying only the given key settings.
     *
     * @param signing   the configured keys
     * @param ephemeral whether a throwaway key may be generated
     * @return the settings
     */
    private static AuthProperties properties(List<SigningKey> signing, boolean ephemeral) {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.keys()).thenReturn(new AuthProperties.Keys(signing, ephemeral));
        return properties;
    }

    /**
     * Generates a key pair.
     *
     * @param algorithm the algorithm
     * @param bits      the key size
     * @return the pair
     * @throws GeneralSecurityException when {@code algorithm} is not available
     */
    private static KeyPair generate(String algorithm, int bits) throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance(algorithm);
        generator.initialize(bits);
        return generator.generateKeyPair();
    }

    /**
     * Encodes the private half of {@code pair} as a PKCS#8 PEM.
     *
     * @param pair the key pair
     * @return the PEM text
     */
    private static String pemOf(KeyPair pair) {
        return pemOf(pair.getPrivate());
    }

    /**
     * Encodes {@code privateKey} as a PKCS#8 PEM.
     *
     * @param privateKey the private key
     * @return the PEM text
     */
    private static String pemOf(PrivateKey privateKey) {
        return pem(Base64.getMimeEncoder().encodeToString(privateKey.getEncoded()));
    }
}
