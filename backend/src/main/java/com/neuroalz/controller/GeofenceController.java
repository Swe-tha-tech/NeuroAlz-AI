package com.neuroalz.controller;

import com.neuroalz.dto.GeofenceRequest;
import com.neuroalz.dto.GeofenceResponse;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.GeofenceService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/geofence")
public class GeofenceController {

    @Autowired
    private GeofenceService geofenceService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    private boolean isAuthorized(HttpSession session, Long patientId) {
        Long sessionUserId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (sessionUserId == null) return false;

        if ("PATIENT".equals(role)) {
            return sessionUserId.equals(patientId);
        } else if ("CAREGIVER".equals(role)) {
            User patient = userRepository.findById(patientId).orElse(null);
            User caregiver = userRepository.findById(sessionUserId).orElse(null);
            
            if (patient == null || caregiver == null) return false;
            
            return patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver);
        }

        return false;
    }

    @GetMapping("/patient/{patientId}")
    public ResponseEntity<?> getGeofence(@PathVariable Long patientId, HttpSession session) {
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }

        try {
            GeofenceResponse response = geofenceService.getGeofence(patientId);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @PostMapping("/patient/{patientId}")
    public ResponseEntity<?> createGeofence(@PathVariable Long patientId, @RequestBody GeofenceRequest request, HttpSession session) {
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }

        // Only caregiver should configure geofence, but prompt didn't explicitly forbid patient from POST, 
        // however generally a caregiver configures it. I'll allow both as long as they are authorized.
        // If strictly caregiver only, we can check here. Prompt says "caregiver to configure... patient only retrieve".
        // Let's restrict write actions to CAREGIVER.
        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role)) {
             return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Only caregivers can configure geofence");
        }

        try {
            GeofenceResponse response = geofenceService.createOrUpdateGeofence(patientId, request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PutMapping("/patient/{patientId}")
    public ResponseEntity<?> updateGeofence(@PathVariable Long patientId, @RequestBody GeofenceRequest request, HttpSession session) {
        // PUT and POST can do the same here as createOrUpdate handles both
        return createGeofence(patientId, request, session);
    }

    @PostMapping("/patient/{patientId}/enable")
    public ResponseEntity<?> enableGeofence(@PathVariable Long patientId, HttpSession session) {
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }

        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role)) {
             return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Only caregivers can configure geofence");
        }

        try {
            GeofenceResponse response = geofenceService.setGeofenceStatus(patientId, true);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @PostMapping("/patient/{patientId}/disable")
    public ResponseEntity<?> disableGeofence(@PathVariable Long patientId, HttpSession session) {
        if (!isAuthorized(session, patientId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access");
        }

        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role)) {
             return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Only caregivers can configure geofence");
        }

        try {
            GeofenceResponse response = geofenceService.setGeofenceStatus(patientId, false);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}
