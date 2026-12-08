package com.neuroalz.service;

import com.neuroalz.dto.ActivityLogResponse;
import com.neuroalz.entity.ActivityLog;
import com.neuroalz.entity.ActivityType;
import com.neuroalz.entity.User;
import com.neuroalz.repository.ActivityLogRepository;
import com.neuroalz.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ActivityLogService {

    @Autowired
    private ActivityLogRepository activityLogRepository;
    
    @Autowired
    private UserRepository userRepository;

    @Transactional
    public boolean logActivity(User patient, ActivityType activityType, String title, String description) {
        if (patient == null || activityType == null) return false;
        
        // Anti-duplicate / debounce check: prevent duplicate activity with same type & title within 5 seconds
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(5);
        if (activityLogRepository.existsByPatientAndActivityTypeAndTitleAndCreatedAtAfter(patient, activityType, title, cutoff)) {
            return false;
        }
        
        ActivityLog log = new ActivityLog();
        log.setPatient(patient);
        log.setActivityType(activityType);
        log.setTitle(title);
        log.setDescription(description);
        
        try {
            activityLogRepository.save(log);
            return true;
        } catch (Exception e) {
            System.err.println("Failed to save activity log: " + e.getMessage());
            return false;
        }
    }
    
    @Transactional
    public boolean logActivityByPatientId(Long patientId, ActivityType activityType, String title, String description) {
        if (patientId == null) return false;
        Optional<User> patientOpt = userRepository.findById(patientId);
        if (patientOpt.isPresent()) {
            return logActivity(patientOpt.get(), activityType, title, description);
        }
        return false;
    }

    public List<ActivityLogResponse> getRecentActivities(Long patientId, int limit) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        
        int safeLimit = Math.min(limit, 50);
        Pageable pageable = PageRequest.of(0, safeLimit);
        
        return activityLogRepository.findByPatientOrderByCreatedAtDesc(patient, pageable)
                .getContent().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public Page<ActivityLogResponse> getPaginatedHistory(Long patientId, int page, int size) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        
        int safeSize = Math.min(size, 50);
        Pageable pageable = PageRequest.of(page, safeSize);
        
        return activityLogRepository.findByPatientOrderByCreatedAtDesc(patient, pageable)
                .map(this::mapToResponse);
    }

    public Page<ActivityLogResponse> getActivitiesInDateRange(Long patientId, LocalDate fromDate, LocalDate toDate, int page, int size) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        
        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("from date cannot be after to date");
        }
        
        LocalDateTime start = fromDate.atStartOfDay();
        LocalDateTime end = toDate.atTime(LocalTime.MAX);
        
        int safeSize = Math.min(size, 50);
        Pageable pageable = PageRequest.of(page, safeSize);
        
        return activityLogRepository.findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(patient, start, end, pageable)
                .map(this::mapToResponse);
    }

    private ActivityLogResponse mapToResponse(ActivityLog log) {
        ActivityLogResponse response = new ActivityLogResponse();
        response.setId(log.getId());
        response.setPatientId(log.getPatient().getId());
        response.setActivityType(log.getActivityType().name());
        response.setTitle(log.getTitle());
        response.setDescription(log.getDescription());
        response.setCreatedAt(log.getCreatedAt());
        return response;
    }
}
