package com.crateo.auth.core.controller;

import com.crateo.auth.core.dto.request.signup.SignUpReq;
import com.crateo.auth.core.service.signup.SignUpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner sign-up, open without an access token. The answer is the same whether or not the email already has an
 * account, so the form can't be used to find out who uses Crateo; the web app shows "check your inbox" either way.
 * The client IP is the request's remote address, as for sign-in.
 */
@RestController
@RequestMapping("/api/v1/public/sign-up")
public class SignUpController {

    private final SignUpService signUpService;

    /**
     * Creates the controller.
     *
     * @param signUpService signs owners up
     */
    public SignUpController(SignUpService signUpService) {
        this.signUpService = signUpService;
    }

    /**
     * Signs up the owner of a new business. The business, its default location and the Owner membership are created
     * after the response, and the verification email follows; sign-in works once the email is verified.
     *
     * @param request the request, for the client IP
     * @param body    the business name, the owner's identity and password
     * @return {@code 202} with no body
     */
    @PostMapping
    public ResponseEntity<Void> signUp(HttpServletRequest request, @Valid @RequestBody SignUpReq body) {
        signUpService.signUp(body, request.getRemoteAddr());
        return ResponseEntity.accepted().build();
    }
}
