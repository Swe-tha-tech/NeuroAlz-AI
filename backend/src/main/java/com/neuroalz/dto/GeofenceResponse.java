package com.neuroalz.dto;

import com.neuroalz.entity.Geofence;
import java.time.LocalDateTime;

public class GeofenceResponse {
    private Long id;
    private Long patientId;
    private Double latitude;
    private Double longitude;
    private Double radiusMeters;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public GeofenceResponse(Geofence geofence) {
        this.id = geofence.getId();
        this.patientId = geofence.getPatient().getId();
        this.latitude = geofence.getLatitude();
        this.longitude = geofence.getLongitude();
        this.radiusMeters = geofence.getRadiusMeters();
        this.enabled = geofence.getEnabled();
        this.createdAt = geofence.getCreatedAt();
        this.updatedAt = geofence.getUpdatedAt();
    }

    public Long getId() { return id; }
    public Long getPatientId() { return patientId; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Double getRadiusMeters() { return radiusMeters; }
    public Boolean getEnabled() { return enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
