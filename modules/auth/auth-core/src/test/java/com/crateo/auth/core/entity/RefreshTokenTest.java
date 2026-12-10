package com.crateo.auth.core.entity;

import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.REUSE_GRACE;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.util.RefreshTokenCodec;
import com.crateo.platform.contracts.id.Ids;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code RefreshToken}'s state checks: expiry at the exact instant, and the reuse grace window measured
 * from rotation, which never applies to a token that was not rotated.
 */
class RefreshTokenTest {

    private static final String TOKEN = "refresh-token";
    private static final Duration JUST_AFTER = Duration.ofMillis(1);

    private final RefreshToken refreshToken = new RefreshToken(Ids.newId(), Ids.newId(), Ids.newId(), Ids.newId(),
            RefreshTokenCodec.hash(TOKEN), NOW, NOW.plus(REFRESH_TTL));

    /**
     * Verifies a new token is neither rotated, revoked, nor inside a grace window.
     */
    @Test
    void newTokenIsLiveAndNotInGrace() {
        assertThat(refreshToken.isRotated()).isFalse();
        assertThat(refreshToken.isRevoked()).isFalse();
        assertThat(refreshToken.wasRotatedWithin(REUSE_GRACE, NOW)).isFalse();
    }

    /**
     * Verifies the grace window covers up to and including {@code rotatedAt + grace}, and not a moment later.
     */
    @Test
    void graceWindowEndsAtRotationPlusGrace() {
        refreshToken.markRotated(NOW);

        assertThat(refreshToken.isRotated()).isTrue();
        assertThat(refreshToken.wasRotatedWithin(REUSE_GRACE, NOW.plus(REUSE_GRACE))).isTrue();
        assertThat(refreshToken.wasRotatedWithin(REUSE_GRACE, NOW.plus(REUSE_GRACE).plus(JUST_AFTER))).isFalse();
    }

    /**
     * Verifies a token counts as expired from its {@code expiresAt} on.
     */
    @Test
    void expiresAtExpiryInstant() {
        assertThat(refreshToken.isExpiredAt(NOW.plus(REFRESH_TTL).minus(JUST_AFTER))).isFalse();
        assertThat(refreshToken.isExpiredAt(NOW.plus(REFRESH_TTL))).isTrue();
    }
}
