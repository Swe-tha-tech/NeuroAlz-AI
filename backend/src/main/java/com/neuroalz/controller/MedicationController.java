package com.neuroalz.controller;

import com.neuroalz.dto.MedicationRequest;
import com.neuroalz.dto.MedicationResponse;
import com.neuroalz.entity.Medication;
import com.neuroalz.entity.User;
import com.neuroalz.repository.MedicationRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.MedicationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/medications")
public class MedicationController {

    @Autowired
    private MedicationService medicationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private MedicationRepository medicationRepository;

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

    private Long getPatientIdForMedication(Long medicationId) {
        Optional<Medication> medicationOpt = medicationRepository.findById(medicationId);
        return medicationOpt.map(medication -> medication.getPatient().getId()).orElse(null);
    }

    @GetMapping("/patient/{patientId}")
    public ResponseEntity<?> getPatientMedications(@PathVariable Long patientId, HttpSession session) {
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        return ResponseEntity.ok(medicationService.getPatientMedications(patientId));
    }

    @PostMapping("/patient/{patientId}")
    public ResponseEntity<?> createMedication(@PathVariable Long patientId, @RequestBody MedicationRequest request, HttpSession session) {
        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role) || !isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        try {
            MedicationResponse response = medicationService.createMedication(patientId, request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/{medicationId}")
    public ResponseEntity<?> getMedication(@PathVariable Long medicationId, HttpSession session) {
        Long patientId = getPatientIdForMedication(medicationId);
        if (patientId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Medication not found");
        }
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        try {
            return ResponseEntity.ok(medicationService.getMedication(medicationId, patientId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @PutMapping("/{medicationId}")
    public ResponseEntity<?> updateMedication(@PathVariable Long medicationId, @RequestBody MedicationRequest request, HttpSession session) {
        Long patientId = getPatientIdForMedication(medicationId);
        if (patientId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Medication not found");
        }
        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role) || !isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        try {
            return ResponseEntity.ok(medicationService.updateMedication(medicationId, patientId, request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @DeleteMapping("/{medicationId}")
    public ResponseEntity<?> deleteMedication(@PathVariable Long medicationId, HttpSession session) {
        Long patientId = getPatientIdForMedication(medicationId);
        if (patientId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Medication not found");
        }
        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role) || !isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        try {
            medicationService.deleteMedication(medicationId, patientId);
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{medicationId}/enable")
    public ResponseEntity<?> enableMedication(@PathVariable Long medicationId, HttpSession session) {
        Long patientId = getPatientIdForMedication(medicationId);
        if (patientId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Medication not found");
        }
        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role) || !isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        try {
            return ResponseEntity.ok(medicationService.enableMedication(medicationId, patientId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{medicationId}/disable")
    public ResponseEntity<?> disableMedication(@PathVariable Long medicationId, HttpSession session) {
        Long patientId = getPatientIdForMedication(medicationId);
        if (patientId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Medication not found");
        }
        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role) || !isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }
        try {
            return ResponseEntity.ok(medicationService.disableMedication(medicationId, patientId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
