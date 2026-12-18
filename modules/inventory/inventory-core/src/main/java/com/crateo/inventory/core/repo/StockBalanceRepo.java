package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.StockBalance;
import com.crateo.inventory.core.model.stock.ProductOnHandView;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code StockBalance} rows in {@code crateo_inventory}. Hibernate adds the current tenant to every
 * query. {@code lockAt} runs {@code SELECT ... FOR UPDATE}, so it needs a transaction, and orders by product so
 * concurrent callers take their locks in one order. A balance exists exactly when the product has had a movement at
 * the location, so {@code findProductIdsAt} tells which products have stock history there. {@code findPage} reads IDs
 * strictly between {@code lower} and {@code upper} in {@code sort}'s order (see {@code IdCursors}); a {@code null}
 * {@code productId} matches every product.
 */
public interface StockBalanceRepo extends JpaRepository<StockBalance, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT
                b
            FROM
                StockBalance b
            WHERE
                b.locationId = :locationId
                AND b.productId IN :productIds
            ORDER BY
                b.productId
        """)
    List<StockBalance> lockAt(@Param("locationId") UUID locationId, @Param("productIds") Collection<UUID> productIds);

    @Query("""
            SELECT
                b.productId
            FROM
                StockBalance b
            WHERE
                b.locationId = :locationId
                AND b.productId IN :productIds
        """)
    Set<UUID> findProductIdsAt(
            @Param("locationId") UUID locationId,
            @Param("productIds") Collection<UUID> productIds
    );

    @Query("""
            SELECT
                b.productId AS productId,
                SUM(b.onHand) AS onHand
            FROM
                StockBalance b
            WHERE
                b.productId IN :productIds
            GROUP BY
                b.productId
        """)
    List<ProductOnHandView> sumOnHand(@Param("productIds") Collection<UUID> productIds);

    @Query("""
            SELECT
                b
            FROM
                StockBalance b
            WHERE
                b.id > :lower
                AND b.id < :upper
                AND b.locationId = :locationId
                AND (:productId IS NULL OR b.productId = :productId)
        """)
    List<StockBalance> findPage(
            Sort sort,
            Limit limit,
            @Param("lower") UUID lower,
            @Param("upper") UUID upper,
            @Param("locationId") UUID locationId,
            @Param("productId") @Nullable UUID productId
    );
}
