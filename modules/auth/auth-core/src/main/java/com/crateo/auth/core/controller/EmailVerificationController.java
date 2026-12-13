package com.crateo.auth.core.controller;

import com.crateo.auth.core.dto.request.signup.ResendVerificationReq;
import com.crateo.auth.core.dto.request.signup.VerifyEmailReq;
import com.crateo.auth.core.dto.response.signup.ResendVerificationRes;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.auth.core.service.signup.VerifyEmailService;
import com.crateo.platform.contracts.response.ApiResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Email verification, open without an access token: using the link from the verification email, and asking for a new
 * one. The client IP is the request's remote address, as for sign-in.
 */
@RestController
@RequestMapping("/api/v1/public/email")
public class EmailVerificationController {

    private final VerifyEmailService verifyEmailService;
    private final VerificationResendService verificationResendService;

    /**
     * Creates the controller.
     *
     * @param verifyEmailService        verifies emails from their link
     * @param verificationResendService sends new verification links
     */
    public EmailVerificationController(
            VerifyEmailService verifyEmailService,
            VerificationResendService verificationResendService
    ) {
        this.verifyEmailService = verifyEmailService;
        this.verificationResendService = verificationResendService;
    }

    /**
     * Verifies the email of the link's user; the user can sign in afterwards. Using the same link again also answers
     * {@code 204}.
     *
     * @param request the request, for the client IP
     * @param body    the token from the link
     * @return {@code 204} with no body
     */
    @PostMapping("/verify")
    public ResponseEntity<Void> verify(HttpServletRequest request, @Valid @RequestBody VerifyEmailReq body) {
        verifyEmailService.verify(body.token(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /**
     * Asks for a new verification link. The answer has the same shape whether or not the email has an unverified
     * account, so the form can't be used to find out who uses Crateo; it says when the next link may be asked for.
     *
     * @param request the request, for the client IP
     * @param body    the email
     * @return {@code 202} with when the next link may be asked for as {@code data}
     */
    @PostMapping("/verify/resend")
    public ResponseEntity<ApiResult<ResendVerificationRes>> resend(
            HttpServletRequest request,
            @Valid @RequestBody ResendVerificationReq body
    ) {
        Instant resendAvailableAt = verificationResendService.resend(body.email(), request.getRemoteAddr());
        return ResponseEntity.accepted().body(ApiResult.of(new ResendVerificationRes(resendAvailableAt)));
    }
}
