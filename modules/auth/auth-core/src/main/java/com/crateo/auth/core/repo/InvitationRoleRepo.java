package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.model.invite.InviteRoleRow;
import com.crateo.auth.core.model.invite.InvitedRole;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code InvitationRole} rows in {@code crateo_auth}. {@code findByInvitations} has no transaction of
 * its own and names the business explicitly; it runs in its caller's.
 */
public interface InvitationRoleRepo extends JpaRepository<InvitationRole, UUID> {

    @Query("""
            SELECT NEW com.crateo.auth.core.model.invite.InvitedRole
                (r.locationId, r.role)
            FROM
                InvitationRole r
            WHERE
                r.invitationId = :invitationId
        """)
    List<InvitedRole> findByInvitationId(@Param("invitationId") UUID invitationId);

    @Query("""
            SELECT NEW com.crateo.auth.core.model.invite.InviteRoleRow
                (r.invitationId, r.locationId, r.role)
            FROM
                InvitationRole r
            WHERE
                r.invitationId IN :invitationIds
                AND r.businessId = :businessId
        """)
    List<InviteRoleRow> findByInvitations(
            @Param("businessId") UUID businessId,
            @Param("invitationIds") Collection<UUID> invitationIds
    );
}
