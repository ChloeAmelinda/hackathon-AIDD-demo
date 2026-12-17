package com.pawcare.dto;

import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;

public record StayResponse(
    Long id,
    String petName,
    String ownerName,
    String kennelType,
    String checkInDate,
    Integer nights,
    Integer totalPrice,
    String status,
    Integer rescheduleCount,
    Integer totalFee,
    String loyaltyCode,
    Integer discount,
    Integer finalAmount) {

  public static StayResponse from(Stay stay) {
    int rescheduleCount = stay.getRescheduleCount() != null ? stay.getRescheduleCount() : 0;
    int totalFee = stay.getTotalFee() != null ? stay.getTotalFee() : 0;
    int discount = stay.getDiscount() != null ? stay.getDiscount() : 0;
    Integer finalAmount = stay.getFinalAmount();
    if (stay.getStatus() == StayStatus.COMPLETED && finalAmount == null) {
      int totalPrice = stay.getTotalPrice() != null ? stay.getTotalPrice() : 0;
      finalAmount = totalPrice + totalFee - discount;
    }

    return new StayResponse(
        stay.getId(),
        stay.getPetName(),
        stay.getOwnerName(),
        stay.getKennelType().name(),
        stay.getCheckInDate().toString(),
        stay.getNights(),
        stay.getTotalPrice(),
        stay.getStatus().name(),
        rescheduleCount,
        totalFee,
        stay.getLoyaltyCode(),
        discount,
        finalAmount);
  }
}
