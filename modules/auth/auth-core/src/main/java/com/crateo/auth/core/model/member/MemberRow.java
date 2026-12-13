package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_ROW_TO_STRING_FORMAT;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.util.Emails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One member on a page of the business's members. Built by the query of {@code MembershipRepo.findPage}, which reads
 * the status column as stored, so it arrives as the {@code MembershipStatus} name.
 *
 * @param membershipId the membership, the page's sort key
 * @param userId       the member
 * @param firstName    the member's first name
 * @param lastName     the member's last name
 * @param otherNames   the member's middle names, or {@code null} when none were given
 * @param email        the member's sign-in email
 * @param statusName   the {@code MembershipStatus} name
 * @param joinedAt     when the membership was created
 */
public record MemberRow(
        @NotNull UUID membershipId,
        @NotNull UUID userId,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @Nullable String otherNames,
        @NotBlank String email,
        @NotBlank String statusName,
        @NotNull Instant joinedAt
) {

    /**
     * Returns the membership's status.
     *
     * @return {@code statusName} as a {@code MembershipStatus}
     * @throws IllegalArgumentException when {@code statusName} names no {@code MembershipStatus}, which means a
     *                                  corrupt row
     */
    public MembershipStatus status() {
        return MembershipStatus.valueOf(statusName);
    }

    /**
     * Describes the member with the email masked by {@code Emails.mask} and without the names.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(MEMBER_ROW_TO_STRING_FORMAT, membershipId, userId, Emails.mask(email), statusName,
                joinedAt);
    }
}
