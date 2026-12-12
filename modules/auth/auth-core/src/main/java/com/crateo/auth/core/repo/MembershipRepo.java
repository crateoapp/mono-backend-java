package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.model.MembershipGrant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Membership} rows in {@code crateo_auth}. Statuses are passed as the stored
 * {@code MembershipStatus} name.
 */
public interface MembershipRepo extends JpaRepository<Membership, UUID> {

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT NEW com.crateo.auth.core.model.MembershipGrant
                (m.businessId, r.locationId, r.role)
            FROM
                Membership m
            JOIN
                MembershipRole r ON r.membershipId = m.id
            WHERE
                m.userId = :userId
                AND m.status = :status
        """)
    List<MembershipGrant> findGrants(@Param("userId") UUID userId, @Param("status") String status);

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT
                m.status
            FROM
                Membership m
            JOIN
                AppUser u ON u.id = m.userId
            WHERE
                m.businessId = :businessId
                AND u.email = :email
        """)
    Optional<String> findStatusByEmail(@Param("email") String email, @Param("businessId") UUID businessId);
}
