package com.pawcare.repository;

import com.pawcare.entity.RescheduleLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RescheduleLogRepository extends JpaRepository<RescheduleLog, Long> {
  List<RescheduleLog> findByStayIdOrderByIdAsc(Long stayId);
}
