package com.neuroalz.repository;

import com.neuroalz.entity.Medication;
import com.neuroalz.entity.MedicationLog;
import com.neuroalz.entity.MedicationLogStatus;
import com.neuroalz.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface MedicationLogRepository extends JpaRepository<MedicationLog, Long> {
    List<MedicationLog> findByPatientAndScheduledDateOrderByScheduledTimeAsc(User patient, LocalDate scheduledDate);
    List<MedicationLog> findByMedication(Medication medication);
    Optional<MedicationLog> findByMedicationAndScheduledDateAndScheduledTime(Medication medication, LocalDate scheduledDate, LocalTime scheduledTime);
    List<MedicationLog> findByPatientOrderByScheduledDateDescScheduledTimeDesc(User patient);
    List<MedicationLog> findByPatientAndScheduledDateBetweenOrderByScheduledDateDescScheduledTimeDesc(User patient, LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT m FROM MedicationLog m WHERE m.status = :status AND " +
           "((m.nextReminderAt IS NOT NULL AND m.nextReminderAt < :cutoff) OR " +
           "(m.nextReminderAt IS NULL AND (m.scheduledDate < :cutoffDate OR (m.scheduledDate = :cutoffDate AND m.scheduledTime < :cutoffTime))))")
    List<MedicationLog> findOverdueLogs(@Param("status") MedicationLogStatus status, 
                                        @Param("cutoff") LocalDateTime cutoff,
                                        @Param("cutoffDate") LocalDate cutoffDate,
                                        @Param("cutoffTime") LocalTime cutoffTime);
}
