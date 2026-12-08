package com.crateo.auth.core.model;

import static com.crateo.auth.core.constant.SignInConstants.FIELD_BUSINESS_IDS;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_SELECTION;
import static com.crateo.auth.core.constant.SignInConstants.FIELD_TOKENS;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * How a correct sign-in ended: signed in to the user's only business, or a business to choose first.
 */
public sealed interface SignInResult {

    /**
     * Signed in: the user has one active business.
     *
     * @param tokens the session's tokens
     */
    record SignedIn(@NotNull @Valid IssuedTokens tokens) implements SignInResult {

        /**
         * Checks {@code tokens}. A record is built with {@code new}, so Bean Validation never runs here.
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
         * Checks every component and keeps an unmodifiable copy of {@code businessIds}. A record is built with
         * {@code new}, so Bean Validation never runs here.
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
}
