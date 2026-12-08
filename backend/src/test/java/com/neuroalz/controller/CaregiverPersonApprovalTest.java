package com.neuroalz.controller;

import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PersonRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.FaceReferenceRepository;
import com.neuroalz.service.PatientCaregiverService;
import com.neuroalz.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class CaregiverPersonApprovalTest {

    @Autowired
    private CaregiverPersonApiController caregiverPersonApiController;

    @Autowired
    private PersonApiController personApiController;

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private com.neuroalz.repository.ConversationMemoryRepository conversationMemoryRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private FaceReferenceRepository faceReferenceRepository;

    private User testPatient;
    private User testCaregiver;
    private User unlinkedCaregiver;
    private Person pendingPerson;

    @BeforeEach
    public void setup() {
        conversationMemoryRepository.deleteAll();
        faceReferenceRepository.deleteAll();
        personRepository.deleteAll();
        patientCaregiverRepository.deleteAll();

        long salt = System.currentTimeMillis();

        testPatient = new User();
        testPatient.setFullName("Test Patient");
        testPatient.setEmail("patient_" + salt + "@test.com");
        testPatient.setPassword("password");
        testPatient.setRole("PATIENT");
        userService.registerUser(testPatient);

        testCaregiver = new User();
        testCaregiver.setFullName("Test Caregiver");
        testCaregiver.setEmail("caregiver_" + salt + "@test.com");
        testCaregiver.setPassword("password");
        testCaregiver.setRole("CAREGIVER");
        userService.registerUser(testCaregiver);

        unlinkedCaregiver = new User();
        unlinkedCaregiver.setFullName("Unlinked Caregiver");
        unlinkedCaregiver.setEmail("unlinked_" + salt + "@test.com");
        unlinkedCaregiver.setPassword("password");
        unlinkedCaregiver.setRole("CAREGIVER");
        userService.registerUser(unlinkedCaregiver);

        patientCaregiverService.linkPatientToCaregiver(testPatient, testCaregiver);

        pendingPerson = new Person();
        pendingPerson.setPatient(testPatient);
        pendingPerson.setName("John Doe");
        pendingPerson.setRelationship("Friend");
        pendingPerson.setStatus(PersonStatus.PENDING);
        personRepository.save(pendingPerson);
    }

    @Test
    public void testNewPersonDefaultsToPending() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testPatient.getId());
        session.setAttribute("role", testPatient.getRole());

        ResponseEntity<?> createResponse = personApiController.createPerson(
            "Jane Smith", "Neighbor", "A nice neighbor", null, null, null, null, null, null, session);
        
        assertEquals(HttpStatus.OK, createResponse.getStatusCode());
        
        List<Person> people = personRepository.findByPatientIdOrderByCreatedAtDesc(testPatient.getId());
        // There's the one we created in setup + the new one
        assertEquals(2, people.size());
        
        Person newlyCreated = people.stream().filter(p -> p.getName().equals("Jane Smith")).findFirst().get();
        assertEquals(PersonStatus.PENDING, newlyCreated.getStatus());
    }

    @Test
    public void testLinkedCaregiverCanViewPendingPerson() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        session.setAttribute("role", testCaregiver.getRole());

        ResponseEntity<?> response = caregiverPersonApiController.getPendingPeople(session);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        List<?> list = (List<?>) response.getBody();
        assertEquals(1, list.size());
        
        Map<String, Object> personData = (Map<String, Object>) list.get(0);
        assertEquals("John Doe", personData.get("name"));
        assertEquals("PENDING", personData.get("status"));
    }

    @Test
    public void testLinkedCaregiverCanApprovePerson() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        session.setAttribute("role", testCaregiver.getRole());

        ResponseEntity<?> response = caregiverPersonApiController.approvePerson(pendingPerson.getId(), session);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        Person updatedPerson = personRepository.findById(pendingPerson.getId()).get();
        assertEquals(PersonStatus.VERIFIED, updatedPerson.getStatus());
    }

    @Test
    public void testLinkedCaregiverCanRejectPerson() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        session.setAttribute("role", testCaregiver.getRole());

        ResponseEntity<?> response = caregiverPersonApiController.rejectPerson(pendingPerson.getId(), session);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        Person updatedPerson = personRepository.findById(pendingPerson.getId()).get();
        assertEquals(PersonStatus.REJECTED, updatedPerson.getStatus());
    }

    @Test
    public void testUnlinkedCaregiverCannotApprovePerson() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", unlinkedCaregiver.getId());
        session.setAttribute("role", unlinkedCaregiver.getRole());

        ResponseEntity<?> response = caregiverPersonApiController.approvePerson(pendingPerson.getId(), session);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        
        Person updatedPerson = personRepository.findById(pendingPerson.getId()).get();
        assertEquals(PersonStatus.PENDING, updatedPerson.getStatus()); // remains PENDING
    }

    @Test
    public void testPatientCannotApproveOwnPerson() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testPatient.getId());
        session.setAttribute("role", testPatient.getRole());

        ResponseEntity<?> response = caregiverPersonApiController.approvePerson(pendingPerson.getId(), session);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        
        Person updatedPerson = personRepository.findById(pendingPerson.getId()).get();
        assertEquals(PersonStatus.PENDING, updatedPerson.getStatus()); // remains PENDING
    }
}
