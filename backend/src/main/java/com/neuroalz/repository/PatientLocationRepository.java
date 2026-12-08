package com.neuroalz.repository;

import com.neuroalz.entity.PatientLocation;
import com.neuroalz.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PatientLocationRepository extends JpaRepository<PatientLocation, Long> {
    Optional<PatientLocation> findTopByPatientOrderByUpdatedAtDesc(User patient);
}
