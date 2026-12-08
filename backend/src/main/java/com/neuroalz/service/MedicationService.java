package com.neuroalz.service;

import com.neuroalz.dto.MedicationRequest;
import com.neuroalz.dto.MedicationResponse;
import com.neuroalz.entity.Medication;
import com.neuroalz.entity.MedicationFrequency;
import com.neuroalz.entity.User;
import com.neuroalz.repository.MedicationRepository;
import com.neuroalz.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class MedicationService {

    @Autowired
    private MedicationRepository medicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Transactional
    public MedicationResponse createMedication(Long patientId, MedicationRequest request) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));

        validateRequest(request);

        Medication medication = new Medication();
        medication.setPatient(patient);
        medication.setName(request.getName());
        medication.setDosage(request.getDosage());
        medication.setFrequency(request.getFrequency());
        medication.setReminderTime(request.getReminderTime());
        medication.setInstructions(request.getInstructions());
        if (request.getActive() != null) {
            medication.setActive(request.getActive());
        }

        medication = medicationRepository.save(medication);
        return mapToResponse(medication);
    }

    public List<MedicationResponse> getPatientMedications(Long patientId) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));

        List<Medication> medications = medicationRepository.findByPatientOrderByReminderTimeAsc(patient);
        return medications.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public MedicationResponse getMedication(Long medicationId, Long patientId) {
        Medication medication = medicationRepository.findByIdAndPatientId(medicationId, patientId)
                .orElseThrow(() -> new IllegalArgumentException("Medication not found for this patient"));
        return mapToResponse(medication);
    }

    @Transactional
    public MedicationResponse updateMedication(Long medicationId, Long patientId, MedicationRequest request) {
        Medication medication = medicationRepository.findByIdAndPatientId(medicationId, patientId)
                .orElseThrow(() -> new IllegalArgumentException("Medication not found for this patient"));

        validateRequest(request);

        medication.setName(request.getName());
        medication.setDosage(request.getDosage());
        medication.setFrequency(request.getFrequency());
        medication.setReminderTime(request.getReminderTime());
        medication.setInstructions(request.getInstructions());
        if (request.getActive() != null) {
            medication.setActive(request.getActive());
        }

        medication = medicationRepository.save(medication);
        return mapToResponse(medication);
    }

    @Transactional
    public MedicationResponse enableMedication(Long medicationId, Long patientId) {
        Medication medication = medicationRepository.findByIdAndPatientId(medicationId, patientId)
                .orElseThrow(() -> new IllegalArgumentException("Medication not found for this patient"));
        medication.setActive(true);
        return mapToResponse(medicationRepository.save(medication));
    }

    @Transactional
    public MedicationResponse disableMedication(Long medicationId, Long patientId) {
        Medication medication = medicationRepository.findByIdAndPatientId(medicationId, patientId)
                .orElseThrow(() -> new IllegalArgumentException("Medication not found for this patient"));
        medication.setActive(false);
        return mapToResponse(medicationRepository.save(medication));
    }

    @Autowired
    private com.neuroalz.repository.MedicationLogRepository medicationLogRepository;

    @Transactional
    public void deleteMedication(Long medicationId, Long patientId) {
        Medication medication = medicationRepository.findByIdAndPatientId(medicationId, patientId)
                .orElseThrow(() -> new IllegalArgumentException("Medication not found for this patient"));
        
        // Ensure historical logs stay by removing foreign key constraint manually
        java.util.List<com.neuroalz.entity.MedicationLog> logs = medicationLogRepository.findByMedication(medication);
        for(com.neuroalz.entity.MedicationLog log : logs) {
            log.setMedication(null);
            medicationLogRepository.save(log);
        }
        
        medicationRepository.delete(medication);
    }

    private void validateRequest(MedicationRequest request) {
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Medication name is required");
        }
        if (request.getName().length() > 200) {
            throw new IllegalArgumentException("Medication name is too long");
        }
        if (request.getDosage() == null || request.getDosage().trim().isEmpty()) {
            throw new IllegalArgumentException("Dosage is required");
        }
        if (request.getDosage().length() > 100) {
            throw new IllegalArgumentException("Dosage is too long");
        }
        if (request.getFrequency() == null) {
            throw new IllegalArgumentException("Frequency is required");
        }
        if (request.getFrequency() != MedicationFrequency.AS_NEEDED && request.getReminderTime() == null) {
            throw new IllegalArgumentException("Reminder time is required unless frequency is AS_NEEDED");
        }
        if (request.getInstructions() != null && request.getInstructions().length() > 500) {
            throw new IllegalArgumentException("Instructions are too long");
        }
    }

    private MedicationResponse mapToResponse(Medication medication) {
        MedicationResponse response = new MedicationResponse();
        response.setId(medication.getId());
        response.setPatientId(medication.getPatient().getId());
        response.setName(medication.getName());
        response.setDosage(medication.getDosage());
        response.setFrequency(medication.getFrequency());
        response.setReminderTime(medication.getReminderTime());
        response.setInstructions(medication.getInstructions());
        response.setActive(medication.getActive());
        response.setCreatedAt(medication.getCreatedAt());
        response.setUpdatedAt(medication.getUpdatedAt());
        return response;
    }
}
