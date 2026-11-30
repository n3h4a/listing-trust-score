package com.n3h4a.trustscore;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(
        title = "Listing Trust Score API",
        version = "0.2.0",
        description = "Scores used-car dealer listings 0-100 with explained findings: bait prices, phantom and "
                + "duplicate listings, odometer rollback, missing RC and dealer history."))
@ConfigurationPropertiesScan
public class TrustScoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrustScoreApplication.class, args);
    }
}
