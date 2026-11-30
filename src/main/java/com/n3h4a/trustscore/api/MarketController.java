package com.n3h4a.trustscore.api;

import java.time.Clock;
import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.n3h4a.trustscore.audit.MarketAuditResponse;
import com.n3h4a.trustscore.audit.MarketAuditService;
import com.n3h4a.trustscore.audit.ModelCardResponse;
import com.n3h4a.trustscore.audit.ModelCardService;
import com.n3h4a.trustscore.pricing.CarSpec;
import com.n3h4a.trustscore.pricing.OwnerCount;
import com.n3h4a.trustscore.pricing.PriceModel;
import com.n3h4a.trustscore.pricing.PricingProperties;
import com.n3h4a.trustscore.service.NotFoundException;

@Validated
@RestController
@RequestMapping("/api/v1/market")
public class MarketController {

    private final PriceModel priceModel;
    private final PricingProperties pricing;
    private final MarketAuditService audit;
    private final ModelCardService modelCard;
    private final Clock clock;

    public MarketController(PriceModel priceModel, PricingProperties pricing, MarketAuditService audit,
                            ModelCardService modelCard, Clock clock) {
        this.priceModel = priceModel;
        this.pricing = pricing;
        this.audit = audit;
        this.modelCard = modelCard;
        this.clock = clock;
    }

    /** Fair price for a car, the same estimate the price check uses. */
    @GetMapping("/price-estimate")
    public PriceEstimateResponse priceEstimate(
            @RequestParam @NotBlank String make,
            @RequestParam @NotBlank String model,
            @RequestParam @Min(1980) @Max(2100) int year,
            @RequestParam @PositiveOrZero long kmDriven,
            @RequestParam(defaultValue = "Petrol") String fuel,
            @RequestParam(defaultValue = "Manual") String transmission,
            @RequestParam(defaultValue = "FIRST") OwnerCount owners) {
        CarSpec spec = new CarSpec(make, model, year, kmDriven, fuel, transmission, "Dealer", owners);
        return priceModel.estimate(spec, LocalDate.now(clock).getYear(), pricing.marketIndex())
                .map(e -> new PriceEstimateResponse(e.fairPrice(), e.lowerBound(), e.upperBound(), e.match(),
                        e.comparableCount()))
                .orElseThrow(() -> new NotFoundException("No market data for make " + make));
    }

    /** Runs the price and odometer checks across the whole public CarDekho dataset. */
    @GetMapping("/audit")
    public MarketAuditResponse audit() {
        return audit.audit();
    }

    /** Accuracy of the price model on listings held out from training, with every prediction. */
    @GetMapping("/model-card")
    public ModelCardResponse modelCard() {
        return modelCard.modelCard();
    }
}
