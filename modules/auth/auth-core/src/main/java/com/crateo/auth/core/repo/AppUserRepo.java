package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.AppUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@code AppUser} rows in {@code crateo_auth}.
 */
public interface AppUserRepo extends JpaRepository<AppUser, UUID> {

    /**
     * Finds the user with {@code email}, using the {@code ux_app_user_email} index.
     *
     * @param email the address, already normalised by {@code Emails.normalize}
     * @return the user, or empty when no user has that address
     */
    Optional<AppUser> findByEmail(String email);
}
