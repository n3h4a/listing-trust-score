package com.n3h4a.trustscore.api;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.n3h4a.trustscore.service.DealerService;

@RestController
@RequestMapping("/api/v1/dealers")
public class DealerController {

    private final DealerService service;

    public DealerController(DealerService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<DealerResponse> create(@Valid @RequestBody CreateDealerRequest request) {
        DealerResponse dealer = service.create(request);
        return ResponseEntity.created(URI.create("/api/v1/dealers/" + dealer.id())).body(dealer);
    }

    @GetMapping
    public List<DealerResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public DealerResponse get(@PathVariable long id) {
        return service.get(id);
    }

    /** Updates complaint and pending-RC-transfer counts from the operations systems. */
    @PutMapping("/{id}/signals")
    public DealerResponse updateSignals(@PathVariable long id, @Valid @RequestBody DealerSignalsRequest request) {
        return service.updateSignals(id, request);
    }
}
