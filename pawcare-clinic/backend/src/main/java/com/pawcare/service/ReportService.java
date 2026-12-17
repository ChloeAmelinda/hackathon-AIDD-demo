package com.pawcare.service;

import com.pawcare.dto.CapacitySummaryResponse;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.KennelCapacityResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.StayRepository;
import com.pawcare.util.StrictDateParser;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

  private static final int CAPACITY_PER_KENNEL = StayService.MAX_CAPACITY_PER_KENNEL;

  private final StayRepository stayRepository;

  public ReportService(StayRepository stayRepository) {
    this.stayRepository = stayRepository;
  }

  @Transactional(readOnly = true)
  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate date = StrictDateParser.parse(rawDate, "date");

    int smallUsed =
        (int)
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                date, KennelType.SMALL, StayStatus.BOOKED);
    int largeUsed =
        (int)
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                date, KennelType.LARGE, StayStatus.BOOKED);

    KennelCapacityResponse smallCapacity =
        new KennelCapacityResponse(
            smallUsed, Math.max(0, CAPACITY_PER_KENNEL - smallUsed), CAPACITY_PER_KENNEL);
    KennelCapacityResponse largeCapacity =
        new KennelCapacityResponse(
            largeUsed, Math.max(0, CAPACITY_PER_KENNEL - largeUsed), CAPACITY_PER_KENNEL);
    CapacitySummaryResponse capacity = new CapacitySummaryResponse(smallCapacity, largeCapacity);

    List<Stay> completedStays =
        stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED);

    long completedCount = completedStays.size();
    long totalBasePrice = 0L;
    long totalRescheduleFee = 0L;
    long totalDiscount = 0L;
    long totalFinalAmount = 0L;

    for (Stay stay : completedStays) {
      int basePrice = stay.getTotalPrice() != null ? stay.getTotalPrice() : 0;
      int rescheduleFee = stay.getTotalFee() != null ? stay.getTotalFee() : 0;
      int discount = stay.getDiscount() != null ? stay.getDiscount() : 0;
      int finalAmount =
          stay.getFinalAmount() != null
              ? stay.getFinalAmount()
              : (basePrice + rescheduleFee - discount);

      totalBasePrice += basePrice;
      totalRescheduleFee += rescheduleFee;
      totalDiscount += discount;
      totalFinalAmount += finalAmount;
    }

    return new DailyReportResponse(
        date.toString(),
        capacity,
        completedCount,
        totalBasePrice,
        totalRescheduleFee,
        totalDiscount,
        totalFinalAmount);
  }
}
