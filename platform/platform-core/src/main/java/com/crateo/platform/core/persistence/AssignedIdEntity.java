package com.crateo.platform.core.persistence;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * Base of every module entity whose UUIDv7 ID is assigned before it is saved. Spring Data treats an entity with a
 * non-null ID and no wrapper-typed {@code @Version} as existing, so {@code save} would {@code merge} it: an extra
 * {@code SELECT} by primary key before every insert. This tells Spring Data an entity is new until it has been
 * persisted or loaded, so {@code save} calls {@code persist} directly.
 */
@MappedSuperclass
public abstract class AssignedIdEntity implements Persistable<UUID> {

    @Transient
    private boolean fresh = true;

    @Override
    public boolean isNew() {
        return fresh;
    }

    /**
     * Marks the entity as stored, once Hibernate has inserted or loaded it, so a later {@code save} merges.
     */
    @PostLoad
    @PostPersist
    void markStored() {
        fresh = false;
    }
}
