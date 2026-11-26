package com.hunterbryant.wnbastats.common.persistence;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.Hibernate;

/**
 * Base for entities with a database-generated surrogate id.
 *
 * <p>Equality is id-based and proxy-safe: two instances are equal only when both have been
 * persisted and share an id, and {@code hashCode} is constant per class so an entity keeps the
 * same hash before and after it is persisted (safe in {@code HashSet}s). Entities with an
 * immutable natural key may override both methods to use that key instead.
 */
@MappedSuperclass
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() {
        return id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
            return false;
        }
        Long thisId = getId();
        return thisId != null && thisId.equals(((BaseEntity) o).getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }

    @Override
    public String toString() {
        return Hibernate.getClass(this).getSimpleName() + "[id=" + getId() + "]";
    }
}
