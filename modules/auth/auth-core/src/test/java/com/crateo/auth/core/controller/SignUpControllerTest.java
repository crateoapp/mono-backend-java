package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.crateo.auth.core.dto.request.signup.SignUpReq;
import com.crateo.auth.core.service.signup.SignUpService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Unit tests for {@code SignUpController} called directly, with its service mocked: the request goes on with the
 * caller's address as the client IP, and the answer is always {@code 202} with no body.
 */
class SignUpControllerTest {

    private final SignUpService signUpService = mock(SignUpService.class);
    private final SignUpController signUpController = new SignUpController(signUpService);

    /**
     * Verifies the sign-up is handed on with the remote address and answered {@code 202} with no body.
     */
    @Test
    void acceptsWithNoBody() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(CLIENT_IP);
        SignUpReq body = new SignUpReq(BUSINESS_NAME, FIRST_NAME, LAST_NAME, null, EMAIL, NEW_PASSWORD);

        ResponseEntity<Void> response = signUpController.signUp(request, body);

        verify(signUpService).signUp(body, CLIENT_IP);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.hasBody()).isFalse();
    }
}
