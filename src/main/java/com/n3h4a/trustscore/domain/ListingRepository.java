package com.n3h4a.trustscore.domain;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.n3h4a.trustscore.scoring.TrustBand;

public interface ListingRepository extends JpaRepository<Listing, Long> {

    @Query("""
            select l.id as listingId, l.dealer.id as dealerId from Listing l
            where l.status = com.n3h4a.trustscore.domain.ListingStatus.ACTIVE
              and l.registrationNumber = :registration
            """)
    List<ListingRef> findActiveByRegistration(@Param("registration") String registration);

    /**
     * Active listings that look like the same car: same model, year, fuel and gearbox, and an odometer
     * reading within the given range. The caller drops matches that share the registration number,
     * since those are already reported as registration duplicates.
     */
    @Query("""
            select l.id as listingId, l.dealer.id as dealerId, l.registrationNumber as registrationNumber
            from Listing l
            where l.status = com.n3h4a.trustscore.domain.ListingStatus.ACTIVE
              and l.modelKey = :modelKey
              and l.year = :year
              and lower(l.fuel) = lower(:fuel)
              and lower(l.transmission) = lower(:transmission)
              and l.kmDriven between :kmLow and :kmHigh
            """)
    List<FingerprintRef> findActiveFingerprintMatches(@Param("modelKey") String modelKey,
                                                      @Param("year") int year,
                                                      @Param("fuel") String fuel,
                                                      @Param("transmission") String transmission,
                                                      @Param("kmLow") long kmLow,
                                                      @Param("kmHigh") long kmHigh);

    long countByDealerId(Long dealerId);

    long countByDealerIdAndTrustBand(Long dealerId, TrustBand band);

    Page<Listing> findByStatusAndTrustBand(ListingStatus status, TrustBand band, Pageable pageable);

    interface ListingRef {
        Long getListingId();

        Long getDealerId();
    }

    interface FingerprintRef extends ListingRef {
        String getRegistrationNumber();
    }
}
