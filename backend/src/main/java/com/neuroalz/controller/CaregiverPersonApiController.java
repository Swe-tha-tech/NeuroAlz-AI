package com.neuroalz.controller;

import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.service.PatientCaregiverService;
import com.neuroalz.service.PersonService;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import com.neuroalz.service.FaceReferenceService;

@RestController
@RequestMapping("/api/caregiver/people")
public class CaregiverPersonApiController {

    @Autowired
    private PersonService personService;

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;
    
    @Autowired
    private FaceReferenceService faceReferenceService;

    @Autowired
    private com.neuroalz.service.ActivityLogService activityLogService;
    
    @Autowired
    private com.neuroalz.service.NotificationService notificationService;

    private boolean isCaregiverAuthorized(HttpSession session) {
        String role = (String) session.getAttribute("role");
        return "CAREGIVER".equals(role);
    }

    private Map<String, Object> mapToResponse(Person p) {
        return Map.of(
                "id", p.getId(),
                "name", p.getName(),
                "relationship", p.getRelationship(),
                "description", p.getDescription() != null ? p.getDescription() : "",
                "imageFilename", p.getImageFilename() != null ? p.getImageFilename() : "",
                "status", p.getStatus().name(),
                "patientCode", p.getPatient().getPatientCode()
        );
    }

    @GetMapping("/pending")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ResponseEntity<?> getPendingPeople(HttpSession session) {
        if (!isCaregiverAuthorized(session)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Unauthorized");
        }

        Long caregiverId = (Long) session.getAttribute("userId");
        Optional<User> caregiverOpt = userService.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Caregiver not found");
        }

        List<User> patients = patientCaregiverService.getPatientsForCaregiver(caregiverOpt.get());
        List<Map<String, Object>> responseList = personService.getPendingPeopleForPatients(patients)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return ResponseEntity.ok(responseList);
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<?> approvePerson(@PathVariable Long id, HttpSession session) {
        return changePersonStatus(id, session, PersonStatus.VERIFIED);
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<?> rejectPerson(@PathVariable Long id, HttpSession session) {
        return changePersonStatus(id, session, PersonStatus.REJECTED);
    }

    private ResponseEntity<?> changePersonStatus(Long personId, HttpSession session, PersonStatus newStatus) {
        if (!isCaregiverAuthorized(session)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Unauthorized");
        }

        Long caregiverId = (Long) session.getAttribute("userId");
        Optional<User> caregiverOpt = userService.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Caregiver not found");
        }

        Optional<Person> personOpt = personService.getPersonById(personId);
        if (personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Person not found");
        }

        Person person = personOpt.get();
        
        // Ensure the person belongs to a patient linked to this caregiver
        List<User> patients = patientCaregiverService.getPatientsForCaregiver(caregiverOpt.get());
        boolean isLinked = patients.stream().anyMatch(p -> p.getId().equals(person.getPatient().getId()));
        
        if (!isLinked) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Forbidden: Patient not linked to this caregiver");
        }

        person.setStatus(newStatus);
        personService.savePerson(person);
        
        if (newStatus == PersonStatus.VERIFIED) {
            try {
                faceReferenceService.prepareFaceReference(person);
            } catch (Exception e) {
                // Log the exception but do not fail the approval
                System.err.println("Failed to prepare face reference for person " + person.getId() + ": " + e.getMessage());
            }
            activityLogService.logActivity(person.getPatient(), com.neuroalz.entity.ActivityType.PERSON_APPROVED, "Person approved", "Caregiver approved a person for the patient");
            
            notificationService.createNotification(
                person.getPatient(),
                com.neuroalz.entity.NotificationType.PERSON_APPROVED,
                "Person approved",
                "A person added to your People list has been approved.",
                "PERSON",
                person.getId()
            );
        } else if (newStatus == PersonStatus.REJECTED) {
            activityLogService.logActivity(person.getPatient(), com.neuroalz.entity.ActivityType.PERSON_REJECTED, "Person rejected", "Caregiver rejected a person for the patient");
            
            notificationService.createNotification(
                person.getPatient(),
                com.neuroalz.entity.NotificationType.PERSON_REJECTED,
                "Person not approved",
                "A person added to your People list was not approved.",
                "PERSON",
                person.getId()
            );
        }

        return ResponseEntity.ok(Map.of("message", "Person status updated successfully"));
    }
}
