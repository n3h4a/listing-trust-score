package com.n3h4a.trustscore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TrustScoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrustScoreApplication.class, args);
    }
}
