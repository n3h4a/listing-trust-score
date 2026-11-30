package com.n3h4a.trustscore.domain;

import java.time.Instant;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.n3h4a.trustscore.checks.Finding;
import com.n3h4a.trustscore.scoring.TrustBand;

/** A saved scoring run. A listing keeps every report, so moderators can see how its score changed. */
@Entity
@Table(name = "trust_report")
public class TrustReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id")
    private Listing listing;

    @Column(nullable = false)
    private int score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TrustBand band;

    @Column(name = "fair_price")
    private Long fairPrice;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<Finding> findings;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TrustReport() {
    }

    public TrustReport(Listing listing, int score, TrustBand band, Long fairPrice, List<Finding> findings,
                       Instant createdAt) {
        this.listing = listing;
        this.score = score;
        this.band = band;
        this.fairPrice = fairPrice;
        this.findings = findings;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Listing getListing() {
        return listing;
    }

    public int getScore() {
        return score;
    }

    public TrustBand getBand() {
        return band;
    }

    public Long getFairPrice() {
        return fairPrice;
    }

    public List<Finding> getFindings() {
        return findings;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
