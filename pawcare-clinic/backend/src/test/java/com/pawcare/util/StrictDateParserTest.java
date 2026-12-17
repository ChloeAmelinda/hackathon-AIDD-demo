package com.pawcare.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pawcare.exception.ApiException;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

class StrictDateParserTest {

  @Test
  @DisplayName("Parses valid ISO YYYY-MM-DD date")
  void parse_validIsoDate_returnsLocalDate() {
    LocalDate parsed = StrictDateParser.parse("2026-12-20", "checkInDate");
    assertThat(parsed).isEqualTo(LocalDate.of(2026, 12, 20));
  }

  @Test
  @DisplayName("Trims surrounding whitespace before parsing valid ISO date")
  void parse_validDateWithWhitespace_trimsAndParses() {
    LocalDate parsed = StrictDateParser.parse("  2026-12-25  ", "checkInDate");
    assertThat(parsed).isEqualTo(LocalDate.of(2026, 12, 25));
  }

  @Test
  @DisplayName("Parses Feb 29 on a valid leap year")
  void parse_validLeapYearDate_returnsLocalDate() {
    LocalDate parsed = StrictDateParser.parse("2028-02-29", "checkInDate");
    assertThat(parsed).isEqualTo(LocalDate.of(2028, 2, 29));
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-02-31", "2026-02-29", "2026-2-5", "2026-13-01", "20/12/2026", "invalid"})
  @DisplayName("Rejects non-existent calendar dates and non-strict formats with 400")
  void parse_invalidDatesOrFormats_throws400(String rawDate) {
    assertThatThrownBy(() -> StrictDateParser.parse(rawDate, "checkInDate"))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> {
          ApiException apiEx = (ApiException) ex;
          assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
          assertThat(apiEx.getMessage()).contains("checkInDate");
        });
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "\t\n"})
  @DisplayName("Rejects null and blank input with 400")
  void parse_nullOrBlank_throws400(String rawDate) {
    assertThatThrownBy(() -> StrictDateParser.parse(rawDate, "date"))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> {
          ApiException apiEx = (ApiException) ex;
          assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
          assertThat(apiEx.getMessage()).contains("date");
        });
  }
}
