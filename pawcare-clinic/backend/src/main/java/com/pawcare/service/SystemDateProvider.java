package com.pawcare.service;

import com.pawcare.util.StrictDateParser;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SystemDateProvider {
  private final LocalDate today;

  public SystemDateProvider(@Value("${pawcare.today:2026-12-20}") String configuredToday) {
    this.today = StrictDateParser.parse(configuredToday, "pawcare.today");
  }

  public LocalDate getToday() {
    return today;
  }

  public String getTodayText() {
    return today.toString();
  }
}
