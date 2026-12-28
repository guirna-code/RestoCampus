package com.restocampus.model;

import jakarta.persistence.*;
import org.hibernate.Hibernate;

@MappedSuperclass
public abstract class Entite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version private long version;

    public Long getId() { return id; }
    public long getVersion() { return version; }

    @Override public final boolean equals(Object other) {
        return this == other || other instanceof Entite that && getId() != null
                && Hibernate.getClass(this) == Hibernate.getClass(that) && getId().equals(that.getId());
    }

    // A generated ID changes after persist. Keep the bucket stable across that transition.
    @Override public final int hashCode() { return 31; }
}
