package com.neuroalz.dto;

import com.neuroalz.entity.SafetyAlert;
import com.neuroalz.entity.SafetyStatus;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Data transfer object representing a location/safety alert for caregiver visibility.
 * Strictly excludes password hashes and sensitive authentication fields.
 */
public class CaregiverLocationAlertDto {

    private Long id;
    private Long patientId;
    private String patientName;
    private String patientCode;
    private SafetyStatus status;
    private String statusLabel;
    private Double distanceMeters;
    private Double radiusMeters;
    private LocalDateTime createdAt;
    private String formattedCreatedAt;
    private LocalDateTime resolvedAt;
    private String formattedResolvedAt;
    private boolean active;
    private String message;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy h:mm a");

    public CaregiverLocationAlertDto() {
    }

    public static CaregiverLocationAlertDto fromEntity(SafetyAlert alert) {
        if (alert == null) return null;

        CaregiverLocationAlertDto dto = new CaregiverLocationAlertDto();
        dto.setId(alert.getId());

        if (alert.getPatient() != null) {
            dto.setPatientId(alert.getPatient().getId());
            dto.setPatientName(alert.getPatient().getFullName() != null && !alert.getPatient().getFullName().isBlank()
                    ? alert.getPatient().getFullName() : "Patient #" + alert.getPatient().getId());
            dto.setPatientCode(alert.getPatient().getPatientCode() != null
                    ? alert.getPatient().getPatientCode() : "—");
        } else {
            dto.setPatientName("Unknown Patient");
            dto.setPatientCode("—");
        }

        dto.setStatus(alert.getStatus());
        dto.setDistanceMeters(alert.getDistanceMeters());
        dto.setRadiusMeters(alert.getRadiusMeters());
        dto.setActive(alert.isActive());
        dto.setCreatedAt(alert.getCreatedAt());
        dto.setResolvedAt(alert.getResolvedAt());

        if (alert.getCreatedAt() != null) {
            dto.setFormattedCreatedAt(alert.getCreatedAt().format(FORMATTER));
        } else {
            dto.setFormattedCreatedAt("—");
        }

        if (alert.getResolvedAt() != null) {
            dto.setFormattedResolvedAt(alert.getResolvedAt().format(FORMATTER));
        } else {
            dto.setFormattedResolvedAt("—");
        }

        // Derive status label and clear message according to existing entity fields
        if (alert.getStatus() != null) {
            switch (alert.getStatus()) {
                case OUTSIDE:
                    dto.setStatusLabel("Outside Safe Zone");
                    double dist = alert.getDistanceMeters() != null ? alert.getDistanceMeters() : 0.0;
                    double rad = alert.getRadiusMeters() != null ? alert.getRadiusMeters() : 0.0;
                    if (alert.isActive()) {
                        dto.setMessage(String.format("Patient is outside the safe zone (distance: %.0fm, zone radius: %.0fm)", dist, rad));
                    } else {
                        dto.setMessage(String.format("Patient left the safe zone (resolved; distance was %.0fm)", dist));
                    }
                    break;
                case INSIDE:
                    dto.setStatusLabel("Inside Safe Zone");
                    double inDist = alert.getDistanceMeters() != null ? alert.getDistanceMeters() : 0.0;
                    dto.setMessage(String.format("Patient is inside the configured safety zone (%.0fm from center)", inDist));
                    break;
                case NO_GEOFENCE:
                    dto.setStatusLabel("No Safe Zone Configured");
                    dto.setMessage("No safety zone has been configured for this patient");
                    break;
                case TRACKING_UNAVAILABLE:
                    dto.setStatusLabel("Tracking Unavailable");
                    dto.setMessage("Patient location tracking is currently unavailable");
                    break;
                default:
                    dto.setStatusLabel(alert.getStatus().name());
                    dto.setMessage("Safety status: " + alert.getStatus().name());
                    break;
            }
        } else {
            dto.setStatusLabel("Unknown");
            dto.setMessage("Safety alert recorded");
        }

        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPatientId() {
        return patientId;
    }

    public void setPatientId(Long patientId) {
        this.patientId = patientId;
    }

    public String getPatientName() {
        return patientName;
    }

    public void setPatientName(String patientName) {
        this.patientName = patientName;
    }

    public String getPatientCode() {
        return patientCode;
    }

    public void setPatientCode(String patientCode) {
        this.patientCode = patientCode;
    }

    public SafetyStatus getStatus() {
        return status;
    }

    public void setStatus(SafetyStatus status) {
        this.status = status;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public void setStatusLabel(String statusLabel) {
        this.statusLabel = statusLabel;
    }

    public Double getDistanceMeters() {
        return distanceMeters;
    }

    public void setDistanceMeters(Double distanceMeters) {
        this.distanceMeters = distanceMeters;
    }

    public Double getRadiusMeters() {
        return radiusMeters;
    }

    public void setRadiusMeters(Double radiusMeters) {
        this.radiusMeters = radiusMeters;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getFormattedCreatedAt() {
        return formattedCreatedAt;
    }

    public void setFormattedCreatedAt(String formattedCreatedAt) {
        this.formattedCreatedAt = formattedCreatedAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public String getFormattedResolvedAt() {
        return formattedResolvedAt;
    }

    public void setFormattedResolvedAt(String formattedResolvedAt) {
        this.formattedResolvedAt = formattedResolvedAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
