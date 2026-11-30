package com.n3h4a.trustscore.checks;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class RegistrationNumberTest {

    @Test
    void normalisesSpacingAndCase() {
        assertThat(RegistrationNumber.normalise(" rj-14 cd.1234 ")).hasValue("RJ14CD1234");
        assertThat(RegistrationNumber.normalise("  ")).isEmpty();
        assertThat(RegistrationNumber.normalise(null)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RJ14CD1234", "DL3CAB1234", "MH12A1234", "KA011234", "22BH1234AB"})
    void acceptsValidFormats(String number) {
        assertThat(RegistrationNumber.isValid(number)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RJ14CD123", "1234RJ14", "RJ14CDEF1234", "22BH12AB", "R14CD1234"})
    void rejectsInvalidFormats(String number) {
        assertThat(RegistrationNumber.isValid(number)).isFalse();
    }
}
