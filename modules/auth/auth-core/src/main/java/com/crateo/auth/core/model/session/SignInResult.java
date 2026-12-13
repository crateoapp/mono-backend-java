package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.constant.session.SignInConstants.FIELD_BUSINESS_IDS;
import static com.crateo.auth.core.constant.session.SignInConstants.FIELD_SELECTION;
import static com.crateo.auth.core.constant.session.SignInConstants.FIELD_TOKENS;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.FIELD_RESEND_AVAILABLE_AT;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * How a correct sign-in ended: signed in to the user's only business, a business to choose first, or the email to
 * verify first.
 */
public sealed interface SignInResult {

    /**
     * Signed in: the user has one active business.
     *
     * @param tokens the session's tokens
     */
    record SignedIn(@NotNull @Valid IssuedTokens tokens) implements SignInResult {

        /**
         * Checks {@code tokens}. Bean Validation doesn't run when a record is built, so this check makes sure no
         * invalid {@code SignedIn} exists.
         *
         * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
         *                                                             {@code tokens} is null
         */
        public SignedIn {
            Guards.requireNonNull(tokens, FIELD_TOKENS);
        }
    }

    /**
     * The user has several active businesses and must choose one with {@code POST /sign-in/business}.
     *
     * @param selection   the short-lived token that proves the password was checked
     * @param businessIds the businesses to choose from, in ID order (UUIDv7, so oldest first)
     */
    record SelectionRequired(@NotNull @Valid IssuedToken selection, @NotEmpty List<@NotNull UUID> businessIds)
            implements SignInResult {

        /**
         * Checks every component and keeps an unmodifiable copy of {@code businessIds}. Bean Validation doesn't run
         * when a record is built, so these checks make sure no invalid {@code SelectionRequired} exists.
         *
         * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a
         *                                                             component is null
         */
        public SelectionRequired {
            Guards.requireNonNull(selection, FIELD_SELECTION);
            Guards.requireNonNull(businessIds, FIELD_BUSINESS_IDS);
            businessIds = List.copyOf(businessIds);
        }
    }

    /**
     * The password was right but the email is not verified yet: no session is opened. A new verification link is
     * sent unless one went out within the email's cooldown.
     *
     * @param emailSent         {@code true} when a verification email is on its way because of this sign-in, or
     *                          because the sign-up is still sending its first one
     * @param resendAvailableAt when the next verification email may be asked for
     */
    record EmailVerificationRequired(boolean emailSent, @NotNull Instant resendAvailableAt) implements SignInResult {

        /**
         * Checks {@code resendAvailableAt}. Bean Validation doesn't run when a record is built, so this check makes
         * sure no invalid {@code EmailVerificationRequired} exists.
         *
         * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
         *                                                             {@code resendAvailableAt} is null
         */
        public EmailVerificationRequired {
            Guards.requireNonNull(resendAvailableAt, FIELD_RESEND_AVAILABLE_AT);
        }
    }
}
