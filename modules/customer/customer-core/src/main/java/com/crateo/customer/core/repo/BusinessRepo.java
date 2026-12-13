package com.crateo.customer.core.repo;

import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.core.entity.Business;
import com.crateo.customer.core.model.BusinessSettings;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Business} rows in {@code crateo_customer}. {@code updateSettings} saves the settings only
 * if the row is still at {@code version}, and returns the rows changed: {@code 0} means someone saved first.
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

    @Modifying
    @Query("""
            UPDATE
                Business b
            SET
                b.name = :#{#settings.name()},
                b.legalName = :#{#settings.legalName()},
                b.tin = :#{#settings.tin()},
                b.vatRegistered = :#{#settings.vatRegistered()},
                b.invoicePrefix = :#{#settings.invoicePrefix()},
                b.addressLine1 = :#{#settings.address().line1()},
                b.addressLine2 = :#{#settings.address().line2()},
                b.city = :#{#settings.address().city()},
                b.region = :#{#settings.address().region()},
                b.postalCode = :#{#settings.address().postalCode()},
                b.countryCode = :#{#settings.address().countryCode()},
                b.updatedBy = :updatedBy,
                b.updatedAt = :now,
                b.version = b.version + 1
            WHERE
                b.id = :id
                AND b.version = :version
        """)
    int updateSettings(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("version") long version,
            @Param("updatedBy") UUID updatedBy,
            @Param("settings") BusinessSettings settings
    );
}
