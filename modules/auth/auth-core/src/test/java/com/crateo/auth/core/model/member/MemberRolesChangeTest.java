package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_CHANGED_BY;
import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_ROLES_CHANGE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.role.RoleConstants.FIELD_ROLES;
import static com.crateo.auth.core.constant.role.RoleConstants.MAX_ROLE_ENTRIES;
import static com.crateo.auth.core.constant.role.RoleConstants.MIN_ROLE_ENTRIES;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MemberRolesChange}: the checks its constructor makes, the unmodifiable copy of the roles, and
 * the {@code toString} without the client IP.
 */
class MemberRolesChangeTest {

    private static final String BLANK = " ";
    private static final int NO_ROLES = 0;

    private final UUID userId = Ids.newId();
    private final UUID changedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final List<RoleReq> roles = List.of(new RoleReq(Ids.newId(), Role.SALES));

    /**
     * Verifies a missing member, caller or business, or a blank client IP, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new MemberRolesChange(null, roles, changedBy, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_USER_ID));
        assertValidationFailure(() -> new MemberRolesChange(userId, roles, null, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_CHANGED_BY));
        assertValidationFailure(() -> new MemberRolesChange(userId, roles, changedBy, null, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new MemberRolesChange(userId, roles, changedBy, businessId, BLANK),
                String.format(MSG_BLANK, FIELD_CLIENT_IP));
    }

    /**
     * Verifies missing, empty and too many roles are refused, and a null entry is refused by the copy.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesInvalidRoles() {
        List<RoleReq> none = List.of();
        List<RoleReq> tooMany = Collections.nCopies(MAX_ROLE_ENTRIES + 1, roles.getFirst());
        List<RoleReq> withNull = Collections.singletonList(null);

        assertValidationFailure(() -> new MemberRolesChange(userId, null, changedBy, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_ROLES));
        assertValidationFailure(() -> new MemberRolesChange(userId, none, changedBy, businessId, CLIENT_IP),
                String.format(MSG_BETWEEN, FIELD_ROLES, MIN_ROLE_ENTRIES, MAX_ROLE_ENTRIES, NO_ROLES));
        assertValidationFailure(() -> new MemberRolesChange(userId, tooMany, changedBy, businessId, CLIENT_IP),
                String.format(MSG_BETWEEN, FIELD_ROLES, MIN_ROLE_ENTRIES, MAX_ROLE_ENTRIES, tooMany.size()));
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> new MemberRolesChange(userId, withNull, changedBy, businessId, CLIENT_IP));
    }

    /**
     * Verifies {@code roles} is a copy that later changes to the caller's list don't reach, and that can't be changed.
     */
    @Test
    void keepsUnmodifiableCopyOfRoles() {
        List<RoleReq> source = new ArrayList<>(roles);

        MemberRolesChange change = new MemberRolesChange(userId, source, changedBy, businessId, CLIENT_IP);
        source.add(new RoleReq(Ids.newId(), Role.MANAGER));
        List<RoleReq> kept = change.roles();
        RoleReq extra = roles.getFirst();

        assertThat(kept).isEqualTo(roles);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kept.add(extra));
    }

    /**
     * Verifies {@code toString} shows the IDs and roles and leaves out the client IP.
     */
    @Test
    void toStringLeavesOutIp() {
        MemberRolesChange change = new MemberRolesChange(userId, roles, changedBy, businessId, CLIENT_IP);

        assertThat(change.toString())
                .isEqualTo(String.format(MEMBER_ROLES_CHANGE_TO_STRING_FORMAT, userId, roles, changedBy, businessId))
                .doesNotContain(CLIENT_IP);
    }
}
