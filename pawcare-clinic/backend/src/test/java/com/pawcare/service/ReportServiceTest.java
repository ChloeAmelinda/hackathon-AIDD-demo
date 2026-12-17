package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

  @Mock private StayRepository stayRepository;

  private ReportService reportService;

  @BeforeEach
  void setUp() {
    reportService = new ReportService(stayRepository);
  }

  private Stay completedStay(
      Long id,
      String petName,
      KennelType type,
      LocalDate date,
      int totalPrice,
      Integer totalFee,
      Integer discount,
      Integer finalAmount) {
    Stay stay = new Stay();
    stay.setId(id);
    stay.setPetName(petName);
    stay.setOwnerName("Owner");
    stay.setKennelType(type);
    stay.setCheckInDate(date);
    stay.setNights(2);
    stay.setTotalPrice(totalPrice);
    stay.setTotalFee(totalFee);
    stay.setDiscount(discount);
    stay.setFinalAmount(finalAmount);
    stay.setStatus(StayStatus.COMPLETED);
    return stay;
  }

  @Test
  @DisplayName("Daily report for 2026-12-26: 4 SMALL BOOKED, 0 LARGE BOOKED, 0 COMPLETED -> revenue 0")
  void getDailyReport_2026_12_26_fullSmallAndZeroRevenue() {
    LocalDate date = LocalDate.of(2026, 12, 26);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(4L);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(0L);
    when(stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED))
        .thenReturn(List.of());

    DailyReportResponse report = reportService.getDailyReport("2026-12-26");

    assertThat(report.date()).isEqualTo("2026-12-26");
    assertThat(report.capacity().small().used()).isEqualTo(4);
    assertThat(report.capacity().small().available()).isEqualTo(0);
    assertThat(report.capacity().small().total()).isEqualTo(4);
    assertThat(report.capacity().large().used()).isEqualTo(0);
    assertThat(report.capacity().large().available()).isEqualTo(4);
    assertThat(report.capacity().large().total()).isEqualTo(4);
    assertThat(report.completedCount()).isEqualTo(0L);
    assertThat(report.totalBasePrice()).isEqualTo(0L);
    assertThat(report.totalRescheduleFee()).isEqualTo(0L);
    assertThat(report.totalDiscount()).isEqualTo(0L);
    assertThat(report.totalFinalAmount()).isEqualTo(0L);
  }

  @Test
  @DisplayName("Daily report for 2026-12-15 with seed #5 Max (finalAmount == null) falls back to 500,000")
  void getDailyReport_2026_12_15_nullFinalAmountFallback() {
    LocalDate date = LocalDate.of(2026, 12, 15);
    Stay max = completedStay(5L, "Max", KennelType.LARGE, date, 500_000, 0, 0, null);

    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(0L);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(0L);
    when(stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED))
        .thenReturn(List.of(max));

    DailyReportResponse report = reportService.getDailyReport("2026-12-15");

    assertThat(report.date()).isEqualTo("2026-12-15");
    assertThat(report.completedCount()).isEqualTo(1L);
    assertThat(report.totalBasePrice()).isEqualTo(500_000L);
    assertThat(report.totalRescheduleFee()).isEqualTo(0L);
    assertThat(report.totalDiscount()).isEqualTo(0L);
    assertThat(report.totalFinalAmount()).isEqualTo(500_000L);
  }

  @Test
  @DisplayName("Daily report aggregates multiple COMPLETED stays with totalFee, discount, and fallback finalAmount")
  void getDailyReport_multipleCompletedStays_aggregatesRevenueCorrectly() {
    LocalDate date = LocalDate.of(2026, 12, 22);
    Stay stayA = completedStay(2L, "Bong", KennelType.SMALL, date, 600_000, 90_000, 60_000, 630_000);
    Stay stayB = completedStay(10L, "Alaska", KennelType.LARGE, date, 1_500_000, 0, 100_000, 1_400_000);
    Stay stayC = completedStay(11L, "Legacy", KennelType.LARGE, date, 500_000, 150_000, 50_000, null);

    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(2L);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(1L);
    when(stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED))
        .thenReturn(List.of(stayA, stayB, stayC));

    DailyReportResponse report = reportService.getDailyReport("2026-12-22");

    assertThat(report.capacity().small().used()).isEqualTo(2);
    assertThat(report.capacity().small().available()).isEqualTo(2);
    assertThat(report.capacity().large().used()).isEqualTo(1);
    assertThat(report.capacity().large().available()).isEqualTo(3);
    assertThat(report.completedCount()).isEqualTo(3L);
    assertThat(report.totalBasePrice()).isEqualTo(2_600_000L);
    assertThat(report.totalRescheduleFee()).isEqualTo(240_000L);
    assertThat(report.totalDiscount()).isEqualTo(210_000L);
    assertThat(report.totalFinalAmount()).isEqualTo(2_630_000L);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "2026-02-31", "2026-02-29", "2026-2-5", "not-a-date"})
  @DisplayName("Rejects missing or invalid date with 400")
  void getDailyReport_invalidDate_throws400(String badDate) {
    assertThatThrownBy(() -> reportService.getDailyReport(badDate))
        .isInstanceOf(ApiException.class)
        .extracting(ex -> ((ApiException) ex).getStatus())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }
}
