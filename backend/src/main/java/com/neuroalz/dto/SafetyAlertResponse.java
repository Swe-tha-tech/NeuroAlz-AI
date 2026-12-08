package com.neuroalz.dto;

import com.neuroalz.entity.SafetyStatus;
import java.time.LocalDateTime;

public class SafetyAlertResponse {
    private Long id;
    private Long patientId;
    private SafetyStatus status;
    private Double distanceMeters;
    private Double radiusMeters;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
    private boolean active;

    public SafetyAlertResponse() {
    }

    public SafetyAlertResponse(Long id, Long patientId, SafetyStatus status, Double distanceMeters, Double radiusMeters, LocalDateTime createdAt, LocalDateTime resolvedAt, boolean active) {
        this.id = id;
        this.patientId = patientId;
        this.status = status;
        this.distanceMeters = distanceMeters;
        this.radiusMeters = radiusMeters;
        this.createdAt = createdAt;
        this.resolvedAt = resolvedAt;
        this.active = active;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
