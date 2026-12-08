package com.neuroalz.repository;

import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PersonRepository extends JpaRepository<Person, Long> {
    List<Person> findByPatientIdOrderByCreatedAtDesc(Long patientId);
    
    List<Person> findByPatientInAndStatusOrderByCreatedAtDesc(Collection<User> patients, PersonStatus status);
    
    long countByPatientInAndStatus(Collection<User> patients, PersonStatus status);
}
