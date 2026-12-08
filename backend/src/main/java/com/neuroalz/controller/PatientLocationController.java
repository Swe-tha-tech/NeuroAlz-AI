package com.neuroalz.controller;

import com.neuroalz.dto.PatientLocationRequest;
import com.neuroalz.dto.PatientLocationResponse;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.PatientLocationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/location/patient")
public class PatientLocationController {

    @Autowired
    private PatientLocationService patientLocationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @GetMapping("/{patientId}")
    public ResponseEntity<?> getLocation(@PathVariable Long patientId, HttpSession session) {
        Long sessionUserId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (sessionUserId == null || role == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not authenticated");
        }

        if ("PATIENT".equals(role)) {
            if (!sessionUserId.equals(patientId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Patients can only access their own location");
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

        try {
            PatientLocationResponse response = patientLocationService.getLocation(patientId);
            if (response == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{patientId}")
    public ResponseEntity<?> updateLocation(@PathVariable Long patientId, @RequestBody PatientLocationRequest request, HttpSession session) {
        Long sessionUserId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (sessionUserId == null || role == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not authenticated");
        }

        if (!"PATIENT".equals(role) || !sessionUserId.equals(patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Only the patient can update their own location");
        }

        try {
            PatientLocationResponse response = patientLocationService.updateLocation(patientId, request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("An error occurred");
        }
    }
}
