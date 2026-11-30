package com.n3h4a.trustscore.domain;

import java.time.Instant;
import java.time.LocalDate;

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

import com.n3h4a.trustscore.pricing.CarSpec;
import com.n3h4a.trustscore.pricing.OwnerCount;
import com.n3h4a.trustscore.scoring.TrustBand;

@Entity
@Table(name = "listing")
public class Listing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dealer_id")
    private Dealer dealer;

    @Column(nullable = false)
    private String make;

    @Column(nullable = false)
    private String model;

    @Column(name = "model_key", nullable = false)
    private String modelKey;

    @Column(name = "manufacture_year", nullable = false)
    private int year;

    @Column(name = "km_driven", nullable = false)
    private long kmDriven;

    @Column(nullable = false)
    private String fuel;

    @Column(nullable = false)
    private String transmission;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OwnerCount owners;

    @Column(name = "asking_price", nullable = false)
    private long askingPrice;

    @Column(name = "registration_number")
    private String registrationNumber;

    @Column(name = "rc_available", nullable = false)
    private boolean rcAvailable;

    @Column(name = "insurance_valid_until")
    private LocalDate insuranceValidUntil;

    @Column(name = "service_history_available", nullable = false)
    private boolean serviceHistoryAvailable;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ListingStatus status = ListingStatus.ACTIVE;

    @Column(name = "trust_score", nullable = false)
    private int trustScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "trust_band", nullable = false)
    private TrustBand trustBand;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected Listing() {
    }

    public Listing(Dealer dealer, CarSpec spec, long askingPrice, String registrationNumber, boolean rcAvailable,
                   LocalDate insuranceValidUntil, boolean serviceHistoryAvailable) {
        this.dealer = dealer;
        this.make = spec.make();
        this.model = spec.model();
        this.modelKey = spec.modelKey();
        this.year = spec.year();
        this.kmDriven = spec.kmDriven();
        this.fuel = spec.fuel();
        this.transmission = spec.transmission();
        this.owners = spec.owners();
        this.askingPrice = askingPrice;
        this.registrationNumber = registrationNumber;
        this.rcAvailable = rcAvailable;
        this.insuranceValidUntil = insuranceValidUntil;
        this.serviceHistoryAvailable = serviceHistoryAvailable;
    }

    public void applyScore(int score, TrustBand band) {
        this.trustScore = score;
        this.trustBand = band;
    }

    public void remove() {
        this.status = ListingStatus.REMOVED;
    }

    public Long getId() {
        return id;
    }

    public Dealer getDealer() {
        return dealer;
    }

    public String getMake() {
        return make;
    }

    public String getModel() {
        return model;
    }

    public int getYear() {
        return year;
    }

    public long getKmDriven() {
        return kmDriven;
    }

    public String getFuel() {
        return fuel;
    }

    public String getTransmission() {
        return transmission;
    }

    public OwnerCount getOwners() {
        return owners;
    }

    public long getAskingPrice() {
        return askingPrice;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public int getTrustScore() {
        return trustScore;
    }

    public TrustBand getTrustBand() {
        return trustBand;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
