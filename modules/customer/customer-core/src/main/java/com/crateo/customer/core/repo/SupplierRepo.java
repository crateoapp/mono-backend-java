package com.crateo.customer.core.repo;

import com.crateo.customer.api.dto.result.SupplierSummary;
import com.crateo.customer.core.entity.Supplier;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Supplier} rows in {@code crateo_customer}. Hibernate adds the current tenant to every
 * query, so another business's suppliers never match. {@code findPage} reads IDs strictly between {@code lower} and
 * {@code upper} in {@code sort}'s order (see {@code IdCursors}); a {@code null} filter matches every row, and
 * {@code namePattern} is a {@code LikePatterns} pattern.
 */
public interface SupplierRepo extends JpaRepository<Supplier, UUID> {

    @Query("""
            SELECT NEW com.crateo.customer.api.dto.result.SupplierSummary
                (s.id, s.name, s.active)
            FROM
                Supplier s
            WHERE
                s.id IN :ids
        """)
    List<SupplierSummary> findSummariesByIds(@Param("ids") Collection<UUID> ids);

    @Query("""
            SELECT
                s
            FROM
                Supplier s
            WHERE
                s.id > :lower
                AND s.id < :upper
                AND (:active IS NULL OR s.active = :active)
                AND (:namePattern IS NULL OR s.name LIKE :namePattern ESCAPE '!')
        """)
    List<Supplier> findPage(
            Sort sort,
            Limit limit,
            @Param("lower") UUID lower,
            @Param("upper") UUID upper,
            @Param("active") @Nullable Boolean active,
            @Param("namePattern") @Nullable String namePattern
    );
}
