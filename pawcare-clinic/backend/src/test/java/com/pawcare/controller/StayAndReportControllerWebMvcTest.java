package com.pawcare.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pawcare.config.JacksonConfig;
import com.pawcare.dto.CapacitySummaryResponse;
import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.KennelCapacityResponse;
import com.pawcare.dto.RescheduleLogResponse;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.exception.ApiException;
import com.pawcare.exception.GlobalExceptionHandler;
import com.pawcare.service.ReportService;
import com.pawcare.service.StayService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {StayController.class, ReportController.class})
@Import({JacksonConfig.class, GlobalExceptionHandler.class})
class StayAndReportControllerWebMvcTest {

  @Autowired private MockMvc mockMvc;

  @MockBean private StayService stayService;
  @MockBean private ReportService reportService;

  private StayResponse sampleStay(Long id, String status, Integer totalFee, Integer discount, Integer finalAmount) {
    return new StayResponse(
        id,
        "Bong",
        "Chi",
        "SMALL",
        "2026-12-22",
        3,
        600_000,
        status,
        totalFee > 0 ? 1 : 0,
        totalFee,
        discount > 0 ? "PAW10" : null,
        discount,
        finalAmount);
  }

  @Test
  @DisplayName("GET /api/stays returns 200 and forwards petName & status query params")
  void listStays_returns200() throws Exception {
    StayResponse milo =
        new StayResponse(1L, "Milo", "An", "SMALL", "2026-12-25", 2, 400_000, "BOOKED", 0, 0, null, 0, null);
    when(stayService.listStays(" milo ", "BOOKED")).thenReturn(List.of(milo));

    mockMvc
        .perform(get("/api/stays").param("petName", " milo ").param("status", "BOOKED"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1))
        .andExpect(jsonPath("$[0].petName").value("Milo"))
        .andExpect(jsonPath("$[0].status").value("BOOKED"));
  }

  @Test
  @DisplayName("GET /api/stays with invalid status returns 400 with {error}")
  void listStays_invalidStatus_returns400() throws Exception {
    when(stayService.listStays(isNull(), eq("INVALID")))
        .thenThrow(
            new ApiException(
                HttpStatus.BAD_REQUEST, "Invalid status: must be BOOKED, CANCELLED, or COMPLETED"));

    mockMvc
        .perform(get("/api/stays").param("status", "INVALID"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid status: must be BOOKED, CANCELLED, or COMPLETED"));
  }

  @Test
  @DisplayName("POST /api/stays with valid body returns 201")
  void createStay_valid_returns201() throws Exception {
    StayResponse created = sampleStay(10L, "BOOKED", 0, 0, null);
    when(stayService.createStay(any(CreateStayRequest.class))).thenReturn(created);

    String payload =
        """
        {
          "petName": "Bong",
          "ownerName": "Chi",
          "kennelType": "SMALL",
          "checkInDate": "2026-12-22",
          "nights": 3
        }
        """;

    mockMvc
        .perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(payload))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(10))
        .andExpect(jsonPath("$.totalPrice").value(600000));
  }

  @Test
  @DisplayName("POST /api/stays with float nights (2.5) is rejected by JacksonConfig with 400 and {error}")
  void createStay_floatNights_returns400() throws Exception {
    String payload =
        """
        {
          "petName": "Milo",
          "ownerName": "An",
          "kennelType": "SMALL",
          "checkInDate": "2026-12-25",
          "nights": 2.5
        }
        """;

    mockMvc
        .perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid request body or field type"));

    verifyNoInteractions(stayService);
  }

