package com.crateo.auth.core;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.pem;
import static com.crateo.auth.core.constant.AuthWebConstants.REFRESH_REQUEST_TO_STRING;
import static com.crateo.auth.core.constant.AuthWebConstants.SELECTION_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.AuthWebConstants.SELECT_BUSINESS_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.AuthWebConstants.SIGN_IN_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.AuthWebConstants.TOKEN_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.password.PasswordResetConstants.CONFIRM_PASSWORD_RESET_REQUEST_TO_STRING;
import static com.crateo.auth.core.constant.password.PasswordResetConstants.PASSWORD_CHANGE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.password.PasswordResetConstants.PASSWORD_RESET_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.session.TokenConstants.ISSUED_TOKEN_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.session.TokenConstants.SIGNING_KEY_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.session.TokenConstants.TOKEN_TYPE_BEARER;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.RESEND_VERIFICATION_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.VERIFY_EMAIL_REQUEST_TO_STRING;
import static com.crateo.auth.core.constant.signup.SignUpConstants.SIGN_UP_REQUEST_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.dto.request.invite.InviteReq;
import com.crateo.auth.core.dto.request.password.ConfirmPasswordResetReq;
import com.crateo.auth.core.dto.request.password.PasswordResetReq;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.dto.request.session.RefreshReq;
import com.crateo.auth.core.dto.request.session.SelectBusinessReq;
import com.crateo.auth.core.dto.request.session.SignInReq;
import com.crateo.auth.core.dto.request.signup.ResendVerificationReq;
import com.crateo.auth.core.dto.request.signup.SignUpReq;
import com.crateo.auth.core.dto.request.signup.VerifyEmailReq;
import com.crateo.auth.core.dto.response.session.SelectionRes;
import com.crateo.auth.core.dto.response.session.TokenRes;
import com.crateo.auth.core.model.password.PasswordChange;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Verifies every auth type that carries a credential prints it masked, so logging a request, response, token or key
 * setting never leaks a password, token or private key.
 */
class LogSafeToStringTest {

    private static final String SECRET_TOKEN = "eyJhbGciOiJSUzI1NiJ9.secret.token";
    private static final String OTHER_SECRET_TOKEN = "refresh-secret-token";
    private static final String KEY_ID = "key-2026-12";
    private static final String PRIVATE_KEY = pem("c2VjcmV0LWtleS1ib2R5");

    private final UUID businessId = Ids.newId();
    private final Instant expiresAt = NOW.plus(REFRESH_TTL);

    /**
     * Verifies {@code SignInReq} masks the email and hides the password.
     */
    @Test
    void signInRequestHidesPassword() {
        String text = new SignInReq(EMAIL, PASSWORD).toString();

        assertThat(text).isEqualTo(String.format(SIGN_IN_REQUEST_TO_STRING_FORMAT, Emails.mask(EMAIL)))
                .doesNotContain(PASSWORD, EMAIL);
    }

    /**
     * Verifies {@code SignUpReq} masks the email and hides the names, business name and password.
     */
    @Test
    void signUpRequestHidesPassword() {
        String text = new SignUpReq(BUSINESS_NAME, FIRST_NAME, LAST_NAME, null, EMAIL, NEW_PASSWORD).toString();

        assertThat(text).isEqualTo(String.format(SIGN_UP_REQUEST_TO_STRING_FORMAT, Emails.mask(EMAIL)))
                .doesNotContain(NEW_PASSWORD, EMAIL, FIRST_NAME, LAST_NAME, BUSINESS_NAME);
    }

    /**
     * Verifies {@code RefreshReq} and {@code SelectBusinessReq} hide their tokens.
     */
    @Test
    void requestsHideTokens() {
        assertThat(new RefreshReq(SECRET_TOKEN)).hasToString(REFRESH_REQUEST_TO_STRING);
        assertThat(new SelectBusinessReq(SECRET_TOKEN, businessId).toString())
                .isEqualTo(String.format(SELECT_BUSINESS_REQUEST_TO_STRING_FORMAT, businessId))
                .doesNotContain(SECRET_TOKEN);
    }

