package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.MembershipRole;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@code MembershipRole} rows in {@code crateo_auth}.
 */
public interface MembershipRoleRepo extends JpaRepository<MembershipRole, UUID> {
}
