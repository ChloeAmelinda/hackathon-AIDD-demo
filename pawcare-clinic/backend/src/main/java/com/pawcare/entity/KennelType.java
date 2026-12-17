package com.pawcare.entity;

public enum KennelType {
  SMALL(200_000),
  LARGE(250_000);

  private final int pricePerNight;

  KennelType(int pricePerNight) {
    this.pricePerNight = pricePerNight;
  }

  public int getPricePerNight() {
    return pricePerNight;
  }
}
