package com.pawcare.dto;

public record CreateStayRequest(
    String petName,
    String ownerName,
    String kennelType,
    String checkInDate,
    Integer nights) {}
