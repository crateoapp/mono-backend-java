package com.crateo.storage.core.repo;

import com.crateo.storage.core.entity.StoredFile;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Stored-file records of the storage module. Callers run in the owning business's {@code TenantContext} scope.
 */
public interface StoredFileRepo extends JpaRepository<StoredFile, UUID> {

    @Modifying
    @Query("""
            UPDATE
                StoredFile f
            SET
                f.deletedAt = :now
            WHERE
                f.id = :id
                AND f.businessId = :businessId
                AND f.purpose = :purpose
                AND f.deletedAt IS NULL
        """)
    int markDeleted(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("purpose") String purpose,
            @Param("businessId") UUID businessId
    );
}
