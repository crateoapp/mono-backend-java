package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.Category;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Category} rows in {@code crateo_inventory}. Hibernate adds the current tenant to every
 * query, so another business's categories never match. {@code findPage} reads IDs strictly between {@code lower} and
 * {@code upper} in {@code sort}'s order (see {@code IdCursors}); a {@code null} filter matches every row.
 */
public interface CategoryRepo extends JpaRepository<Category, UUID> {

    @Query("""
            SELECT
                COUNT(c) > 0
            FROM
                Category c
            WHERE
                c.id = :id
                AND c.active = TRUE
        """)
    boolean existsActive(@Param("id") UUID id);

    @Query("""
            SELECT
                c
            FROM
                Category c
            WHERE
                c.id > :lower
                AND c.id < :upper
                AND (:active IS NULL OR c.active = :active)
        """)
    List<Category> findPage(
            Sort sort,
            Limit limit,
            @Param("lower") UUID lower,
            @Param("upper") UUID upper,
            @Param("active") @Nullable Boolean active
    );
}
