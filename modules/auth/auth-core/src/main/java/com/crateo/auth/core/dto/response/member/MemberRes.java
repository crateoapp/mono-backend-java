package com.crateo.auth.core.dto.response.member;

import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_RESPONSE_TO_STRING_FORMAT;

import com.crateo.auth.core.dto.response.role.RoleRes;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.ListedMember;
import com.crateo.auth.core.model.member.MemberRow;
import com.crateo.auth.core.util.Emails;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One item of {@code GET /members}.
 *
 * @param userId     the member
 * @param firstName  the member's first name
 * @param lastName   the member's last name
 * @param otherNames the member's middle names, or {@code null} when none were given
 * @param email      the member's sign-in email
 * @param status     whether the member can sign in to the business
 * @param joinedAt   when the member joined the business
 * @param roles      the roles the member holds
 */
public record MemberRes(
        @NonNull UUID userId,
        @NonNull String firstName,
        @NonNull String lastName,
        @Nullable String otherNames,
        @NonNull String email,
        @NonNull MembershipStatus status,
        @NonNull Instant joinedAt,
        @NonNull List<RoleRes> roles
) {

    /**
     * Returns the item for {@code listed}.
     *
     * @param listed the member and their roles
     * @return the item
     */
    public static @NonNull MemberRes from(@NonNull ListedMember listed) {
        MemberRow member = listed.member();
        List<RoleRes> roles = listed.roles().stream()
                .map(role -> RoleRes.of(role.locationId(), role.role()))
                .toList();
        return new MemberRes(member.userId(), member.firstName(), member.lastName(), member.otherNames(),
                member.email(), member.status(), member.joinedAt(), roles);
    }

    /**
     * Describes the member with the email masked by {@code Emails.mask} and without the names.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(MEMBER_RESPONSE_TO_STRING_FORMAT, userId, Emails.mask(email), status, joinedAt, roles);
    }
}
