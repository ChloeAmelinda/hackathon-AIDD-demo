package com.pawcare.dto;

public record CapacitySummaryResponse(
    KennelCapacityResponse small, KennelCapacityResponse large) {}
