package com.neuroalz.controller;

import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.MedicationReminderService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/medication-logs")
public class MedicationLogController {

    @Autowired
    private MedicationReminderService medicationReminderService;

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
    
    private Long getUserId(HttpSession session) {
        return (Long) session.getAttribute("userId");
    }

    @GetMapping("/patient/{patientId}/today")
    public ResponseEntity<?> getTodayLogs(@PathVariable Long patientId, HttpSession session) {
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        return ResponseEntity.ok(medicationReminderService.getTodayLogsForPatient(patientId));
    }

    @GetMapping("/patient/{patientId}")
    public ResponseEntity<?> getLogHistory(@PathVariable Long patientId, HttpSession session) {
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        return ResponseEntity.ok(medicationReminderService.getPatientLogHistory(patientId));
    }

    @PostMapping("/{logId}/taken")
    public ResponseEntity<?> markTaken(@PathVariable Long logId, HttpSession session) {
        String role = (String) session.getAttribute("role");
        Long userId = getUserId(session);
        if (!"PATIENT".equals(role) || userId == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Only patients can log medications");
        }
        try {
            return ResponseEntity.ok(medicationReminderService.markTaken(logId, userId));
        } catch (IllegalArgumentException e) {
            if (e.getMessage().contains("Unauthorized")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
            }
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{logId}/skipped")
    public ResponseEntity<?> markSkipped(@PathVariable Long logId, HttpSession session) {
        String role = (String) session.getAttribute("role");
        Long userId = getUserId(session);
        if (!"PATIENT".equals(role) || userId == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Only patients can log medications");
        }
        try {
            return ResponseEntity.ok(medicationReminderService.markSkipped(logId, userId));
        } catch (IllegalArgumentException e) {
            if (e.getMessage().contains("Unauthorized")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
            }
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
