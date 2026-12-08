package com.neuroalz.dto;

import com.neuroalz.entity.SafetyStatus;
import java.time.LocalDateTime;

public class SafetyStatusResponse {
    private Long patientId;
    private SafetyStatus status;
    private Double distanceMeters;
    private Double radiusMeters;
    private Double latitude;
    private Double longitude;
    private LocalDateTime checkedAt;

    public SafetyStatusResponse() {
    }

    public SafetyStatusResponse(Long patientId, SafetyStatus status, Double distanceMeters, Double radiusMeters, Double latitude, Double longitude, LocalDateTime checkedAt) {
        this.patientId = patientId;
        this.status = status;
        this.distanceMeters = distanceMeters;
        this.radiusMeters = radiusMeters;
        this.latitude = latitude;
        this.longitude = longitude;
        this.checkedAt = checkedAt;
    }

    public Long getPatientId() {
        return patientId;
    }

    public void setPatientId(Long patientId) {
        this.patientId = patientId;
    }

    public SafetyStatus getStatus() {
        return status;
    }

    public void setStatus(SafetyStatus status) {
        this.status = status;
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

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(LocalDateTime checkedAt) {
        this.checkedAt = checkedAt;
    }
}
