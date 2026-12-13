package com.crateo.auth.core.repo;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.model.password.PasswordChange;
import com.crateo.auth.core.model.session.SessionUser;
import com.crateo.auth.core.model.user.AppUserModel;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code AppUser} rows in {@code crateo_auth}. {@code markEmailVerified} and {@code changePassword}
 * are bulk updates, so they bump {@code version} themselves (Hibernate only does that for managed entities);
 * {@code markEmailVerified} changes nothing for a user already verified. {@code changePassword} also raises the
 * authorization version and marks the email verified, since the reset link proved the user owns it; it has no
 * transaction of its own, so its caller reads {@code findPasswordChangeById} in the same one.
 * {@code replaceUnverified} also marks the email verified, and changes nothing once it is. {@code raiseAuthVersion}
 * has no transaction of its own either; its caller reads {@code findAuthVersionById} in the same one.
 */
public interface AppUserRepo extends JpaRepository<AppUser, UUID> {

    @Query("""
            SELECT NEW com.crateo.auth.core.model.user.AppUserModel
                (u.id, u.passwordHash, u.authVersion, u.firstName, u.lastName, u.otherNames, u.email,
                u.emailVerifiedAt)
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

    @Query("""
            SELECT
                CASE WHEN COUNT(u) > 0 THEN TRUE ELSE FALSE END
            FROM
                AppUser u
            WHERE
                u.email = :email
                AND u.emailVerifiedAt IS NOT NULL
        """)
    boolean existsVerifiedByEmail(@Param("email") String email);

    @AuthTransactional(readOnly = true)
    @Query("""
            SELECT NEW com.crateo.auth.core.model.session.SessionUser
                (u.authVersion, u.firstName, u.lastName, u.otherNames, u.email)
            FROM
                AppUser u
            WHERE
                u.id = :userId
        """)
    Optional<SessionUser> findSessionUserById(@Param("userId") UUID userId);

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

    @Modifying
    @Query("""
            UPDATE
                AppUser u
            SET
                u.passwordHash = :passwordHash,
                u.authVersion = u.authVersion + 1,
                u.emailVerifiedAt = COALESCE(u.emailVerifiedAt, :now),
                u.updatedAt = :now,
                u.version = u.version + 1
            WHERE
                u.id = :userId
        """)
    int changePassword(
            @Param("now") Instant now,
            @Param("userId") UUID userId,
            @Param("passwordHash") String passwordHash
    );

    @Modifying
    @Query("""
            UPDATE
                AppUser u
            SET
                u.firstName = :firstName,
                u.lastName = :lastName,
                u.otherNames = :otherNames,
                u.passwordHash = :passwordHash,
                u.authVersion = u.authVersion + 1,
                u.emailVerifiedAt = :now,
                u.updatedAt = :now,
                u.version = u.version + 1
            WHERE
                u.id = :userId
                AND u.emailVerifiedAt IS NULL
        """)
    int replaceUnverified(
            @Param("now") Instant now,
            @Param("userId") UUID userId,
            @Param("lastName") String lastName,
            @Param("firstName") String firstName,
            @Param("passwordHash") String passwordHash,
            @Param("otherNames") @Nullable String otherNames
    );

    @Query("""
            SELECT NEW com.crateo.auth.core.model.password.PasswordChange
                (u.email, u.authVersion)
            FROM
                AppUser u
            WHERE
                u.id = :userId
        """)
    Optional<PasswordChange> findPasswordChangeById(@Param("userId") UUID userId);

    @Modifying
    @Query("""
            UPDATE
                AppUser u
            SET
                u.authVersion = u.authVersion + 1,
                u.updatedAt = :now,
                u.version = u.version + 1
            WHERE
                u.id = :userId
        """)
    int raiseAuthVersion(@Param("userId") UUID userId, @Param("now") Instant now);

    @Query("""
            SELECT
                u.authVersion
            FROM
                AppUser u
            WHERE
                u.id = :userId
        """)
    Optional<Long> findAuthVersionById(@Param("userId") UUID userId);
}
