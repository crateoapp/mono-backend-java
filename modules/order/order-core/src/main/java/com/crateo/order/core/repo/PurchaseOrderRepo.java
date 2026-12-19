package com.crateo.order.core.repo;

import com.crateo.order.core.entity.PurchaseOrder;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code PurchaseOrder} rows, and their lines through the association, in {@code crateo_order}.
 * Hibernate adds the current tenant to every query, so another business's orders never match. A list page is read
 * without lines through {@code PurchaseOrderSpecs}.
 */
public interface PurchaseOrderRepo extends JpaRepository<PurchaseOrder, UUID>, JpaSpecificationExecutor<PurchaseOrder> {

    @Query("""
            SELECT
                po
            FROM
                PurchaseOrder po
                LEFT JOIN FETCH po.lines
            WHERE
                po.id = :id
        """)
    Optional<PurchaseOrder> findWithLinesById(@Param("id") UUID id);
}
