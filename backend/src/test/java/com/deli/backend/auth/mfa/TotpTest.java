package com.deli.backend.auth.mfa;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TotpTest {

    /** RFC 6238 Appendix B, SHA-1, 8 digits: the reference implementation's own test vectors. */
    @ParameterizedTest
    @CsvSource({
            "59, 94287082",
            "1111111109, 07081804",
            "1111111111, 14050471",
            "1234567890, 89005924",
            "2000000000, 69279037",
            "20000000000, 65353130" })
    void code_matchesTheRfc6238TestVectors(long epochSeconds, String expected) {
        byte[] secret = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

        assertThat(Totp.code(secret, Totp.step(Instant.ofEpochSecond(epochSeconds)), 8)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({ "59, 287082", "1111111109, 081804" })
    void code_sixDigits_isTheLastSixOfTheEightDigitCode(long epochSeconds, String expected) {
        byte[] secret = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

        assertThat(Totp.code(secret, Totp.step(Instant.ofEpochSecond(epochSeconds)))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({ "0, 0", "29, 0", "30, 1", "59, 1", "60, 2" })
    void step_isThirtySecondWindows(long epochSeconds, long step) {
        assertThat(Totp.step(Instant.ofEpochSecond(epochSeconds))).isEqualTo(step);
    }
}
