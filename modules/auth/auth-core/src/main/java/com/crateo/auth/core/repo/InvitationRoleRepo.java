package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.model.InvitedRole;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code InvitationRole} rows in {@code crateo_auth}.
 */
public interface InvitationRoleRepo extends JpaRepository<InvitationRole, UUID> {

    @Query("""
            SELECT NEW com.crateo.auth.core.model.InvitedRole
                (r.locationId, r.role)
            FROM
                InvitationRole r
            WHERE
                r.invitationId = :invitationId
        """)
    List<InvitedRole> findByInvitationId(@Param("invitationId") UUID invitationId);
}
