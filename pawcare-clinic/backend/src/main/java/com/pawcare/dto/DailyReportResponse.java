package com.pawcare.dto;

public record DailyReportResponse(
    String date,
    CapacitySummaryResponse capacity,
    long completedCount,
    long totalBasePrice,
    long totalRescheduleFee,
    long totalDiscount,
    long totalFinalAmount) {}
