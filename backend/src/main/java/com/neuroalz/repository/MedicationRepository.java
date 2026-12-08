package com.neuroalz.repository;

import com.neuroalz.entity.Medication;
import com.neuroalz.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MedicationRepository extends JpaRepository<Medication, Long> {
    List<Medication> findByPatientOrderByReminderTimeAsc(User patient);
    List<Medication> findByPatientAndActiveTrueOrderByReminderTimeAsc(User patient);
    Optional<Medication> findByIdAndPatientId(Long id, Long patientId);
}
