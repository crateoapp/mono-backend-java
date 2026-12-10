package com.crateo.platform.core.persistence.tenantentity;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Test repository over {@code TenantNote} with an {@code @Query} method, whose resolution opens a session when the
 * repository is built.
 */
public interface TenantNoteRepo extends JpaRepository<TenantNote, UUID> {

    @Query("""
            SELECT
                n.id
            FROM
                TenantNote n
            WHERE
                n.id IN :ids
        """)
    List<UUID> findVisibleIds(@Param("ids") List<UUID> ids);
}
