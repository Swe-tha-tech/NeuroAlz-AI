package com.neuroalz.controller;

import com.neuroalz.dto.SafetyAlertResponse;
import com.neuroalz.dto.SafetyStatusResponse;
import com.neuroalz.entity.SafetyAlert;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.SafetyAlertRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.SafetyZoneService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/geofence")
public class SafetyStatusController {

    @Autowired
    private SafetyZoneService safetyZoneService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private SafetyAlertRepository safetyAlertRepository;

    @GetMapping("/status/{patientId}")
    public ResponseEntity<?> getSafetyStatus(@PathVariable Long patientId, HttpSession session) {
        Long sessionUserId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (sessionUserId == null || role == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not authenticated");
        }

        if ("PATIENT".equals(role)) {
            if (!sessionUserId.equals(patientId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Patients can only access their own status");
            }
        } else if ("CAREGIVER".equals(role)) {
            User patient = userRepository.findById(patientId).orElse(null);
            User caregiver = userRepository.findById(sessionUserId).orElse(null);

            if (patient == null || caregiver == null || !patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Caregiver is not linked to this patient");
            }
        } else {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized role");
        }

        User patient = userRepository.findById(patientId).orElse(null);
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Patient not found");
        }

        SafetyStatusResponse response = safetyZoneService.checkAndApplySafetyStatus(patient);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/alerts/{patientId}")
    public ResponseEntity<?> getSafetyAlerts(@PathVariable Long patientId, HttpSession session) {
        Long sessionUserId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (sessionUserId == null || role == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not authenticated");
        }

        // Caregiver ONLY for alerts
        if (!"CAREGIVER".equals(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Only caregivers can access alerts");
        }

        User patient = userRepository.findById(patientId).orElse(null);
        User caregiver = userRepository.findById(sessionUserId).orElse(null);

        if (patient == null || caregiver == null || !patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Caregiver is not linked to this patient");
        }

        List<SafetyAlert> alerts = safetyAlertRepository.findByPatientOrderByCreatedAtDesc(patient);
        List<SafetyAlertResponse> response = alerts.stream().map(this::mapAlertToResponse).collect(Collectors.toList());
        
        return ResponseEntity.ok(response);
    }

    private SafetyAlertResponse mapAlertToResponse(SafetyAlert alert) {
        return new SafetyAlertResponse(
                alert.getId(),
                alert.getPatient().getId(),
                alert.getStatus(),
                alert.getDistanceMeters(),
                alert.getRadiusMeters(),
                alert.getCreatedAt(),
                alert.getResolvedAt(),
                alert.isActive()
        );
    }
}
