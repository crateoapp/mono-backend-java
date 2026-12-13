package com.crateo.auth.core.dto.request;

import com.crateo.auth.core.enums.MembershipStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PATCH /members/{userId}/status}.
 *
 * @param status the member's new status
 */
public record MemberStatusReq(@NotNull MembershipStatus status) {
}
