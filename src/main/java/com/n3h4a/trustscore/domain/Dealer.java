package com.n3h4a.trustscore.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "dealer")
public class Dealer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String city;

    @Column(name = "trustmark_certified", nullable = false)
    private boolean trustmarkCertified;

    @Column(name = "open_complaints", nullable = false)
    private int openComplaints;

    @Column(name = "pending_rc_transfers", nullable = false)
    private int pendingRcTransfers;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected Dealer() {
    }

    public Dealer(String name, String city, boolean trustmarkCertified) {
        this.name = name;
        this.city = city;
        this.trustmarkCertified = trustmarkCertified;
    }

    public void updateSignals(int openComplaints, int pendingRcTransfers) {
        this.openComplaints = openComplaints;
        this.pendingRcTransfers = pendingRcTransfers;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCity() {
        return city;
    }

    public boolean isTrustmarkCertified() {
        return trustmarkCertified;
    }

    public int getOpenComplaints() {
        return openComplaints;
    }

    public int getPendingRcTransfers() {
        return pendingRcTransfers;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
