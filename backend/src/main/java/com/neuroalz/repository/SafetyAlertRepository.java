package com.neuroalz.repository;

import com.neuroalz.entity.SafetyAlert;
import com.neuroalz.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SafetyAlertRepository extends JpaRepository<SafetyAlert, Long> {
    Optional<SafetyAlert> findTopByPatientAndActiveTrueOrderByCreatedAtDesc(User patient);
    List<SafetyAlert> findByPatientOrderByCreatedAtDesc(User patient);
    List<SafetyAlert> findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(User patient, LocalDateTime start, LocalDateTime end);
    List<SafetyAlert> findByPatientAndActiveTrue(User patient);
    List<SafetyAlert> findByPatientInOrderByCreatedAtDesc(List<User> patients);
}
