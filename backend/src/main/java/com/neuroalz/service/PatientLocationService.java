package com.neuroalz.service;

import com.neuroalz.dto.PatientLocationRequest;
import com.neuroalz.dto.PatientLocationResponse;
import com.neuroalz.entity.PatientLocation;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientLocationRepository;
import com.neuroalz.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class PatientLocationService {

    @Autowired
    private PatientLocationRepository patientLocationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SafetyZoneService safetyZoneService;

    public PatientLocationResponse updateLocation(Long patientId, PatientLocationRequest request) {
        if (request.getLatitude() == null || request.getLatitude() < -90 || request.getLatitude() > 90) {
            throw new IllegalArgumentException("Latitude must be between -90 and 90.");
        }
        if (request.getLongitude() == null || request.getLongitude() < -180 || request.getLongitude() > 180) {
            throw new IllegalArgumentException("Longitude must be between -180 and 180.");
        }

        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found."));

        if (!"PATIENT".equals(patient.getRole())) {
            throw new IllegalArgumentException("User is not a patient.");
        }

        PatientLocation location = patientLocationRepository.findTopByPatientOrderByUpdatedAtDesc(patient)
                .orElse(new PatientLocation());

        location.setPatient(patient);
        location.setLatitude(request.getLatitude());
        location.setLongitude(request.getLongitude());
        // updatedAt is set by @PreUpdate/@PrePersist, but we can also set it explicitly just in case
        location.setUpdatedAt(LocalDateTime.now());

        PatientLocation saved = patientLocationRepository.save(location);
        
        // Stage 4: Trigger safety status check and alert transitions
        safetyZoneService.checkAndApplySafetyStatus(patient);
        
        return mapToResponse(saved);
    }

    public PatientLocationResponse getLocation(Long patientId) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found."));

        return patientLocationRepository.findTopByPatientOrderByUpdatedAtDesc(patient)
                .map(this::mapToResponse)
                .orElse(null);
    }

    private PatientLocationResponse mapToResponse(PatientLocation location) {
        return new PatientLocationResponse(
                location.getPatient().getId(),
                location.getLatitude(),
                location.getLongitude(),
                location.getUpdatedAt()
        );
    }
}
