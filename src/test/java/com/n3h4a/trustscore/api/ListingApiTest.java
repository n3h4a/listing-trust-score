package com.n3h4a.trustscore.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Full stack: HTTP, validation, scoring, JPA and Flyway against a real PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ListingApiTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock testClock() {
            return Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneId.of("Asia/Kolkata"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private long createDealer(String name) throws Exception {
        String body = mvc.perform(post("/api/v1/dealers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "city": "Jaipur", "trustmarkCertified": false}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    /** Each test car gets its own odometer reading, so tests sharing the database don't look like clones. */
    private static final AtomicInteger NEXT_KM = new AtomicInteger();

    private Map<String, Object> cleanSwift(long dealerId, String registration) {
        Map<String, Object> listing = new LinkedHashMap<>();
        listing.put("dealerId", dealerId);
        listing.put("make", "Maruti");
        listing.put("model", "Swift VDI");
        listing.put("year", 2019);
        listing.put("kmDriven", 50_000 + 2_000 * NEXT_KM.getAndIncrement());
        listing.put("fuel", "Diesel");
        listing.put("transmission", "Manual");
        listing.put("owners", "FIRST");
        listing.put("askingPrice", 520_000);
        listing.put("registrationNumber", registration);
        listing.put("rcAvailable", true);
        listing.put("insuranceValidUntil", "2027-01-31");
        listing.put("serviceHistoryAvailable", true);
        return listing;
    }

    private JsonNode createListing(Map<String, Object> listing) throws Exception {
        String body = mvc.perform(post("/api/v1/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(listing)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/listings/")))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    void cleanListingIsTrusted() throws Exception {
        long dealer = createDealer("Clean Cars");
        JsonNode created = createListing(cleanSwift(dealer, "RJ14 AB 1001"));

        assertThat(created.at("/trustReport/band").asText()).isEqualTo("TRUSTED");
        assertThat(created.at("/listing/registrationNumber").asText())
                .isEqualTo("RJ14AB1001");

        long id = created.at("/listing/id").asLong();
        mvc.perform(get("/api/v1/listings/{id}/trust-report", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listingId").value(id))
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.fairPrice").value(greaterThan(0)))
                .andExpect(jsonPath("$.normalRangeLow").value(lessThan(created.at("/trustReport/fairPrice").asInt())))
                .andExpect(jsonPath("$.normalRangeHigh").value(greaterThan(created.at("/trustReport/fairPrice").asInt())));

        mvc.perform(get("/api/v1/dealers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem((int) dealer)));
    }

    @Test
    void phantomListingAtAnotherDealerIsCaught() throws Exception {
        long realDealer = createDealer("Real Owner Motors");
        long otherDealer = createDealer("Too Good Deals");
        createListing(cleanSwift(realDealer, "RJ14CD2002"));

        Map<String, Object> phantom = cleanSwift(otherDealer, "rj-14-cd-2002");
        phantom.put("askingPrice", 190_000);
        JsonNode created = createListing(phantom);

        assertThat(created.at("/trustReport/band").asText()).isEqualTo("HIGH_RISK");
        assertThat(created.at("/trustReport/findings").findValuesAsText("code"))
                .contains("DUPLICATE_REGISTRATION_OTHER_DEALER", "PRICE_TOO_LOW");

        mvc.perform(get("/api/v1/listings").param("band", "HIGH_RISK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id").value(hasItem(created.at("/listing/id").asInt())))
                .andExpect(jsonPath("$.page.totalElements").value(greaterThan(0)));
    }

    @Test
    void removedListingNoLongerCountsAsDuplicate() throws Exception {
        long dealer = createDealer("Sold Cars");
        JsonNode first = createListing(cleanSwift(dealer, "RJ14EF3003"));
        mvc.perform(post("/api/v1/listings/{id}/remove", first.at("/listing/id").asLong()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMOVED"));

        long otherDealer = createDealer("Next Owner");
        JsonNode second = createListing(cleanSwift(otherDealer, "RJ14EF3003"));
        assertThat(second.at("/trustReport/findings").findValuesAsText("code"))
                .doesNotContain("DUPLICATE_REGISTRATION_OTHER_DEALER");
    }

    @Test
    void sameCarWithoutRegistrationIsPossibleClone() throws Exception {
        long dealer = createDealer("Clone Source");
        Map<String, Object> original = cleanSwift(dealer, "RJ14GH4004");
        original.put("model", "Swift ZXI");
        original.put("fuel", "Petrol");
        original.put("year", 2018);
        original.put("kmDriven", 41_234);
        createListing(original);

        Map<String, Object> clone = new LinkedHashMap<>(original);
        clone.put("dealerId", createDealer("Clone Poster"));
        clone.put("registrationNumber", null);
        clone.put("kmDriven", 41_300);
        JsonNode created = createListing(clone);

        assertThat(created.at("/trustReport/findings").findValuesAsText("code"))
                .contains("POSSIBLE_CLONED_LISTING");
    }

    @Test
    void dealerSignalsFeedIntoScore() throws Exception {
        long dealer = createDealer("Slow Paperwork Ltd");
        mvc.perform(put("/api/v1/dealers/{id}/signals", dealer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"openComplaints": 6, "pendingRcTransfers": 4}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingRcTransfers").value(4));

        mvc.perform(post("/api/v1/listings/check").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(cleanSwift(dealer, "RJ14JK5005"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listingId").doesNotExist())
                .andExpect(jsonPath("$.score").value(70))
                .andExpect(jsonPath("$.band").value("REVIEW"))
                .andExpect(jsonPath("$.findings[*].code").value(hasItem("DEALER_PENDING_RC_TRANSFERS")));
    }

    @Test
    void dryRunCheckDoesNotSave() throws Exception {
        long dealer = createDealer("Careful Dealer");
        mvc.perform(post("/api/v1/listings/check").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(cleanSwift(dealer, "RJ14LM6006"))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/dealers/{id}", dealer))
                .andExpect(jsonPath("$.listings").value(0));
    }

    @Test
    void invalidRequestsAreRejected() throws Exception {
        long dealer = createDealer("Typo Motors");
        Map<String, Object> bad = cleanSwift(dealer, "RJ14NP7007");
        bad.put("fuel", "Steam");
        bad.put("askingPrice", -5);
        mvc.perform(post("/api/v1/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());

        Map<String, Object> future = cleanSwift(dealer, "RJ14NP7008");
        future.put("year", 2030);
        mvc.perform(post("/api/v1/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(future)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("future")));

        mvc.perform(post("/api/v1/listings").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(cleanSwift(999_999, "RJ14NP7009"))))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/listings").param("band", "NOT_A_BAND"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void priceEstimateEndpoint() throws Exception {
        mvc.perform(get("/api/v1/market/price-estimate")
                        .param("make", "Hyundai").param("model", "Creta 1.6").param("year", "2018")
                        .param("kmDriven", "40000").param("fuel", "Diesel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basedOn").value("MODEL"))
                .andExpect(jsonPath("$.fairPrice").value(greaterThan(300_000)));

        mvc.perform(get("/api/v1/market/price-estimate")
                        .param("make", "Lucid").param("model", "Air").param("year", "2023").param("kmDriven", "100"))
                .andExpect(status().isNotFound());
    }

    @Test
    void marketAuditSummarisesDataset() throws Exception {
        mvc.perform(get("/api/v1/market/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(4340))
                .andExpect(jsonPath("$.distinctRows").value(3577))
                .andExpect(jsonPath("$.exactDuplicateRows").value(763))
                .andExpect(jsonPath("$.findingCounts.PRICE_TOO_LOW").value(greaterThan(0)))
                .andExpect(jsonPath("$.flaggedBySellerType.Dealer.rows").value(greaterThan(0)))
                .andExpect(jsonPath("$.findingCounts").value(not(hasItem("PRICE_UNVERIFIED"))));
    }

    @Test
    void modelCardReportsHeldOutAccuracy() throws Exception {
        String body = mvc.perform(get("/api/v1/market/model-card"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.r2").value(greaterThan(0.85)))
                .andExpect(jsonPath("$.medianErrorPercent").value(lessThan(20.0)))
                .andExpect(jsonPath("$.withinNormalRange").value(greaterThan(90.0)))
                .andReturn().getResponse().getContentAsString();
        JsonNode card = json.readTree(body);
        assertThat(card.get("points")).hasSize(card.get("holdoutRows").asInt());
        assertThat(card.get("trainingRows").asInt() + card.get("holdoutRows").asInt()).isLessThanOrEqualTo(3577);
    }

    @Test
    void demoPageAndApiDocsAreServed() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("Listing Trust Score")));
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Listing Trust Score API"))
                .andExpect(jsonPath("$.paths['/api/v1/listings/check']").exists());
    }
}
