package com.neuroalz.controller;

import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.ActivityLogService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/activity")
public class ActivityLogController {

    @Autowired
    private ActivityLogService activityLogService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    private boolean isAuthorized(HttpSession session, Long targetPatientId) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || role == null || targetPatientId == null) {
            return false;
        }

        if ("PATIENT".equals(role)) {
            return userId.equals(targetPatientId);
        } else if ("CAREGIVER".equals(role)) {
            Optional<User> caregiverOpt = userRepository.findById(userId);
            Optional<User> patientOpt = userRepository.findById(targetPatientId);

            if (caregiverOpt.isPresent() && patientOpt.isPresent()) {
                return patientCaregiverRepository.existsByPatientAndCaregiver(patientOpt.get(), caregiverOpt.get());
            }
        }
        return false;
    }

    @GetMapping("/patient/{patientId}")
    public ResponseEntity<?> getRecentActivity(
            @PathVariable Long patientId,
            @RequestParam(defaultValue = "20") int limit,
            HttpSession session) {
        
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        
        try {
            return ResponseEntity.ok(activityLogService.getRecentActivities(patientId, limit));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/patient/{patientId}/history")
    public ResponseEntity<?> getPaginatedHistory(
            @PathVariable Long patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpSession session) {
        
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }

        try {
            return ResponseEntity.ok(activityLogService.getPaginatedHistory(patientId, page, size));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/patient/{patientId}/range")
    public ResponseEntity<?> getActivityRange(
            @PathVariable Long patientId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpSession session) {
        
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }

        try {
            return ResponseEntity.ok(activityLogService.getActivitiesInDateRange(patientId, from, to, page, size));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/log")
    public ResponseEntity<?> logClientActivity(@RequestBody(required = false) Map<String, String> payload, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Only patients can log activities");
        }

        Optional<User> patientOpt = userRepository.findById(userId);
        if (patientOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Patient not found");
        }

        if (payload == null) {
            return ResponseEntity.badRequest().body("Payload is required");
        }

        String typeStr = payload.get("type");
        String title = payload.get("title");
        String description = payload.get("description");

        if (typeStr == null || typeStr.isBlank() || title == null || title.isBlank()) {
            return ResponseEntity.badRequest().body("Type and title are required");
        }

        try {
            com.neuroalz.entity.ActivityType type = com.neuroalz.entity.ActivityType.valueOf(typeStr.trim());
            boolean logged = activityLogService.logActivity(patientOpt.get(), type, title.trim(), description != null ? description.trim() : null);
            if (logged) {
                return ResponseEntity.ok(Map.of("message", "Activity logged successfully", "status", "created"));
            } else {
                return ResponseEntity.ok(Map.of("message", "Duplicate activity suppressed", "status", "duplicate"));
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Invalid activity type");
        }
    }
}
