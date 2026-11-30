package com.n3h4a.trustscore.pricing;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

/**
 * Reads the public CarDekho listings dataset
 * (columns: name, year, selling_price, km_driven, fuel, seller_type, transmission, owner).
 */
public final class MarketDataLoader {

    private MarketDataLoader() {
    }

    public static List<MarketListing> load(InputStream csv) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .build();
        List<MarketListing> listings = new ArrayList<>();
        try (Reader reader = new InputStreamReader(csv, StandardCharsets.UTF_8)) {
            for (CSVRecord row : format.parse(reader)) {
                listings.add(toListing(row));
            }
        }
        return listings;
    }

    private static MarketListing toListing(CSVRecord row) {
        String title = row.get("name");
        String[] words = title.split("\\s+", 2);
        String make = words[0];
        String model = words.length > 1 ? words[1] : "";
        CarSpec spec = new CarSpec(
                make,
                model,
                Integer.parseInt(row.get("year")),
                Long.parseLong(row.get("km_driven")),
                row.get("fuel"),
                row.get("transmission"),
                row.get("seller_type"),
                OwnerCount.fromLabel(row.get("owner")));
        return new MarketListing(title, spec, Long.parseLong(row.get("selling_price")));
    }

    /** Removes rows that are identical in every column. */
    public static List<MarketListing> distinct(List<MarketListing> listings) {
        return listings.stream().distinct().toList();
    }
}
