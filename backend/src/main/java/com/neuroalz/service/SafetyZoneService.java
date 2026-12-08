package com.neuroalz.service;

import com.neuroalz.dto.SafetyStatusResponse;
import com.neuroalz.entity.Geofence;
import com.neuroalz.entity.PatientLocation;
import com.neuroalz.entity.SafetyAlert;
import com.neuroalz.entity.SafetyStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.GeofenceRepository;
import com.neuroalz.repository.PatientLocationRepository;
import com.neuroalz.repository.SafetyAlertRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.entity.PatientCaregiver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class SafetyZoneService {

    private static final double EARTH_RADIUS_METERS = 6371000.0;

    @Autowired
    private GeofenceRepository geofenceRepository;

    @Autowired
    private PatientLocationRepository patientLocationRepository;

    @Autowired
    private SafetyAlertRepository safetyAlertRepository;

    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private com.neuroalz.service.ActivityLogService activityLogService;
    
    @Autowired
    private com.neuroalz.service.NotificationService notificationService;
    
    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Transactional
    public SafetyStatusResponse checkAndApplySafetyStatus(User patient) {
        Optional<Geofence> geofenceOpt = geofenceRepository.findByPatientIdAndEnabledTrue(patient.getId());
        if (geofenceOpt.isEmpty()) {
            return new SafetyStatusResponse(patient.getId(), SafetyStatus.NO_GEOFENCE, null, null, null, null, LocalDateTime.now());
        }
        Geofence geofence = geofenceOpt.get();

        Optional<PatientLocation> locationOpt = patientLocationRepository.findTopByPatientOrderByUpdatedAtDesc(patient);
        if (locationOpt.isEmpty()) {
            return new SafetyStatusResponse(patient.getId(), SafetyStatus.TRACKING_UNAVAILABLE, null, geofence.getRadiusMeters().doubleValue(), geofence.getLatitude(), geofence.getLongitude(), LocalDateTime.now());
        }
        PatientLocation location = locationOpt.get();

        double distance = calculateHaversineDistance(
                geofence.getLatitude(), geofence.getLongitude(),
                location.getLatitude(), location.getLongitude()
        );

        SafetyStatus status = (distance > geofence.getRadiusMeters()) ? SafetyStatus.OUTSIDE : SafetyStatus.INSIDE;

        manageAlertTransitions(patient, status, distance, geofence.getRadiusMeters().doubleValue());

        return new SafetyStatusResponse(
                patient.getId(),
                status,
                distance,
                geofence.getRadiusMeters().doubleValue(),
                location.getLatitude(),
                location.getLongitude(),
                LocalDateTime.now()
        );
    }

    private void manageAlertTransitions(User patient, SafetyStatus currentStatus, double distance, double radius) {
        Optional<SafetyAlert> activeAlertOpt = safetyAlertRepository.findTopByPatientAndActiveTrueOrderByCreatedAtDesc(patient);

        if (currentStatus == SafetyStatus.OUTSIDE) {
            if (activeAlertOpt.isEmpty()) {
                // INSIDE -> OUTSIDE (create alert)
                SafetyAlert alert = new SafetyAlert();
                alert.setPatient(patient);
                alert.setStatus(SafetyStatus.OUTSIDE);
                alert.setDistanceMeters(distance);
                alert.setRadiusMeters(radius);
                alert.setActive(true);
                safetyAlertRepository.save(alert);
                
                activityLogService.logActivity(patient, com.neuroalz.entity.ActivityType.SAFETY_ZONE_EXITED, "Safety zone exited", "Patient left the safe zone");
                
                // Notify caregivers
                java.util.List<PatientCaregiver> links = patientCaregiverRepository.findByPatient(patient);
                for (PatientCaregiver link : links) {
                    notificationService.createNotification(
                        link.getCaregiver(),
                        com.neuroalz.entity.NotificationType.SAFETY_ALERT,
                        "Safety zone alert",
                        "The patient has moved outside the configured safety zone.",
                        "SAFETY_ALERT",
                        alert.getId()
                    );
                }
            } else {
                // OUTSIDE -> OUTSIDE (update existing alert optionally, but mostly just leave it active)
                SafetyAlert alert = activeAlertOpt.get();
                alert.setDistanceMeters(distance);
                safetyAlertRepository.save(alert);
            }
        } else if (currentStatus == SafetyStatus.INSIDE) {
            if (activeAlertOpt.isPresent()) {
                // OUTSIDE -> INSIDE (resolve alert)
                SafetyAlert alert = activeAlertOpt.get();
                alert.setActive(false);
                alert.setResolvedAt(LocalDateTime.now());
                safetyAlertRepository.save(alert);
                
                activityLogService.logActivity(patient, com.neuroalz.entity.ActivityType.SAFETY_ZONE_ENTERED, "Safety zone entered", "Patient returned to the safe zone");
                
                // Notify caregivers
                java.util.List<PatientCaregiver> links = patientCaregiverRepository.findByPatient(patient);
                for (PatientCaregiver link : links) {
                    notificationService.createNotification(
                        link.getCaregiver(),
                        com.neuroalz.entity.NotificationType.SAFETY_ALERT,
                        "Patient returned safely",
                        "The patient has returned inside the configured safety zone.",
                        "SAFETY_ALERT",
                        alert.getId()
                    );
                }
            }
            // INSIDE -> INSIDE (do nothing)
        }
    }

    public double calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_METERS * c;
    }
}
