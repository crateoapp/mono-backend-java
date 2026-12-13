package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.InvitationRole;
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
            SELECT
                r
            FROM
                InvitationRole r
            WHERE
                r.invitationId = :invitationId
        """)
    List<InvitationRole> findByInvitationId(@Param("invitationId") UUID invitationId);
}
