package com.neuroalz.service;

import com.neuroalz.entity.FaceReference;
import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.FaceReferenceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class FaceReferenceService {

    @Autowired
    private FaceReferenceRepository faceReferenceRepository;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    public void prepareFaceReference(Person person) {
        if (person == null) {
            return;
        }
        
        if (person.getStatus() != PersonStatus.VERIFIED) {
            return;
        }

        if (person.getImageFilename() == null || person.getImageFilename().trim().isEmpty()) {
            return;
        }

        // Avoid creating duplicate references if one already exists
        Optional<FaceReference> existing = faceReferenceRepository.findByPersonId(person.getId());
        if (existing.isPresent()) {
            return;
        }

        FaceReference faceRef = new FaceReference();
        faceRef.setPerson(person);
        faceRef.setReferenceImageFilename(person.getImageFilename());
        
        faceReferenceRepository.save(faceRef);
    }

    public Optional<FaceReference> getSecureReference(Long personId, User requestingUser, String role) {
        Optional<FaceReference> refOpt = faceReferenceRepository.findByPersonId(personId);
        
        if (refOpt.isEmpty()) {
            return Optional.empty();
        }

        FaceReference ref = refOpt.get();
        Person person = ref.getPerson();
        
        if ("PATIENT".equals(role)) {
            if (requestingUser.getId().equals(person.getPatient().getId())) {
                return Optional.of(ref);
            }
        } else if ("CAREGIVER".equals(role)) {
            List<User> patients = patientCaregiverService.getPatientsForCaregiver(requestingUser);
            if (patients.stream().anyMatch(p -> p.getId().equals(person.getPatient().getId()))) {
                return Optional.of(ref);
            }
        }
        
        return Optional.empty();
    }
}
