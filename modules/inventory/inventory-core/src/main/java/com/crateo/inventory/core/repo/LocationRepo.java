package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.Location;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Location} rows in {@code crateo_inventory}. Hibernate adds the current tenant to every
 * query, so another business's locations never match. {@code findPage} reads IDs strictly between {@code lower} and
 * {@code upper} in {@code sort}'s order (see {@code IdCursors}); a {@code null} filter matches every row. */
public interface LocationRepo extends JpaRepository<Location, UUID> {

    @Query("""
            SELECT
                l.active
            FROM
                Location l
            WHERE
                l.id = :id
        """)
    Optional<Boolean> findActiveStatus(@Param("id") UUID id);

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

    @Query("""
            SELECT
                l
            FROM
                Location l
            WHERE
                l.id > :lower
                AND l.id < :upper
                AND (:active IS NULL OR l.active = :active)
                AND (:type IS NULL OR l.type = :type)
        """)
    List<Location> findPage(
            Sort sort,
            Limit limit,
            @Param("lower") UUID lower,
            @Param("upper") UUID upper,
            @Param("active") @Nullable Boolean active,
            @Param("type") @Nullable String type
    );
}
