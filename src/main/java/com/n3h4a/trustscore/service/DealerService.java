package com.n3h4a.trustscore.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.n3h4a.trustscore.api.CreateDealerRequest;
import com.n3h4a.trustscore.api.DealerResponse;
import com.n3h4a.trustscore.api.DealerSignalsRequest;
import com.n3h4a.trustscore.domain.Dealer;
import com.n3h4a.trustscore.domain.DealerRepository;
import com.n3h4a.trustscore.domain.ListingRepository;
import com.n3h4a.trustscore.scoring.TrustBand;

@Service
public class DealerService {

    private final DealerRepository dealers;
    private final ListingRepository listings;

    public DealerService(DealerRepository dealers, ListingRepository listings) {
        this.dealers = dealers;
        this.listings = listings;
    }

    @Transactional
    public DealerResponse create(CreateDealerRequest request) {
        Dealer dealer = dealers.save(new Dealer(request.name().trim(), request.city().trim(),
                request.trustmarkCertified()));
        return toResponse(dealer);
    }

    @Transactional(readOnly = true)
    public DealerResponse get(long id) {
        return toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public List<DealerResponse> list() {
        return dealers.findAll(Sort.by("id")).stream().map(this::toResponse).toList();
    }

    @Transactional
    public DealerResponse updateSignals(long id, DealerSignalsRequest request) {
        Dealer dealer = find(id);
        dealer.updateSignals(request.openComplaints(), request.pendingRcTransfers());
        return toResponse(dealer);
    }

    private Dealer find(long id) {
        return dealers.findById(id).orElseThrow(() -> new NotFoundException("Dealer " + id + " not found"));
    }

    private DealerResponse toResponse(Dealer dealer) {
        return new DealerResponse(dealer.getId(), dealer.getName(), dealer.getCity(), dealer.isTrustmarkCertified(),
                dealer.getOpenComplaints(), dealer.getPendingRcTransfers(),
                listings.countByDealerId(dealer.getId()),
                listings.countByDealerIdAndTrustBand(dealer.getId(), TrustBand.HIGH_RISK));
    }
}
