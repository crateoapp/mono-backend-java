package com.crateo.auth.core.service.invite;

import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import com.crateo.auth.core.dto.request.invite.AcceptInviteReq;
import com.crateo.auth.core.model.invite.InviteInspection;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Inspects and accepts invites with the token from their link, without an access token. Call it with no
 * {@code TenantContext} scope.
 */
@Validated
public interface InviteAcceptService {

    /**
     * Reads the pending invite's expiry, business and email without using the token, and whether the email has a
     * verified account.
     *
     * @param token    the token from the link
     * @param clientIp the caller's IP address
     * @return the details, or empty when the link can't be used
     * @throws ConstraintViolationException when an argument is invalid
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED}
     */
    Optional<InviteInspection> inspect(@NotBlank @Size(max = MAX_TOKEN_LENGTH) String token, @NotBlank String clientIp);

    /**
     * Uses the token and joins the invite's business with its roles, creating the account, or replacing an
     * unverified one's names and password, when the email has no verified account. The token is used first, so any
     * refusal spends the link.
     *
     * @param request  the token and, unless the email has a verified account, the names and password
     * @param clientIp the caller's IP address
     * @return the business the user joined
     * @throws ConstraintViolationException when an argument is invalid
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED}, {@code VERIFICATION_TOKEN_INVALID},
     *                                      {@code AUTH_ALREADY_MEMBER}, {@code AUTH_MEMBER_DEACTIVATED},
     *                                      {@code COMMON_VALIDATION_FAILED}, {@code AUTH_SIGN_IN_BUSY} or
     *                                      {@code AUTH_INVITE_NOT_PENDING}
     */
    UUID accept(@NotNull @Valid AcceptInviteReq request, @NotBlank String clientIp);
}
