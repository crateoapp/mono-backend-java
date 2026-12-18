package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.StockTransfer;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code StockTransfer} rows, and their lines through the association, in {@code crateo_inventory}.
 * Hibernate adds the current tenant to every query. {@code findWithLinesForUpdate} runs {@code SELECT ... FOR UPDATE},
 * so it needs a transaction. {@code findPage} reads IDs strictly between {@code lower} and {@code upper} in
 * {@code sort}'s order (see {@code IdCursors}), without lines; a {@code null} status matches every row.
 */
public interface StockTransferRepo extends JpaRepository<StockTransfer, UUID> {

    @Query("""
            SELECT
                t
            FROM
                StockTransfer t
                LEFT JOIN FETCH t.lines
            WHERE
                t.id = :id
                AND (t.fromLocationId = :locationId OR t.toLocationId = :locationId)
        """)
    Optional<StockTransfer> findWithLinesAt(@Param("id") UUID id, @Param("locationId") UUID locationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT
                t
            FROM
                StockTransfer t
                LEFT JOIN FETCH t.lines
            WHERE
                t.id = :id
        """)
    Optional<StockTransfer> findWithLinesForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT
                t
            FROM
                StockTransfer t
            WHERE
                t.id > :lower
                AND t.id < :upper
                AND (t.fromLocationId = :locationId OR t.toLocationId = :locationId)
                AND (:status IS NULL OR t.status = :status)
        """)
    List<StockTransfer> findPage(
            Sort sort,
            Limit limit,
            @Param("lower") UUID lower,
            @Param("upper") UUID upper,
            @Param("locationId") UUID locationId,
            @Param("status") @Nullable String status
    );
}
