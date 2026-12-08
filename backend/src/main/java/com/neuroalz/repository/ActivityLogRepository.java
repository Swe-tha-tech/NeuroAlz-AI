package com.neuroalz.repository;

import com.neuroalz.entity.ActivityLog;
import com.neuroalz.entity.ActivityType;
import com.neuroalz.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    
    // Find recent activities
    List<ActivityLog> findTop50ByPatientOrderByCreatedAtDesc(User patient);
    
    // Find single latest activity
    Optional<ActivityLog> findFirstByPatientOrderByCreatedAtDesc(User patient);
    
    // Find with custom limit (by using Pageable in service)
    Page<ActivityLog> findByPatientOrderByCreatedAtDesc(User patient, Pageable pageable);
    
    // Find within date range
    Page<ActivityLog> findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(
            User patient, LocalDateTime start, LocalDateTime end, Pageable pageable);

    List<ActivityLog> findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(
            User patient, LocalDateTime start, LocalDateTime end);

    // Duplicate prevention query
    boolean existsByPatientAndActivityTypeAndTitleAndCreatedAtAfter(
            User patient, ActivityType activityType, String title, LocalDateTime cutoff);
}
