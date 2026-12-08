package com.neuroalz.service;

import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.ConversationMemoryRepository;
import com.neuroalz.repository.FaceReferenceRepository;
import com.neuroalz.repository.PersonRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Service
public class PersonService {

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private FaceReferenceRepository faceReferenceRepository;

    @Autowired
    private ConversationMemoryRepository conversationMemoryRepository;

    public List<Person> getPeopleByPatientId(Long patientId) {
        return personRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
    }

    public List<Person> getPendingPeopleForPatients(Collection<User> patients) {
        if (patients == null || patients.isEmpty()) {
            return List.of();
        }
        return personRepository.findByPatientInAndStatusOrderByCreatedAtDesc(patients, PersonStatus.PENDING);
    }

    public long countPendingPeopleForPatients(Collection<User> patients) {
        if (patients == null || patients.isEmpty()) {
            return 0;
        }
        return personRepository.countByPatientInAndStatus(patients, PersonStatus.PENDING);
    }

    public Optional<Person> getPersonById(Long id) {
        return personRepository.findById(id);
    }

    public Person savePerson(Person person) {
        return personRepository.save(person);
    }

    @Transactional
    public void deletePerson(Long id) {
        if (id == null) {
            return;
        }
        conversationMemoryRepository.clearPersonReferences(id);
        Optional<com.neuroalz.entity.FaceReference> faceRefOpt = faceReferenceRepository.findByPersonId(id);
        faceRefOpt.ifPresent(faceReferenceRepository::delete);
        faceReferenceRepository.deleteByPersonId(id);
        personRepository.deleteById(id);
    }
}
