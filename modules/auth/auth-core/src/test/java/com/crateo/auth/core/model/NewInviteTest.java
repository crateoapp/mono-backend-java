package com.crateo.auth.core.model;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.InviteConstants.FIELD_INVITED_BY;
import static com.crateo.auth.core.constant.InviteConstants.FIELD_ROLES;
import static com.crateo.auth.core.constant.InviteConstants.MAX_INVITE_ROLES;
import static com.crateo.auth.core.constant.InviteConstants.MIN_INVITE_ROLES;
import static com.crateo.auth.core.constant.InviteConstants.NEW_INVITE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITER_NAME;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.crateo.auth.core.dto.request.InviteRoleReq;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewInvite}: the email normalised on construction, the checks its constructor makes, the
 * unmodifiable copy of {@code roles}, and the {@code toString} that masks the email and leaves out the client IP.
 */
class NewInviteTest {

    private static final String BLANK = " ";
    private static final String TYPED_EMAIL = " Ada@Example.COM ";
    private static final String NOT_AN_EMAIL = "ada.example.com";
    private static final String NAME_LETTER = "a";
    private static final int NO_ROLES = 0;

    private final UUID invitedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final List<InviteRoleReq> roles = List.of(new InviteRoleReq(Ids.newId(), Role.SALES));

    /**
     * Verifies the email is trimmed and lower-cased, and every other part is kept.
     */
    @Test
    void normalisesEmailAndKeepsParts() {
        NewInvite newInvite = new NewInvite(TYPED_EMAIL, roles, CLIENT_IP, invitedBy, FIRST_NAME, businessId);

        assertThat(newInvite.email()).isEqualTo(EMAIL);
        assertThat(newInvite.roles()).isEqualTo(roles);
        assertThat(newInvite.clientIp()).isEqualTo(CLIENT_IP);
        assertThat(newInvite.invitedBy()).isEqualTo(invitedBy);
        assertThat(newInvite.inviterName()).isEqualTo(FIRST_NAME);
        assertThat(newInvite.businessId()).isEqualTo(businessId);
    }

    /**
     * Verifies {@code roles} is a copy that later changes to the caller's list don't reach, and that can't be changed.
     */
    @Test
    void keepsUnmodifiableCopyOfRoles() {
        List<InviteRoleReq> source = new ArrayList<>(roles);

        NewInvite newInvite = new NewInvite(EMAIL, source, CLIENT_IP, invitedBy, FIRST_NAME, businessId);
        source.add(new InviteRoleReq(Ids.newId(), Role.MANAGER));
        List<InviteRoleReq> kept = newInvite.roles();
        InviteRoleReq extra = roles.getFirst();

        assertThat(kept).isEqualTo(roles);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kept.add(extra));
    }

    /**
     * Verifies a blank or misshapen email is refused.
     */
    @Test
    void refusesInvalidEmail() {
        assertValidationFailure(() -> new NewInvite(BLANK, roles, CLIENT_IP, invitedBy, FIRST_NAME, businessId),
                String.format(MSG_BLANK, FIELD_EMAIL));
        assertValidationFailure(() -> new NewInvite(NOT_AN_EMAIL, roles, CLIENT_IP, invitedBy, FIRST_NAME,
                businessId), String.format(MSG_INVALID_FORMAT, FIELD_EMAIL));
    }

    /**
     * Verifies missing, empty and too many roles are refused, and a null entry is refused by the copy.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesInvalidRoles() {
        List<InviteRoleReq> none = List.of();
        List<InviteRoleReq> tooMany = Collections.nCopies(MAX_INVITE_ROLES + 1, roles.getFirst());
        List<InviteRoleReq> withNull = Collections.singletonList(null);

        assertValidationFailure(() -> new NewInvite(EMAIL, null, CLIENT_IP, invitedBy, FIRST_NAME, businessId),
                String.format(MSG_REQUIRED, FIELD_ROLES));
        assertValidationFailure(() -> new NewInvite(EMAIL, none, CLIENT_IP, invitedBy, FIRST_NAME, businessId),
                String.format(MSG_BETWEEN, FIELD_ROLES, MIN_INVITE_ROLES, MAX_INVITE_ROLES, NO_ROLES));
        assertValidationFailure(() -> new NewInvite(EMAIL, tooMany, CLIENT_IP, invitedBy, FIRST_NAME, businessId),
                String.format(MSG_BETWEEN, FIELD_ROLES, MIN_INVITE_ROLES, MAX_INVITE_ROLES, tooMany.size()));
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> new NewInvite(EMAIL, withNull, CLIENT_IP, invitedBy, FIRST_NAME, businessId));
    }

    /**
     * Verifies a blank client IP, a missing inviter, a blank or too-long inviter name and a missing business are
     * refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesInvalidInviterParts() {
        String longName = NAME_LETTER.repeat(MAX_FIRST_NAME_LENGTH + 1);

        assertValidationFailure(() -> new NewInvite(EMAIL, roles, BLANK, invitedBy, FIRST_NAME, businessId),
                String.format(MSG_BLANK, FIELD_CLIENT_IP));
        assertValidationFailure(() -> new NewInvite(EMAIL, roles, CLIENT_IP, null, FIRST_NAME, businessId),
                String.format(MSG_REQUIRED, FIELD_INVITED_BY));
        assertValidationFailure(() -> new NewInvite(EMAIL, roles, CLIENT_IP, invitedBy, BLANK, businessId),
                String.format(MSG_BLANK, FIELD_INVITER_NAME));
        assertValidationFailure(() -> new NewInvite(EMAIL, roles, CLIENT_IP, invitedBy, longName, businessId),
                String.format(MSG_MAX_LENGTH, FIELD_INVITER_NAME, MAX_FIRST_NAME_LENGTH, longName.length()));
        assertValidationFailure(() -> new NewInvite(EMAIL, roles, CLIENT_IP, invitedBy, FIRST_NAME, null),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }

    /**
     * Verifies {@code toString} masks the email and leaves out the client IP and inviter name.
     */
    @Test
    void toStringMasksEmailAndLeavesOutIp() {
        NewInvite newInvite = new NewInvite(EMAIL, roles, CLIENT_IP, invitedBy, FIRST_NAME, businessId);

        assertThat(newInvite.toString())
                .isEqualTo(String.format(NEW_INVITE_TO_STRING_FORMAT, Emails.mask(EMAIL), roles, invitedBy,
                        businessId))
                .doesNotContain(EMAIL, CLIENT_IP, FIRST_NAME);
    }
}
