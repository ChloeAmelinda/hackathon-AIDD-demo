package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleLogResponse;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class StayServiceTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

  @Mock private StayRepository stayRepository;
  @Mock private RescheduleLogRepository rescheduleLogRepository;
  @Mock private SystemDateProvider systemDateProvider;

  private StayService stayService;

  @BeforeEach
  void setUp() {
    stayService = new StayService(stayRepository, rescheduleLogRepository, systemDateProvider);
    lenient().when(systemDateProvider.getToday()).thenReturn(TODAY);
  }

  private Stay buildStay(
      Long id,
      String petName,
      String ownerName,
      KennelType kennelType,
      LocalDate checkInDate,
      int nights,
      StayStatus status) {
    Stay stay = new Stay();
    stay.setId(id);
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(nights);
    stay.setTotalPrice(kennelType.getPricePerNight() * nights);
    stay.setStatus(status);
    stay.setRescheduleCount(0);
    stay.setTotalFee(0);
    stay.setDiscount(0);
    return stay;
  }

  @Nested
  @DisplayName("Problem 1 - List & Filter Stays")
  class ListStaysTests {

    @Test
    @DisplayName("Trims petName (' milo ') and delegates to case-insensitive repository search")
    void listStays_trimsPetName_returnsMatchingStay() {
      Stay milo =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
      when(stayRepository.searchStays("milo", null)).thenReturn(List.of(milo));

      List<StayResponse> result = stayService.listStays(" milo ", null);

      assertThat(result).hasSize(1);
      assertThat(result.get(0).petName()).isEqualTo("Milo");
      verify(stayRepository).searchStays("milo", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"BOOKED", "CANCELLED", "COMPLETED", " BOOKED "})
    @DisplayName("Accepts valid status filter values")
    void listStays_validStatus_passesParsedEnum(String rawStatus) {
      StayStatus expected = StayStatus.valueOf(rawStatus.trim());
      when(stayRepository.searchStays(null, expected)).thenReturn(List.of());

      List<StayResponse> result = stayService.listStays("   ", rawStatus);

      assertThat(result).isEmpty();
      verify(stayRepository).searchStays(null, expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Treats null or blank status as no filter")
    void listStays_blankStatus_passesNull(String rawStatus) {
      when(stayRepository.searchStays(null, null)).thenReturn(List.of());

      stayService.listStays(null, rawStatus);

      verify(stayRepository).searchStays(null, null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"INVALID", "booked", "PENDING"})
    @DisplayName("Rejects invalid status with 400")
    void listStays_invalidStatus_throws400(String invalidStatus) {
      assertThatThrownBy(() -> stayService.listStays(null, invalidStatus))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
      verify(stayRepository, never()).searchStays(any(), any());
    }
  }

  @Nested
  @DisplayName("Problem 1 - Create Stay")
  class CreateStayTests {

    @Test
    @DisplayName("Creates SMALL stay at 200,000 VND/night and trims names")
    void createStay_smallKennel_calculates200kPerNight() {
      LocalDate checkIn = LocalDate.of(2026, 12, 25);
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              checkIn, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(1L);
      when(stayRepository.save(any(Stay.class)))
          .thenAnswer(inv -> {
            Stay s = inv.getArgument(0);
            s.setId(10L);
            return s;
          });

      CreateStayRequest request =
          new CreateStayRequest("  Corgi  ", "  Minh  ", "SMALL", "2026-12-25", 2);
      StayResponse response = stayService.createStay(request);

      assertThat(response.id()).isEqualTo(10L);
      assertThat(response.petName()).isEqualTo("Corgi");
      assertThat(response.ownerName()).isEqualTo("Minh");
      assertThat(response.kennelType()).isEqualTo("SMALL");
      assertThat(response.checkInDate()).isEqualTo("2026-12-25");
      assertThat(response.nights()).isEqualTo(2);
      assertThat(response.totalPrice()).isEqualTo(400_000);
      assertThat(response.status()).isEqualTo("BOOKED");
      assertThat(response.rescheduleCount()).isEqualTo(0);
      assertThat(response.totalFee()).isEqualTo(0);
      assertThat(response.discount()).isEqualTo(0);
      assertThat(response.finalAmount()).isNull();
    }

    @Test
    @DisplayName("Creates LARGE stay at 250,000 VND/night")
    void createStay_largeKennel_calculates250kPerNight() {
      LocalDate checkIn = LocalDate.of(2026, 12, 26);
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              checkIn, KennelType.LARGE, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

      CreateStayRequest request =
          new CreateStayRequest("Husky", "Lan", "LARGE", "2026-12-26", 3);
      StayResponse response = stayService.createStay(request);

      assertThat(response.kennelType()).isEqualTo("LARGE");
      assertThat(response.totalPrice()).isEqualTo(750_000);
      assertThat(response.status()).isEqualTo("BOOKED");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 30})
    @DisplayName("Allows boundary nights values 1 and 30 on checkInDate == TODAY")
    void createStay_boundaryNights1And30_succeeds(int nights) {
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              TODAY, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

      CreateStayRequest request =
          new CreateStayRequest("Miu", "Ha", "SMALL", "2026-12-20", nights);
      StayResponse response = stayService.createStay(request);

      assertThat(response.nights()).isEqualTo(nights);
      assertThat(response.totalPrice()).isEqualTo(200_000 * nights);
    }

    @Test
    @DisplayName("Rejects nights = 0, 31, negative, or null with 400")
    void createStay_invalidNights_throws400() {
      for (Integer invalidNights : new Integer[] {0, 31, -2, null}) {
        CreateStayRequest request =
            new CreateStayRequest("Miu", "Ha", "SMALL", "2026-12-25", invalidNights);
        assertThatThrownBy(() -> stayService.createStay(request))
            .isInstanceOf(ApiException.class)
            .extracting(ex -> ((ApiException) ex).getStatus())
            .isEqualTo(HttpStatus.BAD_REQUEST);
      }
      verify(stayRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rejects checkInDate earlier than TODAY with 400")
    void createStay_checkInDateBeforeToday_throws400() {
      CreateStayRequest request =
          new CreateStayRequest("Miu", "Ha", "SMALL", "2026-12-19", 2);

      assertThatThrownBy(() -> stayService.createStay(request))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
      verify(stayRepository, never()).save(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"MEDIUM", "small", "large", "   "})
    @DisplayName("Rejects invalid or missing kennelType with 400")
    void createStay_invalidKennelType_throws400(String kennelType) {
      CreateStayRequest request =
          new CreateStayRequest("Miu", "Ha", kennelType, "2026-12-25", 2);

      assertThatThrownBy(() -> stayService.createStay(request))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
      verify(stayRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rejects null request, blank names, and names exceeding 100 chars with 400")
    void createStay_invalidBodyOrNames_throws400() {
      assertThatThrownBy(() -> stayService.createStay(null))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);

      String over100 = "a".repeat(101);
      List<CreateStayRequest> invalidRequests =
          List.of(
              new CreateStayRequest("  ", "Owner", "SMALL", "2026-12-25", 2),
              new CreateStayRequest("Pet", "", "SMALL", "2026-12-25", 2),
              new CreateStayRequest(over100, "Owner", "SMALL", "2026-12-25", 2),
              new CreateStayRequest("Pet", over100, "SMALL", "2026-12-25", 2));

      for (CreateStayRequest req : invalidRequests) {
        assertThatThrownBy(() -> stayService.createStay(req))
            .isInstanceOf(ApiException.class)
            .extracting(ex -> ((ApiException) ex).getStatus())
            .isEqualTo(HttpStatus.BAD_REQUEST);
      }
    }

    @Test
    @DisplayName("Blocks booking when same kennelType already has 4 BOOKED stays (409)")
    void createStay_sameKennelCapacityFull_throws409() {
      LocalDate fullDate = LocalDate.of(2026, 12, 26);
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              fullDate, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(4L);

      CreateStayRequest request =
          new CreateStayRequest("Poodle", "Trang", "SMALL", "2026-12-26", 1);

      assertThatThrownBy(() -> stayService.createStay(request))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.CONFLICT);
      verify(stayRepository, never()).save(any());
    }

    @Test
    @DisplayName("Allows booking LARGE kennel on a date where SMALL is full (4/4)")
    void createStay_otherKennelTypeHasCapacity_succeeds() {
      LocalDate date = LocalDate.of(2026, 12, 26);
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              date, KennelType.LARGE, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

      CreateStayRequest request =
          new CreateStayRequest("Golden", "Nam", "LARGE", "2026-12-26", 1);
      StayResponse response = stayService.createStay(request);

      assertThat(response.kennelType()).isEqualTo("LARGE");
      assertThat(response.totalPrice()).isEqualTo(250_000);
    }
  }

  @Nested
  @DisplayName("Problem 1 - Cancel Stay")
  class CancelStayTests {

    @Test
    @DisplayName("Transitions BOOKED stay to CANCELLED")
    void cancelStay_booked_setsCancelled() {
      Stay stay =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
      when(stayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(stay));
      when(stayRepository.save(stay)).thenReturn(stay);

      StayResponse response = stayService.cancelStay(1L);

      assertThat(response.status()).isEqualTo("CANCELLED");
      verify(stayRepository).save(stay);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CANCELLED", "COMPLETED"})
    @DisplayName("Rejects cancelling CANCELLED or COMPLETED stays with 409")
    void cancelStay_nonBooked_throws409(String statusName) {
      Stay stay =
          buildStay(
              4L,
              "Kiki",
              "Binh",
              KennelType.SMALL,
              LocalDate.of(2026, 12, 28),
              1,
              StayStatus.valueOf(statusName));
      when(stayRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(stay));

      assertThatThrownBy(() -> stayService.cancelStay(4L))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.CONFLICT);
      verify(stayRepository, never()).save(any());
    }

    @Test
    @DisplayName("Returns 404 when stay does not exist")
    void cancelStay_notFound_throws404() {
      when(stayRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> stayService.cancelStay(999L))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  @Nested
  @DisplayName("Problem 2 - Reschedule with Tiered Fee & History")
  class RescheduleStayTests {

    @Test
    @DisplayName("Charges 0% fee when daysBefore >= 3, saves RescheduleLog, and returns {stay, fee, history}")
    void rescheduleStay_threeOrMoreDaysBefore_zeroFeeAndPersistsLog() {
      LocalDate oldDate = LocalDate.of(2026, 12, 25); // 5 days before
      LocalDate newDate = LocalDate.of(2026, 12, 27);
      Stay stay = buildStay(1L, "Milo", "An", KennelType.SMALL, oldDate, 2, StayStatus.BOOKED);

      when(stayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(stay));
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              newDate, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(stay)).thenReturn(stay);

      RescheduleLog savedLog = new RescheduleLog(stay, oldDate, newDate, 5, 0, TODAY);
      savedLog.setId(100L);
      when(rescheduleLogRepository.saveAndFlush(any(RescheduleLog.class))).thenReturn(savedLog);
      when(rescheduleLogRepository.findByStayIdOrderByIdAsc(1L)).thenReturn(List.of(savedLog));

      RescheduleResponse response =
          stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-27"));

      assertThat(response.fee()).isEqualTo(0);
      assertThat(response.stay().checkInDate()).isEqualTo("2026-12-27");
      assertThat(response.stay().rescheduleCount()).isEqualTo(1);
      assertThat(response.stay().totalFee()).isEqualTo(0);
      assertThat(response.history()).hasSize(1);
      assertThat(response.history().get(0).oldDate()).isEqualTo("2026-12-25");
      assertThat(response.history().get(0).newDate()).isEqualTo("2026-12-27");
      assertThat(response.history().get(0).daysBefore()).isEqualTo(5);
      assertThat(response.history().get(0).fee()).isEqualTo(0);
      assertThat(response.history().get(0).rescheduledAt()).isEqualTo("2026-12-20");

      ArgumentCaptor<RescheduleLog> logCaptor = ArgumentCaptor.forClass(RescheduleLog.class);
      verify(rescheduleLogRepository).saveAndFlush(logCaptor.capture());
      assertThat(logCaptor.getValue().getOldDate()).isEqualTo(oldDate);
      assertThat(logCaptor.getValue().getNewDate()).isEqualTo(newDate);
      assertThat(logCaptor.getValue().getDaysBefore()).isEqualTo(5);
      assertThat(logCaptor.getValue().getFee()).isEqualTo(0);
      assertThat(logCaptor.getValue().getRescheduledAt()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("Charges 0% fee at exact boundary daysBefore == 3")
    void rescheduleStay_exactThreeDaysBefore_zeroFee() {
      LocalDate oldDate = LocalDate.of(2026, 12, 23); // 3 days before
      LocalDate newDate = LocalDate.of(2026, 12, 29);
      Stay stay = buildStay(11L, "Bean", "An", KennelType.SMALL, oldDate, 2, StayStatus.BOOKED);

      when(stayRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(stay));
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              newDate, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(stay)).thenReturn(stay);
      when(rescheduleLogRepository.findByStayIdOrderByIdAsc(11L)).thenReturn(List.of());

      RescheduleResponse response =
          stayService.rescheduleStay(11L, new RescheduleRequest("2026-12-29"));

      assertThat(response.fee()).isEqualTo(0);
      assertThat(response.stay().totalFee()).isEqualTo(0);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    @DisplayName("Charges 15% fee when daysBefore is 1 or 2")
    void rescheduleStay_oneOrTwoDaysBefore_fifteenPercentFee(int daysBefore) {
      LocalDate oldDate = TODAY.plusDays(daysBefore);
      LocalDate newDate = LocalDate.of(2026, 12, 27);
      // Stay #2 Bong: SMALL, 3 nights -> totalPrice = 600,000; 15% = 90,000
      Stay stay = buildStay(2L, "Bong", "Chi", KennelType.SMALL, oldDate, 3, StayStatus.BOOKED);

      when(stayRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(stay));
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              newDate, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(stay)).thenReturn(stay);
      RescheduleLog savedLog = new RescheduleLog(stay, oldDate, newDate, daysBefore, 90_000, TODAY);
      savedLog.setId(201L);
      when(rescheduleLogRepository.findByStayIdOrderByIdAsc(2L)).thenReturn(List.of(savedLog));

      RescheduleResponse response =
          stayService.rescheduleStay(2L, new RescheduleRequest("2026-12-27"));

      assertThat(response.fee()).isEqualTo(90_000);
      assertThat(response.stay().totalFee()).isEqualTo(90_000);
      assertThat(response.stay().rescheduleCount()).isEqualTo(1);
      assertThat(response.history()).hasSize(1);
    }

    @Test
    @DisplayName("Charges 30% fee when daysBefore == 0 (same day as check-in)")
    void rescheduleStay_zeroDaysBefore_thirtyPercentFee() {
      LocalDate newDate = LocalDate.of(2026, 12, 26);
      // Stay #3 Lucky: LARGE, 2 nights -> totalPrice = 500,000; 30% = 150,000
      // Also verifies LARGE can reschedule onto 2026-12-26 where SMALL is 4/4 but LARGE is 0/4
      Stay stay = buildStay(3L, "Lucky", "Dung", KennelType.LARGE, TODAY, 2, StayStatus.BOOKED);

      when(stayRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(stay));
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              newDate, KennelType.LARGE, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(stay)).thenReturn(stay);
      RescheduleLog savedLog = new RescheduleLog(stay, TODAY, newDate, 0, 150_000, TODAY);
      savedLog.setId(301L);
      when(rescheduleLogRepository.findByStayIdOrderByIdAsc(3L)).thenReturn(List.of(savedLog));

      RescheduleResponse response =
          stayService.rescheduleStay(3L, new RescheduleRequest("2026-12-26"));

      assertThat(response.fee()).isEqualTo(150_000);
      assertThat(response.stay().totalFee()).isEqualTo(150_000);
      assertThat(response.stay().checkInDate()).isEqualTo("2026-12-26");
      assertThat(response.history()).hasSize(1);
    }

    @Test
    @DisplayName("Accumulates totalFee and rescheduleCount on 2nd reschedule")
    void rescheduleStay_secondReschedule_accumulatesFee() {
      LocalDate oldDate = TODAY;
      LocalDate newDate = LocalDate.of(2026, 12, 29);
      Stay stay = buildStay(2L, "Bong", "Chi", KennelType.SMALL, oldDate, 3, StayStatus.BOOKED);
      stay.setRescheduleCount(1);
      stay.setTotalFee(90_000);

      when(stayRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(stay));
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              newDate, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(0L);
      when(stayRepository.save(stay)).thenReturn(stay);
      when(rescheduleLogRepository.findByStayIdOrderByIdAsc(2L)).thenReturn(List.of());

      RescheduleResponse response =
          stayService.rescheduleStay(2L, new RescheduleRequest("2026-12-29"));

      assertThat(response.fee()).isEqualTo(180_000);
      assertThat(response.stay().totalFee()).isEqualTo(270_000);
      assertThat(response.stay().rescheduleCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("Blocks reschedule when checkInDate is already in the past (daysBefore < 0) with 409")
    void rescheduleStay_daysBeforeNegative_throws409() {
      Stay stay =
          buildStay(20L, "Old", "An", KennelType.SMALL, LocalDate.of(2026, 12, 19), 2, StayStatus.BOOKED);
      when(stayRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(stay));

      assertThatThrownBy(() -> stayService.rescheduleStay(20L, new RescheduleRequest("2026-12-25")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.CONFLICT);
      verify(rescheduleLogRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Blocks 3rd reschedule when rescheduleCount == 2 with 409")
    void rescheduleStay_thirdAttempt_throws409() {
      Stay stay =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
      stay.setRescheduleCount(2);
      when(stayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(stay));

      assertThatThrownBy(() -> stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-28")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.CONFLICT);
      verify(rescheduleLogRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Blocks reschedule when target date has 4/4 BOOKED stays for same kennelType (409)")
    void rescheduleStay_targetCapacityFull_throws409() {
      LocalDate fullDate = LocalDate.of(2026, 12, 26);
      Stay stay =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
      when(stayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(stay));
      when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              fullDate, KennelType.SMALL, StayStatus.BOOKED))
          .thenReturn(4L);

      assertThatThrownBy(() -> stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-26")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.CONFLICT);
      verify(rescheduleLogRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Rejects rescheduling to the same current checkInDate with 400")
    void rescheduleStay_sameDate_throws400() {
      Stay stay =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
      when(stayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(stay));

      assertThatThrownBy(() -> stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-25")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-19", "2026-02-31", "2026-2-5", ""})
    @DisplayName("Rejects past or invalid newDate with 400")
    void rescheduleStay_pastOrInvalidDate_throws400(String badDate) {
      assertThatThrownBy(() -> stayService.rescheduleStay(1L, new RescheduleRequest(badDate)))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
      verify(stayRepository, never()).findByIdForUpdate(any());
    }

    @Test
    @DisplayName("Rejects null reschedule request body with 400")
    void rescheduleStay_nullRequest_throws400() {
      assertThatThrownBy(() -> stayService.rescheduleStay(1L, null))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CANCELLED", "COMPLETED"})
    @DisplayName("Rejects rescheduling CANCELLED or COMPLETED stays with 409")
    void rescheduleStay_wrongStatus_throws409(String statusName) {
      Stay stay =
          buildStay(
              4L,
              "Kiki",
              "Binh",
              KennelType.SMALL,
              LocalDate.of(2026, 12, 28),
              1,
              StayStatus.valueOf(statusName));
      when(stayRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(stay));

      assertThatThrownBy(() -> stayService.rescheduleStay(4L, new RescheduleRequest("2026-12-29")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Returns 404 when stay does not exist")
    void rescheduleStay_notFound_throws404() {
      when(stayRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> stayService.rescheduleStay(999L, new RescheduleRequest("2026-12-29")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Gets reschedule logs for existing stay and returns 404 for unknown stay")
    void getRescheduleLogs_returnsLogsOr404() {
      Stay stay =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 27), 2, StayStatus.BOOKED);
      RescheduleLog log =
          new RescheduleLog(stay, LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 27), 5, 0, TODAY);
      log.setId(50L);

      when(stayRepository.existsById(1L)).thenReturn(true);
      when(rescheduleLogRepository.findByStayIdOrderByIdAsc(1L)).thenReturn(List.of(log));

      List<RescheduleLogResponse> logs = stayService.getRescheduleLogs(1L);
      assertThat(logs).hasSize(1);
      assertThat(logs.get(0).id()).isEqualTo(50L);
      assertThat(logs.get(0).stayId()).isEqualTo(1L);

      when(stayRepository.existsById(999L)).thenReturn(false);
      assertThatThrownBy(() -> stayService.getRescheduleLogs(999L))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  @Nested
  @DisplayName("Problem 3 - Complete Stay & PAW10 Loyalty")
  class CompleteStayTests {

    @Test
    @DisplayName("Completes stay without loyalty code (discount = 0)")
    void completeStay_noLoyaltyCode_zeroDiscount() {
      Stay stay =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
      when(stayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(stay));
      when(stayRepository.save(stay)).thenReturn(stay);

      StayResponse response = stayService.completeStay(1L, null);

      assertThat(response.status()).isEqualTo("COMPLETED");
      assertThat(response.loyaltyCode()).isNull();
      assertThat(response.discount()).isEqualTo(0);
      assertThat(response.finalAmount()).isEqualTo(400_000);
    }

    @Test
    @DisplayName("Applies PAW10 on stay #2 (totalPrice=600k, totalFee=90k -> discount=60k, finalAmount=630k)")
    void completeStay_stay2WithPaw10_calculates60kDiscountAnd630kFinal() {
      Stay bong =
          buildStay(2L, "Bong", "Chi", KennelType.SMALL, LocalDate.of(2026, 12, 22), 3, StayStatus.BOOKED);
      bong.setTotalFee(90_000);
      when(stayRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(bong));
      when(stayRepository.save(bong)).thenReturn(bong);

      StayResponse response = stayService.completeStay(2L, new CompleteStayRequest(" PAW10 "));

      assertThat(response.status()).isEqualTo("COMPLETED");
      assertThat(response.loyaltyCode()).isEqualTo("PAW10");
      assertThat(response.discount()).isEqualTo(60_000);
      assertThat(response.finalAmount()).isEqualTo(630_000);
    }

    @Test
    @DisplayName("Caps PAW10 discount at 100,000 VND for high-value stay (1,500,000 -> discount=100,000)")
    void completeStay_highValueStayWithPaw10_capsDiscountAt100k() {
      Stay highValue =
          buildStay(30L, "Alaska", "Huy", KennelType.LARGE, LocalDate.of(2026, 12, 25), 6, StayStatus.BOOKED);
      // 6 * 250,000 = 1,500,000; 10% = 150,000 -> capped at 100,000
      when(stayRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(highValue));
      when(stayRepository.save(highValue)).thenReturn(highValue);

      StayResponse response = stayService.completeStay(30L, new CompleteStayRequest("PAW10"));

      assertThat(response.totalPrice()).isEqualTo(1_500_000);
      assertThat(response.discount()).isEqualTo(100_000);
      assertThat(response.finalAmount()).isEqualTo(1_400_000);
    }

    @Test
    @DisplayName("Rejects PAW10 for 1-night stay with 400")
    void completeStay_oneNightWithPaw10_throws400() {
      Stay oneNight =
          buildStay(6L, "Su", "Minh", KennelType.SMALL, LocalDate.of(2026, 12, 26), 1, StayStatus.BOOKED);
      when(stayRepository.findByIdForUpdate(6L)).thenReturn(Optional.of(oneNight));

      assertThatThrownBy(() -> stayService.completeStay(6L, new CompleteStayRequest("PAW10")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
      verify(stayRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"VIP99", "paw10", "DISCOUNT50"})
    @DisplayName("Rejects unknown or invalid loyalty codes with 400")
    void completeStay_invalidLoyaltyCode_throws400(String invalidCode) {
      Stay stay =
          buildStay(1L, "Milo", "An", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, StayStatus.BOOKED);
      when(stayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(stay));

      assertThatThrownBy(() -> stayService.completeStay(1L, new CompleteStayRequest(invalidCode)))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.BAD_REQUEST);
      verify(stayRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CANCELLED", "COMPLETED"})
    @DisplayName("Rejects completing CANCELLED or COMPLETED stays with 409")
    void completeStay_wrongStatus_throws409(String statusName) {
      Stay stay =
          buildStay(
              4L,
              "Kiki",
              "Binh",
              KennelType.SMALL,
              LocalDate.of(2026, 12, 28),
              2,
              StayStatus.valueOf(statusName));
      when(stayRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(stay));

      assertThatThrownBy(() -> stayService.completeStay(4L, new CompleteStayRequest(null)))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.CONFLICT);
      verify(stayRepository, never()).save(any());
    }

    @Test
    @DisplayName("Returns 404 when stay does not exist")
    void completeStay_notFound_throws404() {
      when(stayRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> stayService.completeStay(999L, new CompleteStayRequest("PAW10")))
          .isInstanceOf(ApiException.class)
          .extracting(ex -> ((ApiException) ex).getStatus())
          .isEqualTo(HttpStatus.NOT_FOUND);
    }
  }
}
