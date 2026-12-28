package com.restocampus.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/** What was actually sold, independent of subsequent catalogue edits. */
@Embeddable
public record PurchasedProduct(@Column(nullable=false) String nom,
                               @Column(precision=12, scale=2, nullable=false) BigDecimal prix) {}
