package com.neuroalz.controller;

import com.neuroalz.entity.ConversationMemory;
import com.neuroalz.entity.FaceReference;
import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.ConversationMemoryRepository;
import com.neuroalz.repository.FaceReferenceRepository;
import com.neuroalz.repository.PersonRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.FaceReferenceService;
import com.neuroalz.service.PersonService;
import com.neuroalz.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class PersonDeleteIntegrationTest {

    @Autowired
    private PersonApiController personApiController;

    @Autowired
    private FaceRecognitionApiController faceRecognitionApiController;

    @Autowired
    private PersonService personService;

    @Autowired
    private FaceReferenceService faceReferenceService;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private FaceReferenceRepository faceReferenceRepository;

    @Autowired
    private ConversationMemoryRepository conversationMemoryRepository;

    private User patientA;
    private User patientB;

    @BeforeEach
    public void setUp() {
        conversationMemoryRepository.deleteAll();
        faceReferenceRepository.deleteAll();
        personRepository.deleteAll();

        long salt = System.currentTimeMillis();

        patientA = new User();
        patientA.setFullName("Patient Alice");
        patientA.setEmail("alice_" + salt + "@test.com");
        patientA.setPassword("Password123!");
        patientA.setRole("PATIENT");
        userService.registerUser(patientA);

        patientB = new User();
        patientB.setFullName("Patient Bob");
        patientB.setEmail("bob_" + salt + "@test.com");
        patientB.setPassword("Password123!");
        patientB.setRole("PATIENT");
        userService.registerUser(patientB);
    }

    private Person createTestPerson(User patient, String name, String relationship, PersonStatus status, String imageFilename) {
        Person p = new Person();
        p.setPatient(patient);
        p.setName(name);
        p.setRelationship(relationship);
        p.setStatus(status);
        p.setImageFilename(imageFilename);
        return personRepository.save(p);
    }

    @Test
    @DisplayName("1. Patient can delete a person they added")
    public void testPatientCanDeleteOwnPerson() {
        Person person = createTestPerson(patientA, "Grandma Rose", "Grandmother", PersonStatus.PENDING, "rose.jpg");
        Long personId = person.getId();

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patientA.getId());
        session.setAttribute("role", "PATIENT");

        ResponseEntity<?> response = personApiController.deletePerson(personId, session);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(personRepository.findById(personId).isEmpty(), "Person should be deleted from the database");
    }

    @Test
    @DisplayName("2. Deleting a verified person removes associated face-recognition data and descriptors")
    public void testDeletePersonRemovesFaceReferenceAndRecognitionData() {
        Person person = createTestPerson(patientA, "Dr. Smith", "Neurologist", PersonStatus.VERIFIED, "smith.jpg");
        Long personId = person.getId();

        faceReferenceService.prepareFaceReference(person);
        Optional<FaceReference> refBefore = faceReferenceRepository.findByPersonId(personId);
        assertTrue(refBefore.isPresent(), "Face reference should exist before deletion");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patientA.getId());
        session.setAttribute("role", "PATIENT");

        // Verify person is currently in face recognition endpoint
        ResponseEntity<?> recogBefore = faceRecognitionApiController.getVerifiedPeopleForRecognition(session);
        assertEquals(HttpStatus.OK, recogBefore.getStatusCode());
        List<?> listBefore = (List<?>) recogBefore.getBody();
        assertNotNull(listBefore);
        assertEquals(1, listBefore.size());

        // Perform deletion
        ResponseEntity<?> response = personApiController.deletePerson(personId, session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        // Verify person and face reference are deleted
        assertTrue(personRepository.findById(personId).isEmpty(), "Person record should be deleted");
        assertTrue(faceReferenceRepository.findByPersonId(personId).isEmpty(), "Face reference should be deleted");

        // Verify face-recognition endpoint no longer returns the deleted person
        ResponseEntity<?> recogAfter = faceRecognitionApiController.getVerifiedPeopleForRecognition(session);
        assertEquals(HttpStatus.OK, recogAfter.getStatusCode());
        List<?> listAfter = (List<?>) recogAfter.getBody();
        assertNotNull(listAfter);
        assertTrue(listAfter.isEmpty(), "Deleted person's face reference must not appear in face recognition");
    }

    @Test
    @DisplayName("3. Patient isolation: Patient cannot delete another patient's person")
    public void testPatientCannotDeleteAnotherPatientsPerson() {
        // Person belongs to Patient A
        Person personA = createTestPerson(patientA, "Charlie Vance", "Son", PersonStatus.VERIFIED, "charlie.jpg");
        Long personId = personA.getId();

        // Patient B attempts deletion
        MockHttpSession sessionB = new MockHttpSession();
        sessionB.setAttribute("userId", patientB.getId());
        sessionB.setAttribute("role", "PATIENT");

        ResponseEntity<?> response = personApiController.deletePerson(personId, sessionB);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());

        // Verify Person A still exists in the database
        Optional<Person> remainingPerson = personRepository.findById(personId);
        assertTrue(remainingPerson.isPresent(), "Person should NOT be deleted by another patient");
        assertEquals("Charlie Vance", remainingPerson.get().getName());
    }

    @Test
    @DisplayName("4. Safely handle related conversation memories without losing patient data")
    public void testDeletePersonSafelyDissociatesConversationMemories() {
        Person person = createTestPerson(patientA, "Uncle Bob", "Uncle", PersonStatus.VERIFIED, "bob.jpg");
        Long personId = person.getId();

        // Create a conversation memory linked to Uncle Bob
        ConversationMemory memory = new ConversationMemory();
        memory.setPatient(patientA);
        memory.setPerson(person);
        memory.setTranscription("We discussed the family garden on Sunday.");
        memory.setSummary("Garden conversation with Uncle Bob.");
        memory = conversationMemoryRepository.save(memory);
        Long memoryId = memory.getId();

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patientA.getId());
        session.setAttribute("role", "PATIENT");

        // Delete the person
        ResponseEntity<?> response = personApiController.deletePerson(personId, session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        // Person is gone
        assertTrue(personRepository.findById(personId).isEmpty());

        // Conversation memory STILL EXISTS and its transcription/summary is preserved!
        Optional<ConversationMemory> memoryAfter = conversationMemoryRepository.findById(memoryId);
        assertTrue(memoryAfter.isPresent(), "Conversation memory should NOT be deleted");
        assertNull(memoryAfter.get().getPerson(), "Person reference in memory should be safely nullified");
        assertEquals("We discussed the family garden on Sunday.", memoryAfter.get().getTranscription());
        assertEquals("Garden conversation with Uncle Bob.", memoryAfter.get().getSummary());
    }

    @Test
    @DisplayName("5. Other people and their face data remain unaffected")
    public void testOtherPeopleAndFaceDataRemainUnaffected() {
        Person person1 = createTestPerson(patientA, "Sister Claire", "Sister", PersonStatus.VERIFIED, "claire.jpg");
        Person person2 = createTestPerson(patientA, "Brother David", "Brother", PersonStatus.VERIFIED, "david.jpg");

        faceReferenceService.prepareFaceReference(person1);
        faceReferenceService.prepareFaceReference(person2);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patientA.getId());
        session.setAttribute("role", "PATIENT");

        // Delete Person 1
        ResponseEntity<?> response = personApiController.deletePerson(person1.getId(), session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        // Person 1 is deleted
        assertTrue(personRepository.findById(person1.getId()).isEmpty());
        assertTrue(faceReferenceRepository.findByPersonId(person1.getId()).isEmpty());

        // Person 2 and face reference remain intact
        Optional<Person> person2Remaining = personRepository.findById(person2.getId());
        assertTrue(person2Remaining.isPresent(), "Person 2 must remain unaffected");
        assertEquals("Brother David", person2Remaining.get().getName());

        Optional<FaceReference> ref2Remaining = faceReferenceRepository.findByPersonId(person2.getId());
        assertTrue(ref2Remaining.isPresent(), "Person 2 face reference must remain unaffected");
        assertEquals("david.jpg", ref2Remaining.get().getReferenceImageFilename());

        // Recognition endpoint returns Person 2
        ResponseEntity<?> recogResponse = faceRecognitionApiController.getVerifiedPeopleForRecognition(session);
        assertEquals(HttpStatus.OK, recogResponse.getStatusCode());
        List<?> list = (List<?>) recogResponse.getBody();
        assertNotNull(list);
        assertEquals(1, list.size());
        Map<?, ?> personEntry = (Map<?, ?>) list.get(0);
        assertEquals(person2.getId(), personEntry.get("id"));
        assertEquals("Brother David", personEntry.get("name"));
    }

    @Test
    @DisplayName("6. Delete non-existent person returns 404 NOT_FOUND")
    public void testDeleteNonExistentPersonReturnsNotFound() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patientA.getId());
        session.setAttribute("role", "PATIENT");

        ResponseEntity<?> response = personApiController.deletePerson(999999L, session);
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    @DisplayName("7. Unauthenticated delete request returns 401 UNAUTHORIZED")
    public void testUnauthenticatedDeleteReturnsUnauthorized() {
        Person person = createTestPerson(patientA, "Someone", "Friend", PersonStatus.PENDING, null);

        MockHttpSession emptySession = new MockHttpSession();
        ResponseEntity<?> response = personApiController.deletePerson(person.getId(), emptySession);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }
}
