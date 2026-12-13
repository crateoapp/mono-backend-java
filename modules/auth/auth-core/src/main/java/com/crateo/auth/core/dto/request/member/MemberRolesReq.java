package com.crateo.auth.core.dto.request.member;

import static com.crateo.auth.core.constant.role.RoleConstants.MAX_ROLE_ENTRIES;

import com.crateo.auth.core.dto.request.role.RoleReq;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Body of {@code PUT /members/{userId}/roles}; the role rules are checked by {@code MemberService}.
 *
 * @param roles the member's new roles, replacing all they hold, at most {@code MAX_ROLE_ENTRIES}
 */
public record MemberRolesReq(@NotEmpty @Size(max = MAX_ROLE_ENTRIES) List<@NotNull @Valid RoleReq> roles) {
}
