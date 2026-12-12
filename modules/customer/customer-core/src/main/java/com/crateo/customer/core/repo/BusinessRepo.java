package com.crateo.customer.core.repo;

import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.core.entity.Business;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Business} rows in {@code crateo_customer}.
 */
public interface BusinessRepo extends JpaRepository<Business, UUID> {

    @Query("""
            SELECT NEW com.crateo.customer.api.dto.result.BusinessResult
                (b.id, b.name)
            FROM
                Business b
            WHERE
                b.id = :id
        """)
    Optional<BusinessResult> findResultById(@Param("id") UUID id);
}