  @Test
  @DisplayName("POST /api/stays when kennel capacity is full returns 409 with {error}")
  void createStay_capacityFull_returns409() throws Exception {
    when(stayService.createStay(any(CreateStayRequest.class)))
        .thenThrow(
            new ApiException(HttpStatus.CONFLICT, "SMALL kennel capacity is full for 2026-12-26"));

    String payload =
        """
        {
          "petName": "Poodle",
          "ownerName": "Trang",
          "kennelType": "SMALL",
          "checkInDate": "2026-12-26",
          "nights": 1
        }
        """;

    mockMvc
        .perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("SMALL kennel capacity is full for 2026-12-26"));
  }

  @Test
  @DisplayName("POST /api/stays/{id}/cancel returns 200, 404, 409, and 400 on invalid path variable")
  void cancelStay_statusCodesAndErrorFormat() throws Exception {
    StayResponse cancelled = sampleStay(1L, "CANCELLED", 0, 0, null);
    when(stayService.cancelStay(1L)).thenReturn(cancelled);
    when(stayService.cancelStay(999L))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Stay not found: 999"));
    when(stayService.cancelStay(4L))
        .thenThrow(new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled"));

    mockMvc
        .perform(post("/api/stays/1/cancel"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"));

    mockMvc
        .perform(post("/api/stays/999/cancel"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Stay not found: 999"));

    mockMvc
        .perform(post("/api/stays/4/cancel"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Only BOOKED stays can be cancelled"));

    mockMvc
        .perform(post("/api/stays/abc/cancel"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid value for parameter: id"));
  }

  @Test
  @DisplayName("POST /api/stays/{id}/reschedule returns 200 with {stay, fee, history} and 409 on conflict")
  void rescheduleStay_returns200And409() throws Exception {
    StayResponse updated = sampleStay(2L, "BOOKED", 90_000, 0, null);
    RescheduleLogResponse log =
        new RescheduleLogResponse(1L, 2L, "2026-12-22", "2026-12-27", 2, 90_000, "2026-12-20");
    when(stayService.rescheduleStay(eq(2L), any(RescheduleRequest.class)))
        .thenReturn(new RescheduleResponse(updated, 90_000, List.of(log)));

    mockMvc
        .perform(
            post("/api/stays/2/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-27\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee").value(90000))
        .andExpect(jsonPath("$.stay.id").value(2))
        .andExpect(jsonPath("$.history[0].daysBefore").value(2))
        .andExpect(jsonPath("$.history[0].fee").value(90000));

    when(stayService.rescheduleStay(eq(3L), any(RescheduleRequest.class)))
        .thenThrow(
            new ApiException(HttpStatus.CONFLICT, "Stay has reached the maximum of 2 reschedules"));

    mockMvc
        .perform(
            post("/api/stays/3/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-29\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Stay has reached the maximum of 2 reschedules"));
  }

  @Test
  @DisplayName("GET /api/stays/{id}/reschedule-logs returns 200 and 404")
  void getRescheduleLogs_returns200And404() throws Exception {
    RescheduleLogResponse log =
        new RescheduleLogResponse(1L, 2L, "2026-12-22", "2026-12-27", 2, 90_000, "2026-12-20");
    when(stayService.getRescheduleLogs(2L)).thenReturn(List.of(log));
    when(stayService.getRescheduleLogs(999L))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Stay not found: 999"));

    mockMvc
        .perform(get("/api/stays/2/reschedule-logs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].stayId").value(2))
        .andExpect(jsonPath("$[0].fee").value(90000));

    mockMvc
        .perform(get("/api/stays/999/reschedule-logs"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Stay not found: 999"));
  }

  @Test
  @DisplayName("POST /api/stays/{id}/complete works with and without body, and returns 400 on bad code")
  void completeStay_returns200And400() throws Exception {
    StayResponse completedWithCode = sampleStay(2L, "COMPLETED", 90_000, 60_000, 630_000);
    StayResponse completedNoCode = sampleStay(1L, "COMPLETED", 0, 0, 400_000);
    when(stayService.completeStay(eq(2L), any(CompleteStayRequest.class)))
        .thenReturn(completedWithCode);
    when(stayService.completeStay(eq(1L), isNull())).thenReturn(completedNoCode);
    when(stayService.completeStay(eq(6L), any(CompleteStayRequest.class)))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Invalid loyaltyCode: VIP99"));

    mockMvc
        .perform(
            post("/api/stays/2/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loyaltyCode\":\"PAW10\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.discount").value(60000))
        .andExpect(jsonPath("$.finalAmount").value(630000));

    mockMvc
        .perform(post("/api/stays/1/complete"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.discount").value(0));

    mockMvc
        .perform(
            post("/api/stays/6/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loyaltyCode\":\"VIP99\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid loyaltyCode: VIP99"));

    verify(stayService).completeStay(eq(1L), isNull());
  }

  @Test
  @DisplayName("GET /api/reports/daily returns 200 on valid date and 400 on missing/invalid date")
  void dailyReport_returns200And400() throws Exception {
    DailyReportResponse report =
        new DailyReportResponse(
            "2026-12-26",
            new CapacitySummaryResponse(
                new KennelCapacityResponse(4, 0, 4), new KennelCapacityResponse(0, 4, 4)),
            0L,
            0L,
            0L,
            0L,
            0L);
    when(reportService.getDailyReport("2026-12-26")).thenReturn(report);
    when(reportService.getDailyReport(isNull()))
        .thenThrow(
            new ApiException(
                HttpStatus.BAD_REQUEST, "date is required and must use YYYY-MM-DD format"));

    mockMvc
        .perform(get("/api/reports/daily").param("date", "2026-12-26"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.date").value("2026-12-26"))
        .andExpect(jsonPath("$.capacity.small.used").value(4))
        .andExpect(jsonPath("$.capacity.small.available").value(0))
        .andExpect(jsonPath("$.capacity.large.available").value(4))
        .andExpect(jsonPath("$.completedCount").value(0))
        .andExpect(jsonPath("$.totalFinalAmount").value(0));

    mockMvc
        .perform(get("/api/reports/daily"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("date is required and must use YYYY-MM-DD format"));
  }
}
