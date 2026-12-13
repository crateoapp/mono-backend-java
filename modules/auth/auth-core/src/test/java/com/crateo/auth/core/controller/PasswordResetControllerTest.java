package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.password.ConfirmPasswordResetReq;
import com.crateo.auth.core.dto.request.password.PasswordResetReq;
import com.crateo.auth.core.dto.response.password.PasswordResetRes;
import com.crateo.auth.core.service.password.PasswordResetService;
import com.crateo.platform.contracts.response.ApiResult;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Unit tests for {@code PasswordResetController} called directly, with its service mocked: each request goes on with
 * the caller's address as the client IP, a reset request answers {@code 202} with when the next link may be asked for,
 * and a confirmation {@code 204}.
 */
class PasswordResetControllerTest {

    private static final String TOKEN = "reset-token";

    private final PasswordResetService passwordResetService = mock(PasswordResetService.class);
    private final PasswordResetController passwordResetController = new PasswordResetController(passwordResetService);

    private final MockHttpServletRequest request = new MockHttpServletRequest();

    /**
     * Sets the caller's address.
     */
    PasswordResetControllerTest() {
        request.setRemoteAddr(CLIENT_IP);
    }

    /**
     * Verifies a reset request is handed on with the remote address and answered {@code 202} with when the next link
     * may be asked for.
     */
    @Test
    void acceptsRequestWithNextTime() {
        when(passwordResetService.requestReset(EMAIL, CLIENT_IP)).thenReturn(NOW);

        ResponseEntity<ApiResult<PasswordResetRes>> response =
                passwordResetController.requestReset(request, new PasswordResetReq(EMAIL));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(new PasswordResetRes(NOW)));
    }

    /**
     * Verifies a confirmation is handed on with the remote address and answered {@code 204} with no body.
     */
    @Test
    void confirmsWithNoContent() {
        ResponseEntity<Void> response =
                passwordResetController.confirmReset(request, new ConfirmPasswordResetReq(TOKEN, NEW_PASSWORD));

        verify(passwordResetService).confirmReset(CLIENT_IP, TOKEN, NEW_PASSWORD);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.hasBody()).isFalse();
    }
}
