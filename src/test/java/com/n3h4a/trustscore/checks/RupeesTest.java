package com.n3h4a.trustscore.checks;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RupeesTest {

    @ParameterizedTest
    @CsvSource({
            "0, ₹0",
            "999, ₹999",
            "1000, '₹1,000'",
            "99999, '₹99,999'",
            "350000, '₹3,50,000'",
            "1250000, '₹12,50,000'",
            "12500000, '₹1,25,00,000'",
            "-45000, '-₹45,000'"
    })
    void usesIndianGrouping(long amount, String expected) {
        assertThat(Rupees.format(amount)).isEqualTo(expected);
    }
}