    /**
     * Verifies {@code VerifyEmailReq} hides its token and {@code ResendVerificationReq} masks the email.
     */
    @Test
    void verificationRequestsHideTokenAndEmail() {
        assertThat(new VerifyEmailReq(SECRET_TOKEN)).hasToString(VERIFY_EMAIL_REQUEST_TO_STRING);
        assertThat(new ResendVerificationReq(EMAIL).toString())
                .isEqualTo(String.format(RESEND_VERIFICATION_REQUEST_TO_STRING_FORMAT, Emails.mask(EMAIL)))
                .doesNotContain(EMAIL);
    }

    /**
     * Verifies {@code InviteReq} masks the invitee's email but keeps the roles.
     */
    @Test
    void inviteRequestMasksEmail() {
        List<RoleReq> roles = List.of(new RoleReq(null, Role.ACCOUNTANT));

        assertThat(new InviteReq(EMAIL, roles).toString())
                .isEqualTo(String.format(INVITE_REQUEST_TO_STRING_FORMAT, Emails.mask(EMAIL), roles))
                .doesNotContain(EMAIL);
    }

    /**
     * Verifies {@code PasswordResetReq} masks the email, {@code ConfirmPasswordResetReq} hides the token and the new
     * password, and {@code PasswordChange} masks the email but keeps the version.
     */
    @Test
    void passwordResetRecordsHideSecrets() {
        assertThat(new PasswordResetReq(EMAIL).toString())
                .isEqualTo(String.format(PASSWORD_RESET_REQUEST_TO_STRING_FORMAT, Emails.mask(EMAIL)))
                .doesNotContain(EMAIL);
        assertThat(new ConfirmPasswordResetReq(SECRET_TOKEN, NEW_PASSWORD).toString())
                .isEqualTo(CONFIRM_PASSWORD_RESET_REQUEST_TO_STRING)
                .doesNotContain(SECRET_TOKEN, NEW_PASSWORD);
        assertThat(new PasswordChange(EMAIL, AUTH_VERSION).toString())
                .isEqualTo(String.format(PASSWORD_CHANGE_TO_STRING_FORMAT, Emails.mask(EMAIL), AUTH_VERSION))
                .doesNotContain(EMAIL);
    }

    /**
     * Verifies {@code TokenRes} and {@code SelectionRes} hide every token but keep the ids and expiry times.
     */
    @Test
    void responsesHideTokens() {
        TokenRes tokenRes = new TokenRes(businessId, SECRET_TOKEN, TOKEN_TYPE_BEARER, NOW, OTHER_SECRET_TOKEN,
                expiresAt);
        SelectionRes selectionRes = new SelectionRes(SECRET_TOKEN, expiresAt, List.of(businessId));

        assertThat(tokenRes.toString()).isEqualTo(String.format(TOKEN_RESPONSE_TO_STRING_FORMAT, businessId, NOW,
                expiresAt)).doesNotContain(SECRET_TOKEN, OTHER_SECRET_TOKEN);
        assertThat(selectionRes.toString())
                .isEqualTo(String.format(SELECTION_RESPONSE_TO_STRING_FORMAT, expiresAt, List.of(businessId)))
                .doesNotContain(SECRET_TOKEN);
    }

    /**
     * Verifies {@code IssuedToken} hides its value and {@code SigningKey} hides the private key.
     */
    @Test
    void tokenAndKeyHideSecrets() {
        assertThat(new IssuedToken(SECRET_TOKEN, expiresAt).toString())
                .isEqualTo(String.format(ISSUED_TOKEN_TO_STRING_FORMAT, expiresAt))
                .doesNotContain(SECRET_TOKEN);
        assertThat(new AuthProperties.SigningKey(KEY_ID, PRIVATE_KEY).toString())
                .isEqualTo(String.format(SIGNING_KEY_TO_STRING_FORMAT, KEY_ID))
                .doesNotContain(PRIVATE_KEY);
    }
}
