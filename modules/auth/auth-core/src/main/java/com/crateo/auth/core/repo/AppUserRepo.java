package com.crateo.auth.core.repo;

import com.crateo.auth.core.entity.AppUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@code AppUser} rows in {@code crateo_auth}.
 */
public interface AppUserRepo extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);
}
