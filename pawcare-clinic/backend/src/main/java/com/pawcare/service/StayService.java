package com.pawcare.service;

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
import com.pawcare.util.StrictDateParser;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StayService {

  public static final int MAX_CAPACITY_PER_KENNEL = 4;
  private static final int MAX_RESCHEDULES = 2;
  private static final int MIN_NIGHTS = 1;
  private static final int MAX_NIGHTS = 30;
  private static final int MAX_NAME_LENGTH = 100;
  private static final String VALID_LOYALTY_CODE = "PAW10";
  private static final int LOYALTY_MIN_NIGHTS = 2;
  private static final int LOYALTY_MAX_DISCOUNT = 100_000;

  private final StayRepository stayRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final SystemDateProvider systemDateProvider;

  public StayService(
      StayRepository stayRepository,
      RescheduleLogRepository rescheduleLogRepository,
      SystemDateProvider systemDateProvider) {
    this.stayRepository = stayRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.systemDateProvider = systemDateProvider;
  }

  @Transactional(readOnly = true)
  public List<StayResponse> listStays(String rawPetName, String rawStatus) {
    String normalizedPetName = normalizeOptionalString(rawPetName);
    String escapedPetName = normalizedPetName != null ? escapeLikePattern(normalizedPetName) : null;
    StayStatus status = parseOptionalStatus(rawStatus);
    return stayRepository.searchStays(escapedPetName, status).stream()
        .map(StayResponse::from)
        .toList();
  }

  private String escapeLikePattern(String input) {
    return input.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }

  @Transactional
  public StayResponse createStay(CreateStayRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }

    String petName = validateRequiredName(request.petName(), "petName");
    String ownerName = validateRequiredName(request.ownerName(), "ownerName");
    KennelType kennelType = parseKennelType(request.kennelType());
    LocalDate checkInDate = StrictDateParser.parse(request.checkInDate(), "checkInDate");
    LocalDate today = systemDateProvider.getToday();
    if (checkInDate.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "checkInDate cannot be earlier than " + today);
    }

    Integer nights = request.nights();
    if (nights == null || nights < MIN_NIGHTS || nights > MAX_NIGHTS) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and 30");
    }

    long usedCapacity =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            checkInDate, kennelType, StayStatus.BOOKED);
    if (usedCapacity >= MAX_CAPACITY_PER_KENNEL) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          kennelType.name() + " kennel capacity is full for " + checkInDate);
    }

    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(nights);
    stay.setTotalPrice(kennelType.getPricePerNight() * nights);
    stay.setStatus(StayStatus.BOOKED);
    stay.setRescheduleCount(0);
    stay.setTotalFee(0);
    stay.setLoyaltyCode(null);
    stay.setDiscount(0);
    stay.setFinalAmount(null);

    Stay saved = stayRepository.save(stay);
    return StayResponse.from(saved);
  }

  @Transactional
  public StayResponse cancelStay(Long id) {
    Stay stay =
        stayRepository
            .findByIdForUpdate(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + id));

    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled");
    }

    stay.setStatus(StayStatus.CANCELLED);
    Stay saved = stayRepository.save(stay);
    return StayResponse.from(saved);
  }

  @Transactional
  public RescheduleResponse rescheduleStay(Long id, RescheduleRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }

    LocalDate newDate = StrictDateParser.parse(request.newDate(), "newDate");
    LocalDate today = systemDateProvider.getToday();
    if (newDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate cannot be earlier than " + today);
    }

    Stay stay =
        stayRepository
            .findByIdForUpdate(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + id));

    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be rescheduled");
    }

    long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());
    if (daysBefore < 0) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Cannot reschedule a stay whose check-in date has already passed");
    }

    int currentRescheduleCount =
        stay.getRescheduleCount() != null ? stay.getRescheduleCount() : 0;
    if (currentRescheduleCount >= MAX_RESCHEDULES) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Stay has reached the maximum of 2 reschedules");
    }

    if (newDate.equals(stay.getCheckInDate())) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newDate must be different from current checkInDate");
    }

    long targetUsed =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            newDate, stay.getKennelType(), StayStatus.BOOKED);
    if (targetUsed >= MAX_CAPACITY_PER_KENNEL) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          stay.getKennelType().name() + " kennel capacity is full for " + newDate);
    }

    int fee = calculateRescheduleFee(daysBefore, stay.getTotalPrice());
    LocalDate oldDate = stay.getCheckInDate();
    int currentTotalFee = stay.getTotalFee() != null ? stay.getTotalFee() : 0;

    stay.setCheckInDate(newDate);
    stay.setRescheduleCount(currentRescheduleCount + 1);
    stay.setTotalFee(currentTotalFee + fee);
    Stay savedStay = stayRepository.save(stay);

    RescheduleLog log =
        new RescheduleLog(savedStay, oldDate, newDate, (int) daysBefore, fee, today);
    rescheduleLogRepository.saveAndFlush(log);

    List<RescheduleLogResponse> history =
        rescheduleLogRepository.findByStayIdOrderByIdAsc(id).stream()
            .map(RescheduleLogResponse::from)
            .toList();

    return new RescheduleResponse(StayResponse.from(savedStay), fee, history);
  }

  @Transactional(readOnly = true)
  public List<RescheduleLogResponse> getRescheduleLogs(Long id) {
    if (!stayRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + id);
    }
    return rescheduleLogRepository.findByStayIdOrderByIdAsc(id).stream()
        .map(RescheduleLogResponse::from)
        .toList();
  }

  @Transactional
  public StayResponse completeStay(Long id, CompleteStayRequest request) {
    Stay stay =
        stayRepository
            .findByIdForUpdate(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + id));

    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be completed");
    }

    String appliedCode = null;
    int discount = 0;
    if (request != null
        && request.loyaltyCode() != null
        && !request.loyaltyCode().trim().isEmpty()) {
      String trimmedCode = request.loyaltyCode().trim();
      if (!VALID_LOYALTY_CODE.equals(trimmedCode)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid loyaltyCode");
      }
      if (stay.getNights() < LOYALTY_MIN_NIGHTS) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST, "Loyalty code PAW10 requires at least 2 nights");
      }
      appliedCode = VALID_LOYALTY_CODE;
      discount = Math.min(LOYALTY_MAX_DISCOUNT, (int) Math.round(stay.getTotalPrice() * 0.10));
    }

    int currentTotalFee = stay.getTotalFee() != null ? stay.getTotalFee() : 0;
    int finalAmount = stay.getTotalPrice() + currentTotalFee - discount;

    stay.setStatus(StayStatus.COMPLETED);
    stay.setLoyaltyCode(appliedCode);
    stay.setDiscount(discount);
    stay.setFinalAmount(finalAmount);

    Stay saved = stayRepository.save(stay);
    return StayResponse.from(saved);
  }

  private int calculateRescheduleFee(long daysBefore, int totalPrice) {
    if (daysBefore >= 3) {
      return 0;
    }
    if (daysBefore >= 1) {
      return (int) Math.round(totalPrice * 0.15);
    }
    return (int) Math.round(totalPrice * 0.30);
  }

  private String normalizeOptionalString(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private StayStatus parseOptionalStatus(String rawStatus) {
    String trimmed = normalizeOptionalString(rawStatus);
    if (trimmed == null) {
      return null;
    }
    try {
      return StayStatus.valueOf(trimmed);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Invalid status: must be BOOKED, CANCELLED, or COMPLETED");
    }
  }

  private String validateRequiredName(String rawValue, String fieldName) {
    if (rawValue == null || rawValue.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required");
    }
    String trimmed = rawValue.trim();
    if (trimmed.length() > MAX_NAME_LENGTH) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, fieldName + " must not exceed " + MAX_NAME_LENGTH + " characters");
    }
    return trimmed;
  }

  private KennelType parseKennelType(String rawKennelType) {
    if (rawKennelType == null || rawKennelType.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "kennelType is required (SMALL or LARGE)");
    }
    String trimmed = rawKennelType.trim();
    if ("SMALL".equals(trimmed)) {
      return KennelType.SMALL;
    }
    if ("LARGE".equals(trimmed)) {
      return KennelType.LARGE;
    }
    throw new ApiException(HttpStatus.BAD_REQUEST, "kennelType must be SMALL or LARGE");
  }
}
