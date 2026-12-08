package com.neuroalz.repository;

import com.neuroalz.entity.PatientCaregiver;
import com.neuroalz.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PatientCaregiverRepository extends JpaRepository<PatientCaregiver, Long> {
    boolean existsByPatientAndCaregiver(User patient, User caregiver);
    List<PatientCaregiver> findByCaregiver(User caregiver);
    List<PatientCaregiver> findByPatient(User patient);
}
