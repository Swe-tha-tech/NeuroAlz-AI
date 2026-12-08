package com.neuroalz.service;

import com.neuroalz.dto.GeofenceRequest;
import com.neuroalz.dto.GeofenceResponse;
import com.neuroalz.entity.Geofence;
import com.neuroalz.entity.User;
import com.neuroalz.repository.GeofenceRepository;
import com.neuroalz.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class GeofenceService {

    @Autowired
    private GeofenceRepository geofenceRepository;

    @Autowired
    private UserRepository userRepository;

    public GeofenceResponse getGeofence(Long patientId) {
        Geofence geofence = geofenceRepository.findByPatientId(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Geofence not found for patient ID " + patientId));
        return new GeofenceResponse(geofence);
    }

    public GeofenceResponse createOrUpdateGeofence(Long patientId, GeofenceRequest request) {
        validateCoordinates(request.getLatitude(), request.getLongitude(), request.getRadiusMeters());

        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));

        Optional<Geofence> existingOpt = geofenceRepository.findByPatientId(patientId);
        Geofence geofence;

        if (existingOpt.isPresent()) {
            geofence = existingOpt.get();
        } else {
            geofence = new Geofence();
            geofence.setPatient(patient);
            geofence.setEnabled(true);
        }

        geofence.setLatitude(request.getLatitude());
        geofence.setLongitude(request.getLongitude());
        geofence.setRadiusMeters(request.getRadiusMeters());

        Geofence saved = geofenceRepository.save(geofence);
        return new GeofenceResponse(saved);
    }

    public GeofenceResponse setGeofenceStatus(Long patientId, boolean enabled) {
        Geofence geofence = geofenceRepository.findByPatientId(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Geofence not found for patient ID " + patientId));
        
        geofence.setEnabled(enabled);
        Geofence saved = geofenceRepository.save(geofence);
        return new GeofenceResponse(saved);
    }

    private void validateCoordinates(Double latitude, Double longitude, Double radiusMeters) {
        if (latitude == null || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Invalid latitude. Must be between -90 and 90.");
        }
        if (longitude == null || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Invalid longitude. Must be between -180 and 180.");
        }
        if (radiusMeters == null || radiusMeters <= 0 || radiusMeters > 10000) {
            throw new IllegalArgumentException("Invalid radius. Must be greater than 0 and maximum 10,000 meters.");
        }
    }
}
