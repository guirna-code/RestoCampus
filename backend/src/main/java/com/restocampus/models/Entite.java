package com.restocampus.models;

public abstract class Entite {
    private Long id;
    private long version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public void setVersion(long version) { this.version = version; }
    public long getVersion() { return version; }

    @Override public final boolean equals(Object other) {
        return this == other || other instanceof Entite that && getId() != null
                && getClass() == that.getClass() && getId().equals(that.getId());
    }

    // Le hash reste stable quand PostgreSQL attribue un identifiant.
    @Override public final int hashCode() { return getClass().hashCode(); }
}
