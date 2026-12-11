package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.Location;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@code Location} rows in {@code crateo_inventory}.
 */
public interface LocationRepo extends JpaRepository<Location, UUID> {
}
