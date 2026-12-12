package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.model.AppUserModel;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code AppUser} rows in {@code crateo_auth}. {@code markEmailVerified} is a bulk update, so it
 * bumps {@code version} itself (Hibernate only does that for managed entities) and changes nothing for a user already
 * verified.
 */
public interface AppUserRepo extends JpaRepository<AppUser, UUID> {

    @Query("""
            SELECT NEW com.crateo.auth.core.model.AppUserModel
                (u.id, u.passwordHash, u.authVersion, u.firstName, u.emailVerifiedAt)
            FROM
                AppUser u
            WHERE
                u.email = :email
        """)
    Optional<AppUserModel> findByEmail(@Param("email") String email);

    @Query("""
            SELECT
                CASE WHEN COUNT(u) > 0 THEN TRUE ELSE FALSE END
            FROM
                AppUser u
            WHERE
                u.email = :email
        """)
    boolean existsByEmail(@Param("email") String email);

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT
                u.authVersion
            FROM
                AppUser u
            WHERE
                u.id = :userId
        """)
    Optional<Long> findAuthVersionById(@Param("userId") UUID userId);

    @AuthTransactional
    @Modifying
    @Query("""
            UPDATE
                AppUser u
            SET
                u.emailVerifiedAt = :now,
                u.updatedAt = :now,
                u.version = u.version + 1
            WHERE
                u.id = :userId
                AND u.emailVerifiedAt IS NULL
        """)
    int markEmailVerified(@Param("userId") UUID userId, @Param("now") Instant now);
}
