package com.pawcare.dto;

import com.pawcare.entity.RescheduleLog;

public record RescheduleLogResponse(
    Long id,
    Long stayId,
    String oldDate,
    String newDate,
    Integer daysBefore,
    Integer fee,
    String rescheduledAt) {

  public static RescheduleLogResponse from(RescheduleLog log) {
    return new RescheduleLogResponse(
        log.getId(),
        log.getStay().getId(),
        log.getOldDate().toString(),
        log.getNewDate().toString(),
        log.getDaysBefore(),
        log.getFee(),
        log.getRescheduledAt().toString());
  }
}
