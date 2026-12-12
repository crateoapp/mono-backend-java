package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.Invitation;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Invitation} rows in {@code crateo_auth}. Statuses are passed as the stored
 * {@code InvitationStatus} name. {@code replacePending} is a bulk update, so it bumps {@code version} itself, and
 * names the business explicitly rather than relying on the tenant filter; it has no transaction of its own.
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
}
