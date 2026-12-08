package com.neuroalz.service;

import com.neuroalz.entity.PatientCaregiver;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class PatientCaregiverService {

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    public boolean linkPatientToCaregiver(User patient, User caregiver) {
        // Ensure patient is indeed a PATIENT role
        if (!"PATIENT".equals(patient.getRole())) {
            return false;
        }

        // Prevent duplicate links
        if (patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)) {
            return false;
        }

        PatientCaregiver pc = new PatientCaregiver();
        pc.setPatient(patient);
        pc.setCaregiver(caregiver);
        patientCaregiverRepository.save(pc);

        return true;
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public java.util.List<User> getPatientsForCaregiver(User caregiver) {
        return patientCaregiverRepository.findByCaregiver(caregiver)
                .stream()
                .map(PatientCaregiver::getPatient)
                .collect(java.util.stream.Collectors.toList());
    }
}
