package com.neuroalz.dto;

import com.neuroalz.entity.User;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Data transfer object representing a patient in the caregiver's patient directory.
 * Strictly excludes passwords, password hashes, and sensitive authentication fields.
 */
public class CaregiverPatientDto {

    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private String patientCode;
    private LocalDateTime createdAt;
    private String formattedCreatedAt;
    private String emergencyContact;

    public CaregiverPatientDto() {
    }

    public static CaregiverPatientDto fromUser(User user) {
        if (user == null) {
            return null;
        }

        CaregiverPatientDto dto = new CaregiverPatientDto();
        dto.setId(user.getId());
        dto.setFullName(user.getFullName() != null && !user.getFullName().isBlank() 
                ? user.getFullName() : "Unnamed Patient");
        dto.setEmail(user.getEmail());
        dto.setPhone(user.getPhone());
        dto.setPatientCode(user.getPatientCode());
        dto.setCreatedAt(user.getCreatedAt());

        if (user.getCreatedAt() != null) {
            dto.setFormattedCreatedAt(user.getCreatedAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")));
        } else {
            dto.setFormattedCreatedAt("—");
        }

        // Emergency contact: optional field; null indicates not configured/provided
        dto.setEmergencyContact(null);

        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPatientCode() {
        return patientCode;
    }

    public void setPatientCode(String patientCode) {
        this.patientCode = patientCode;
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

    public String getEmergencyContact() {
        return emergencyContact;
    }

    public void setEmergencyContact(String emergencyContact) {
        this.emergencyContact = emergencyContact;
    }

    public boolean isHasPhone() {
        return phone != null && !phone.isBlank();
    }

    public boolean isHasPatientCode() {
        return patientCode != null && !patientCode.isBlank();
    }

    public boolean isHasEmergencyContact() {
        return emergencyContact != null && !emergencyContact.isBlank();
    }
}
