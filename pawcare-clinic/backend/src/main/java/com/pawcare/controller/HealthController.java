package com.pawcare.controller;

import com.pawcare.service.SystemDateProvider;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {
  private final SystemDateProvider systemDateProvider;

  public HealthController(SystemDateProvider systemDateProvider) {
    this.systemDateProvider = systemDateProvider;
  }

  @GetMapping("/health")
  public Map<String, Object> health() {
    return Map.of("ok", true, "today", systemDateProvider.getTodayText());
  }
}