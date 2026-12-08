package com.neuroalz.dto;

import java.time.LocalDateTime;

public class PatientLocationResponse {
    private Long patientId;
    private Double latitude;
    private Double longitude;
    private LocalDateTime updatedAt;

    public PatientLocationResponse() {
    }

    public PatientLocationResponse(Long patientId, Double latitude, Double longitude, LocalDateTime updatedAt) {
        this.patientId = patientId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.updatedAt = updatedAt;
    }

    public Long getPatientId() {
        return patientId;
    }

    public void setPatientId(Long patientId) {
        this.patientId = patientId;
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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
