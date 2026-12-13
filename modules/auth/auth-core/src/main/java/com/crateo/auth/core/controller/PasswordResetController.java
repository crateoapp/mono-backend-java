package com.crateo.auth.core.controller;

import com.crateo.auth.core.dto.request.password.ConfirmPasswordResetReq;
import com.crateo.auth.core.dto.request.password.PasswordResetReq;
import com.crateo.auth.core.dto.response.password.PasswordResetRes;
import com.crateo.auth.core.service.password.PasswordResetService;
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
 * Password reset, open without an access token: asking for a reset link, and choosing a new password with it. The
 * client IP is the request's remote address, as for sign-in.
 */
@RestController
@RequestMapping("/api/v1/public/password/reset")
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    /**
     * Creates the controller.
     *
     * @param passwordResetService sends reset links and sets new passwords
     */
    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    /**
     * Asks for a password-reset link. The answer has the same shape whether or not the email has an account, so the
     * form can't be used to find out who uses Crateo; it says when the next link may be asked for.
     *
     * @param request the request, for the client IP
     * @param body    the email
     * @return {@code 202} with when the next link may be asked for as {@code data}
     */
    @PostMapping
    public ResponseEntity<ApiResult<PasswordResetRes>> requestReset(
            HttpServletRequest request,
            @Valid @RequestBody PasswordResetReq body
    ) {
        Instant resendAvailableAt = passwordResetService.requestReset(body.email(), request.getRemoteAddr());
        return ResponseEntity.accepted().body(ApiResult.of(new PasswordResetRes(resendAvailableAt)));
    }

    /**
     * Sets a new password with the token from the reset link, and signs the user out on every device; the user signs
     * in with the new password afterwards. The link works once: using it again is refused.
     *
     * @param request the request, for the client IP
     * @param body    the token from the link and the new password
     * @return {@code 204} with no body
     */
    @PostMapping("/confirm")
    public ResponseEntity<Void> confirmReset(
            HttpServletRequest request,
            @Valid @RequestBody ConfirmPasswordResetReq body
    ) {
        passwordResetService.confirmReset(request.getRemoteAddr(), body.token(), body.newPassword());
        return ResponseEntity.noContent().build();
    }
}
