package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.Product;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Product} rows, and their units through the association, in {@code crateo_inventory}.
 * Hibernate adds the current tenant to every query, so another business's products never match. A list page is read
 * without units through {@code ProductSpecs}, and {@code findWithUnits} then loads the page's units in one query.
 */
public interface ProductRepo extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    @Query("""
            SELECT
                p
            FROM
                Product p
                LEFT JOIN FETCH p.units
            WHERE
                p.id = :id
        """)
    Optional<Product> findWithUnitsById(@Param("id") UUID id);

    @Query("""
            SELECT
                p
            FROM
                Product p
                LEFT JOIN FETCH p.units
            WHERE
                p.id IN :ids
        """)
    List<Product> findWithUnits(@Param("ids") Collection<UUID> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT
                p
            FROM
                Product p
                LEFT JOIN FETCH p.units
            WHERE
                p.id IN :ids
            ORDER BY
                p.id
        """)
    List<Product> findWithUnitsForUpdate(@Param("ids") Collection<UUID> ids);
}
