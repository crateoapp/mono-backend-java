package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.signup.ResendVerificationReq;
import com.crateo.auth.core.dto.request.signup.VerifyEmailReq;
import com.crateo.auth.core.dto.response.signup.ResendVerificationRes;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.auth.core.service.signup.VerifyEmailService;
import com.crateo.platform.contracts.response.ApiResult;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Unit tests for {@code EmailVerificationController} called directly, with its services mocked: each request goes on
 * with the caller's address as the client IP, a verification answers {@code 204} and a resend {@code 202} with when
 * the next link may be asked for.
 */
class EmailVerificationControllerTest {

    private static final String TOKEN = "verification-token";

    private final VerifyEmailService verifyEmailService = mock(VerifyEmailService.class);
    private final VerificationResendService verificationResendService = mock(VerificationResendService.class);
    private final EmailVerificationController emailVerificationController =
            new EmailVerificationController(verifyEmailService, verificationResendService);

    private final MockHttpServletRequest request = new MockHttpServletRequest();

    /**
     * Sets the caller's address.
     */
    EmailVerificationControllerTest() {
        request.setRemoteAddr(CLIENT_IP);
    }

    /**
     * Verifies the token is handed on with the remote address and answered {@code 204} with no body.
     */
    @Test
    void verifiesWithNoContent() {
        ResponseEntity<Void> response = emailVerificationController.verify(request, new VerifyEmailReq(TOKEN));

        verify(verifyEmailService).verify(TOKEN, CLIENT_IP);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.hasBody()).isFalse();
    }

    /**
     * Verifies a resend is handed on with the remote address and answered {@code 202} with when the next link may be
     * asked for.
     */
    @Test
    void acceptsResendWithNextTime() {
        when(verificationResendService.resend(EMAIL, CLIENT_IP)).thenReturn(NOW);

        ResponseEntity<ApiResult<ResendVerificationRes>> response =
                emailVerificationController.resend(request, new ResendVerificationReq(EMAIL));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(new ResendVerificationRes(NOW)));
    }
}
