package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.signup.SignUpReq;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.signup.NewSignUp;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.auth.core.service.password.PasswordEncoderService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.signup.SignUpRecordService;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Unit tests for {@code SignUpServiceImpl} with every collaborator mocked: the IP limit and email check before the
 * password is hashed, the normalised identity it writes in the system scope, and the audit entry of each outcome,
 * which never differs in what the caller sees.
 */
class SignUpServiceImplTest {

    private static final String PADDING_FORMAT = "  %s  ";
    private static final String TYPED_EMAIL = String.format(PADDING_FORMAT, EMAIL.toUpperCase());
    private static final String RATE_LIMITED = "Too many requests";
    private static final String NOT_AN_EMAIL = "not-an-email";
    private static final String DUPLICATE_EMAIL = "Duplicate entry for key ux_app_user_email";

    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final SignUpRecordService signUpRecordService = mock(SignUpRecordService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final PasswordEncoderService passwordEncoderService = mock(PasswordEncoderService.class);
    private final VerificationResendService verificationResendService = mock(VerificationResendService.class);
    private final SignUpServiceImpl signUpService = new SignUpServiceImpl(rateLimitService, signUpRecordService,
            securityAuditService, passwordEncoderService, verificationResendService);

    private final UUID userId = Ids.newId();

    /**
     * Verifies a client IP over its budget is refused before the password is hashed or anything is written.
     */
    @Test
    void refusesIpOverBudget() {
        CrateoException limited = new CrateoException(CommonErrorCode.RATE_LIMITED, RATE_LIMITED);
        doThrow(limited).when(rateLimitService).requireIpAllowed(RateLimitScope.SIGN_UP, CLIENT_IP);

        assertThat(catchThrowable(() -> signUpService.signUp(request(EMAIL, null), CLIENT_IP))).isSameAs(limited);
        verifyNoInteractions(passwordEncoderService, signUpRecordService, securityAuditService);
    }

    /**
     * Verifies an email that is not shaped like one once trimmed is refused before the password is hashed.
     */
    @Test
    void refusesMalformedEmailBeforeHashing() {
        Throwable thrown = catchThrowable(() -> signUpService.signUp(request(NOT_AN_EMAIL, null), CLIENT_IP));

        assertThat(thrown).isInstanceOf(CrateoException.class);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
        verifyNoInteractions(passwordEncoderService, signUpRecordService, securityAuditService);
    }

    /**
     * Verifies the sign-up is written in the system scope with the names and business name trimmed, the email
     * normalised and the password's hash, and is audited as {@code SUCCESS} with the new user.
     */
    @Test
    void writesNormalisedSignUpAndAuditsSuccess() {
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(signUpRecordService.open(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return Optional.of(userId);
        });

        signUpService.signUp(paddedRequest(String.format(PADDING_FORMAT, OTHER_NAMES)), CLIENT_IP);

        assertThat(written()).isEqualTo(new NewSignUp(BUSINESS_NAME,
                new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL), PASSWORD_HASH));
        verifyAudit(AuditOutcome.SUCCESS, userId);
        verifyNoInteractions(verificationResendService);
        assertThat(TenantContext.isSystem()).isFalse();
    }

    /**
     * Verifies other names that are missing or blank are stored as none.
     *
     * @param otherNames the other names as sent
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void storesNoOtherNamesWhenNoneGiven(@Nullable String otherNames) {
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(signUpRecordService.open(any())).thenReturn(Optional.of(userId));

        signUpService.signUp(request(EMAIL, otherNames), CLIENT_IP);

        assertThat(written().identity().otherNames()).isNull();
    }

    /**
     * Verifies an email that already has an account writes nothing, returns as for a new account, is audited as
     * {@code EMAIL_TAKEN} with no user, and has its owner emailed about it, with the normalised email, in the system
     * scope.
     */
    @Test
    void auditsEmailTakenWhenAccountExists() {
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(signUpRecordService.open(any())).thenReturn(Optional.empty());
        doAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return null;
        }).when(verificationResendService).sendAfterSignUp(EMAIL, CLIENT_IP);

        signUpService.signUp(paddedRequest(OTHER_NAMES), CLIENT_IP);

        verifyAudit(AuditOutcome.EMAIL_TAKEN, null);
        verify(verificationResendService).sendAfterSignUp(EMAIL, CLIENT_IP);
    }

    /**
     * Verifies a sign-up that lost the email to one running at the same moment (the unique email refused it) returns
     * as for a new account, is audited as {@code EMAIL_TAKEN}, and has the account's owner emailed about it.
     */
    @Test
    void auditsEmailTakenWhenAConcurrentSignUpWins() {
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(signUpRecordService.open(any())).thenThrow(new DataIntegrityViolationException(DUPLICATE_EMAIL));

        signUpService.signUp(request(EMAIL, null), CLIENT_IP);

        verifyAudit(AuditOutcome.EMAIL_TAKEN, null);
        verify(verificationResendService).sendAfterSignUp(EMAIL, CLIENT_IP);
    }

    /**
     * Builds a valid request with {@code email} and {@code otherNames}.
     *
     * @param email      the address as typed
     * @param otherNames the other names as sent
     * @return the request
     */
    private static SignUpReq request(String email, @Nullable String otherNames) {
        return new SignUpReq(BUSINESS_NAME, FIRST_NAME, LAST_NAME, otherNames, email, NEW_PASSWORD);
    }

    /**
     * Builds a request whose business name, names and email carry surrounding spaces, and whose email is upper-cased.
     *
     * @param otherNames the other names as sent
     * @return the request
     */
    private static SignUpReq paddedRequest(String otherNames) {
        return new SignUpReq(String.format(PADDING_FORMAT, BUSINESS_NAME), String.format(PADDING_FORMAT, FIRST_NAME),
                String.format(PADDING_FORMAT, LAST_NAME), otherNames, TYPED_EMAIL, NEW_PASSWORD);
    }

    /**
     * Returns the sign-up handed to {@code SignUpRecordService.open}.
     *
     * @return the written sign-up
     */
    private NewSignUp written() {
        ArgumentCaptor<NewSignUp> captor = ArgumentCaptor.forClass(NewSignUp.class);
        verify(signUpRecordService).open(captor.capture());
        return captor.getValue();
    }

    /**
     * Verifies one {@code SIGN_UP} audit entry with {@code outcome}, {@code userId} and the client IP.
     *
     * @param outcome the expected outcome
     * @param userId  the expected user, if any
     */
    private void verifyAudit(AuditOutcome outcome, @Nullable UUID userId) {
        verify(securityAuditService).audit(new AuditEntry(AuditAction.SIGN_UP, outcome, userId, null, CLIENT_IP));
    }
}
