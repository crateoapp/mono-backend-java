package com.crateo.inventory.core.repo;

import com.crateo.inventory.core.entity.ProductPriceChange;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Inserts {@code ProductPriceChange} rows in {@code crateo_inventory}; Hibernate adds the current tenant to every
 * query.
 */
public interface ProductPriceChangeRepo extends JpaRepository<ProductPriceChange, UUID> {
}
