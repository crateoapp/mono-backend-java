package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.Invitation;
import com.crateo.auth.core.model.invite.InviteRow;
import com.crateo.auth.core.model.invite.PendingInvite;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Invitation} rows in {@code crateo_auth}. Statuses are passed as the stored
 * {@code InvitationStatus} name; the bulk updates bump {@code version} themselves and name the business explicitly.
 * {@code findPage} runs in its caller's transaction, reads invite IDs strictly between {@code lower} and
 * {@code upper} in {@code sort}'s order (see {@code IdCursors}), and lists every status when {@code status} is
 * {@code null}.
 */
public interface InvitationRepo extends JpaRepository<Invitation, UUID> {

    @Modifying
    @Query("""
            UPDATE
                Invitation i
            SET
                i.status = :replaced,
                i.updatedAt = :now,
                i.version = i.version + 1
            WHERE
                i.businessId = :businessId
                AND i.email = :email
                AND i.status = :pending
        """)
    int replacePending(
            @Param("now") Instant now,
            @Param("email") String email,
            @Param("pending") String pending,
            @Param("replaced") String replaced,
            @Param("businessId") UUID businessId
    );

    @AuthTransactional
    @Modifying
    @Query("""
            UPDATE
                Invitation i
            SET
                i.status = :to,
                i.updatedAt = :now,
                i.version = i.version + 1
            WHERE
                i.id = :inviteId
                AND i.businessId = :businessId
                AND i.status = :from
        """)
    int changeStatus(
            @Param("to") String to,
            @Param("now") Instant now,
            @Param("from") String from,
            @Param("inviteId") UUID inviteId,
            @Param("businessId") UUID businessId
    );

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT NEW com.crateo.auth.core.model.invite.PendingInvite
                (i.id, i.businessId, i.email)
            FROM
                Invitation i
            WHERE
                i.id = :inviteId
                AND i.status = :pending
        """)
    Optional<PendingInvite> findPending(@Param("inviteId") UUID inviteId, @Param("pending") String pending);

    @Query("""
            SELECT NEW com.crateo.auth.core.model.invite.InviteRow
                (i.id, i.email, i.status, i.invitedBy, u.firstName, u.lastName, i.createdAt)
            FROM
                Invitation i
            JOIN
                AppUser u ON u.id = i.invitedBy
            WHERE
                i.businessId = :businessId
                AND i.id > :lower
                AND i.id < :upper
                AND (:status IS NULL OR i.status = :status)
        """)
    List<InviteRow> findPage(
            Sort sort,
            Limit limit,
            @Param("lower") UUID lower,
            @Param("upper") UUID upper,
            @Param("status") @Nullable String status,
            @Param("businessId") UUID businessId
    );
}
