package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.StockMovement;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and inserts {@code StockMovement} rows, the stock ledger, in {@code crateo_inventory}. Rows are never
 * changed. Hibernate adds the current tenant to every query. {@code findPage} reads IDs strictly between
 * {@code lower} and {@code upper} in {@code sort}'s order (see {@code IdCursors}).
 */
public interface StockMovementRepo extends JpaRepository<StockMovement, UUID> {

    @Query("""
            SELECT
                m
            FROM
                StockMovement m
            WHERE
                m.id > :lower
                AND m.id < :upper
                AND m.locationId = :locationId
                AND m.productId = :productId
        """)
    List<StockMovement> findPage(
            Sort sort,
            Limit limit,
            @Param("lower") UUID lower,
            @Param("upper") UUID upper,
            @Param("locationId") UUID locationId,
            @Param("productId") UUID productId
    );
}
