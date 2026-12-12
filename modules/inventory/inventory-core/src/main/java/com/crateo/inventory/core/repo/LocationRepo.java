package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.Location;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Location} rows in {@code crateo_inventory}. Hibernate adds the current tenant to every
 * query, so another business's locations never match.
 */
public interface LocationRepo extends JpaRepository<Location, UUID> {

    @Query("""
            SELECT
                l.id
            FROM
                Location l
            WHERE
                l.id IN :ids
                AND l.active = TRUE
        """)
    Set<UUID> findActiveIds(@Param("ids") Collection<UUID> ids);
}
