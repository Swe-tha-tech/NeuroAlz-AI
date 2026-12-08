package com.neuroalz.dto;

import com.neuroalz.entity.MedicationFrequency;
import java.time.LocalTime;

public class MedicationRequest {

    private String name;
    private String dosage;
    private MedicationFrequency frequency;
    private LocalTime reminderTime;
    private String instructions;
    private Boolean active;

    // Getters and Setters

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDosage() { return dosage; }
    public void setDosage(String dosage) { this.dosage = dosage; }

    public MedicationFrequency getFrequency() { return frequency; }
    public void setFrequency(MedicationFrequency frequency) { this.frequency = frequency; }

    public LocalTime getReminderTime() { return reminderTime; }
    public void setReminderTime(LocalTime reminderTime) { this.reminderTime = reminderTime; }

    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
