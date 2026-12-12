package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.InvitationRole;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@code InvitationRole} rows in {@code crateo_auth}.
 */
public interface InvitationRoleRepo extends JpaRepository<InvitationRole, UUID> {
}
