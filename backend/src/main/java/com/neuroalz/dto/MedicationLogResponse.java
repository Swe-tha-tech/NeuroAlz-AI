package com.neuroalz.dto;

import com.neuroalz.entity.MedicationFrequency;
import com.neuroalz.entity.MedicationLogStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class MedicationLogResponse {
    private Long id;
    private Long medicationId;
    private String medicationName;
    private String dosage;
    private MedicationFrequency frequency;
    private LocalDate scheduledDate;
    private LocalTime scheduledTime;
    private MedicationLogStatus status;
    private String instructions;
    private LocalDateTime respondedAt;
    private LocalDateTime nextReminderAt;

    // Getters and Setters

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMedicationId() { return medicationId; }
    public void setMedicationId(Long medicationId) { this.medicationId = medicationId; }

    public String getMedicationName() { return medicationName; }
    public void setMedicationName(String medicationName) { this.medicationName = medicationName; }

    public String getDosage() { return dosage; }
    public void setDosage(String dosage) { this.dosage = dosage; }

    public MedicationFrequency getFrequency() { return frequency; }
    public void setFrequency(MedicationFrequency frequency) { this.frequency = frequency; }

    public LocalDate getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(LocalDate scheduledDate) { this.scheduledDate = scheduledDate; }

    public LocalTime getScheduledTime() { return scheduledTime; }
    public void setScheduledTime(LocalTime scheduledTime) { this.scheduledTime = scheduledTime; }

    public MedicationLogStatus getStatus() { return status; }
    public void setStatus(MedicationLogStatus status) { this.status = status; }

    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }

    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }

    public LocalDateTime getNextReminderAt() { return nextReminderAt; }
    public void setNextReminderAt(LocalDateTime nextReminderAt) { this.nextReminderAt = nextReminderAt; }
}
