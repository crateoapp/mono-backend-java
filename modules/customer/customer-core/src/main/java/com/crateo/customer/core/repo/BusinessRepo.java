package com.crateo.customer.core.repo;

import com.crateo.customer.core.entity.Business;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@code Business} rows in {@code crateo_customer}.
 */
public interface BusinessRepo extends JpaRepository<Business, UUID> {
}
