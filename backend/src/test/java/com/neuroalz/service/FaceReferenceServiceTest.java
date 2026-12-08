package com.neuroalz.service;

import com.neuroalz.entity.FaceReference;
import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.FaceReferenceRepository;
import com.neuroalz.repository.PersonRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.ConversationMemoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class FaceReferenceServiceTest {

    @Autowired
    private FaceReferenceService faceReferenceService;

    @Autowired
    private FaceReferenceRepository faceReferenceRepository;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private ConversationMemoryRepository conversationMemoryRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    private User testPatient;
    private User testCaregiver;
    private User unlinkedCaregiver;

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
    }

    private Person createPerson(PersonStatus status, String imageFilename) {
        Person p = new Person();
        p.setPatient(testPatient);
        p.setName("John Doe");
        p.setRelationship("Friend");
        p.setStatus(status);
        p.setImageFilename(imageFilename);
        return personRepository.save(p);
    }

    @Test
    public void testPrepareFaceReference_VerifiedPerson_CreatesReference() {
        Person p = createPerson(PersonStatus.VERIFIED, "john.jpg");
        faceReferenceService.prepareFaceReference(p);

        Optional<FaceReference> refOpt = faceReferenceRepository.findByPersonId(p.getId());
        assertTrue(refOpt.isPresent());
        assertEquals("john.jpg", refOpt.get().getReferenceImageFilename());
        assertEquals(p.getId(), refOpt.get().getPerson().getId());
    }

    @Test
    public void testPrepareFaceReference_PendingPerson_DoesNotCreate() {
        Person p = createPerson(PersonStatus.PENDING, "john.jpg");
        faceReferenceService.prepareFaceReference(p);

        Optional<FaceReference> refOpt = faceReferenceRepository.findByPersonId(p.getId());
        assertFalse(refOpt.isPresent());
    }

    @Test
    public void testPrepareFaceReference_RejectedPerson_DoesNotCreate() {
        Person p = createPerson(PersonStatus.REJECTED, "john.jpg");
        faceReferenceService.prepareFaceReference(p);

        Optional<FaceReference> refOpt = faceReferenceRepository.findByPersonId(p.getId());
        assertFalse(refOpt.isPresent());
    }

    @Test
    public void testPrepareFaceReference_NoImage_DoesNotCreate() {
        Person p = createPerson(PersonStatus.VERIFIED, null);
        faceReferenceService.prepareFaceReference(p);

        Optional<FaceReference> refOpt = faceReferenceRepository.findByPersonId(p.getId());
        assertFalse(refOpt.isPresent());
    }

    @Test
    public void testGetSecureReference_PatientOwnPerson_HasAccess() {
        Person p = createPerson(PersonStatus.VERIFIED, "john.jpg");
        faceReferenceService.prepareFaceReference(p);

        Optional<FaceReference> refOpt = faceReferenceService.getSecureReference(p.getId(), testPatient, "PATIENT");
        assertTrue(refOpt.isPresent());
    }

    @Test
    public void testGetSecureReference_LinkedCaregiver_HasAccess() {
        Person p = createPerson(PersonStatus.VERIFIED, "john.jpg");
        faceReferenceService.prepareFaceReference(p);

        Optional<FaceReference> refOpt = faceReferenceService.getSecureReference(p.getId(), testCaregiver, "CAREGIVER");
        assertTrue(refOpt.isPresent());
    }

    @Test
    public void testGetSecureReference_UnlinkedCaregiver_NoAccess() {
        Person p = createPerson(PersonStatus.VERIFIED, "john.jpg");
        faceReferenceService.prepareFaceReference(p);

        Optional<FaceReference> refOpt = faceReferenceService.getSecureReference(p.getId(), unlinkedCaregiver, "CAREGIVER");
        assertFalse(refOpt.isPresent());
    }
}
