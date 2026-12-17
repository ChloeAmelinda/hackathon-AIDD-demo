package com.pawcare.repository;

import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StayRepository extends JpaRepository<Stay, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT s FROM Stay s WHERE s.id = :id")
  Optional<Stay> findByIdForUpdate(@Param("id") Long id);

  @Query(
      "SELECT s FROM Stay s "
          + "WHERE (:petName IS NULL OR LOWER(s.petName) LIKE LOWER(CONCAT('%', :petName, '%')) ESCAPE '!') "
          + "AND (:status IS NULL OR s.status = :status) "
          + "ORDER BY s.id ASC")
  List<Stay> searchStays(@Param("petName") String petName, @Param("status") StayStatus status);

  long countByCheckInDateAndKennelTypeAndStatus(
      LocalDate checkInDate, KennelType kennelType, StayStatus status);

  List<Stay> findByCheckInDateAndStatus(LocalDate checkInDate, StayStatus status);
}
