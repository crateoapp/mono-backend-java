package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.model.member.HeldRole;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code MembershipRole} rows in {@code crateo_auth}. {@code findHeld}, {@code findByMemberships} and
 * {@code deleteByMembership} have no transaction of their own and name the business explicitly; they run in their
 * caller's.
 */
public interface MembershipRoleRepo extends JpaRepository<MembershipRole, UUID> {

    @Query("""
            SELECT NEW com.crateo.auth.core.model.member.HeldRole
                (m.id, r.locationId, r.role)
            FROM
                Membership m
            JOIN
                MembershipRole r ON r.membershipId = m.id
            WHERE
                m.userId = :userId
                AND m.businessId = :businessId
        """)
    List<HeldRole> findHeld(@Param("userId") UUID userId, @Param("businessId") UUID businessId);

    @Query("""
            SELECT NEW com.crateo.auth.core.model.member.HeldRole
                (r.membershipId, r.locationId, r.role)
            FROM
                MembershipRole r
            WHERE
                r.membershipId IN :membershipIds
                AND r.businessId = :businessId
        """)
    List<HeldRole> findByMemberships(
            @Param("businessId") UUID businessId,
            @Param("membershipIds") Collection<UUID> membershipIds
    );

    @Modifying
    @Query("""
            DELETE FROM
                MembershipRole r
            WHERE
                r.membershipId = :membershipId
                AND r.businessId = :businessId
        """)
    int deleteByMembership(@Param("membershipId") UUID membershipId, @Param("businessId") UUID businessId);
}
