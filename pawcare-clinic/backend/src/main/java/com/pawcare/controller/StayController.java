package com.pawcare.controller;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleLogResponse;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.service.StayService;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stays")
public class StayController {

  private final StayService stayService;
  private final ReentrantLock capacityMutationLock = new ReentrantLock();

  public StayController(StayService stayService) {
    this.stayService = stayService;
  }

  @GetMapping
  public List<StayResponse> listStays(
      @RequestParam(name = "petName", required = false) String petName,
      @RequestParam(name = "status", required = false) String status) {
    return stayService.listStays(petName, status);
  }

  @PostMapping
  public ResponseEntity<StayResponse> createStay(
      @RequestBody(required = false) CreateStayRequest request) {
    capacityMutationLock.lock();
    try {
      StayResponse created = stayService.createStay(request);
      return ResponseEntity.status(HttpStatus.CREATED).body(created);
    } finally {
      capacityMutationLock.unlock();
    }
  }

  @PostMapping("/{id}/cancel")
  public StayResponse cancelStay(@PathVariable("id") Long id) {
    return stayService.cancelStay(id);
  }

  @PostMapping("/{id}/reschedule")
  public RescheduleResponse rescheduleStay(
      @PathVariable("id") Long id, @RequestBody(required = false) RescheduleRequest request) {
    capacityMutationLock.lock();
    try {
      return stayService.rescheduleStay(id, request);
    } finally {
      capacityMutationLock.unlock();
    }
  }

  @GetMapping("/{id}/reschedule-logs")
  public List<RescheduleLogResponse> getRescheduleLogs(@PathVariable("id") Long id) {
    return stayService.getRescheduleLogs(id);
  }

  @PostMapping("/{id}/complete")
  public StayResponse completeStay(
      @PathVariable("id") Long id, @RequestBody(required = false) CompleteStayRequest request) {
    return stayService.completeStay(id, request);
  }
}
