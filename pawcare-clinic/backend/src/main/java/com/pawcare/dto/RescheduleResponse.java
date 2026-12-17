package com.pawcare.dto;

import java.util.List;

public record RescheduleResponse(
    StayResponse stay, Integer fee, List<RescheduleLogResponse> history) {}
