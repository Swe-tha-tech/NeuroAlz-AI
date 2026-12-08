package com.neuroalz.controller;

import com.neuroalz.entity.FamilyMember;
import com.neuroalz.entity.User;
import com.neuroalz.repository.FamilyMemberRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.service.PatientCaregiverService;
import com.neuroalz.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "file.upload-dir=test-uploads/"
})
public class FamilyAlbumControllerTest {

    @Autowired
    private FamilyAlbumController familyAlbumController;

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private FamilyMemberRepository familyMemberRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Value("${file.upload-dir}")
    private String uploadDir;

    private User testPatient;
    private User otherPatient;
    private User testCaregiver;
    private User unlinkedCaregiver;

    @BeforeEach
    public void setup() {
        familyMemberRepository.deleteAll();
        patientCaregiverRepository.deleteAll();

        long salt = System.currentTimeMillis();

        testPatient = new User();
        testPatient.setFullName("Test Patient");
        testPatient.setEmail("patient_" + salt + "@test.com");
        testPatient.setPassword("password");
        testPatient.setRole("PATIENT");
        userService.registerUser(testPatient);

        otherPatient = new User();
        otherPatient.setFullName("Other Patient");
        otherPatient.setEmail("other_patient_" + salt + "@test.com");
        otherPatient.setPassword("password");
        otherPatient.setRole("PATIENT");
        userService.registerUser(otherPatient);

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

    @AfterEach
    public void cleanup() throws IOException {
        Path path = Paths.get(uploadDir);
        if (Files.exists(path)) {
            Files.walk(path)
                 .sorted(Comparator.reverseOrder())
                 .map(Path::toFile)
                 .forEach(File::delete);
        }
    }

    @Test
    public void testCaregiverAccess() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        session.setAttribute("role", testCaregiver.getRole());

        // 1. Create a family member for the linked patient
        ResponseEntity<?> createResponse = familyAlbumController.createFamilyMember(
            testPatient.getId(), "John Doe", "Son", "Good son", "Good memories", null, session);
        assertEquals(HttpStatus.OK, createResponse.getStatusCode());

        Long fmId = familyMemberRepository.findByPatientId(testPatient.getId()).get(0).getId();

        // 2. Retrieve family members for patient
        ResponseEntity<?> getResponse = familyAlbumController.getFamilyMembersForPatient(testPatient.getId(), session);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        List<?> list = (List<?>) getResponse.getBody();
        assertEquals(1, list.size());

        // 3. Update the family member
        ResponseEntity<?> updateResponse = familyAlbumController.updateFamilyMember(
            fmId, "John Smith", null, null, null, null, session);
        assertEquals(HttpStatus.OK, updateResponse.getStatusCode());

        // 4. Delete the family member
        ResponseEntity<?> deleteResponse = familyAlbumController.deleteFamilyMember(fmId, session);
        assertEquals(HttpStatus.OK, deleteResponse.getStatusCode());
    }

    @Test
    public void testPatientAccess() {
        MockHttpSession patientSession = new MockHttpSession();
        patientSession.setAttribute("userId", testPatient.getId());
        patientSession.setAttribute("role", testPatient.getRole());

        // Test patient can access their own album
        ResponseEntity<?> getResponse = familyAlbumController.getFamilyMembersForPatient(testPatient.getId(), patientSession);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());

        // Test patient CANNOT access another patient's album
        ResponseEntity<?> forbiddenResponse = familyAlbumController.getFamilyMembersForPatient(otherPatient.getId(), patientSession);
        assertEquals(HttpStatus.FORBIDDEN, forbiddenResponse.getStatusCode());
    }

    @Test
    public void testUnlinkedCaregiverAccess() {
        MockHttpSession unlinkedSession = new MockHttpSession();
        unlinkedSession.setAttribute("userId", unlinkedCaregiver.getId());
        unlinkedSession.setAttribute("role", unlinkedCaregiver.getRole());

        // Unlinked caregiver CANNOT access testPatient's album
        ResponseEntity<?> forbiddenResponse = familyAlbumController.getFamilyMembersForPatient(testPatient.getId(), unlinkedSession);
        assertEquals(HttpStatus.FORBIDDEN, forbiddenResponse.getStatusCode());
    }

    @Test
    public void testValidImageUpload() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testPatient.getId());
        session.setAttribute("role", testPatient.getRole());

        MockMultipartFile image = new MockMultipartFile("image", "photo.jpg", "image/jpeg", "dummy image content".getBytes());

        ResponseEntity<?> createResponse = familyAlbumController.createFamilyMember(
            testPatient.getId(), "Sarah", "Daughter", "Nice", "Memories", image, session);
        assertEquals(HttpStatus.OK, createResponse.getStatusCode());

        Map<String, Object> body = (Map<String, Object>) createResponse.getBody();
        String filename = (String) body.get("imageFilename");
        assertNotNull(filename);
        assertNotEquals("photo.jpg", filename); // should be UUID
        assertTrue(filename.endsWith(".jpg"));

        // Check if file exists
        assertTrue(Files.exists(Paths.get(uploadDir, filename)));
    }

    @Test
    public void testInvalidImageType() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testPatient.getId());
        session.setAttribute("role", testPatient.getRole());

        MockMultipartFile image = new MockMultipartFile("image", "script.pdf", "application/pdf", "dummy content".getBytes());

        ResponseEntity<?> createResponse = familyAlbumController.createFamilyMember(
            testPatient.getId(), "Sarah", "Daughter", "Nice", "Memories", image, session);
        assertEquals(HttpStatus.BAD_REQUEST, createResponse.getStatusCode());
        assertEquals("Invalid file type. Only JPEG, PNG, and WEBP are allowed.", createResponse.getBody());
    }

    @Test
    public void testUpdateImage() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testPatient.getId());
        session.setAttribute("role", testPatient.getRole());

        MockMultipartFile image1 = new MockMultipartFile("image", "photo1.png", "image/png", "img1".getBytes());
        ResponseEntity<?> createResponse = familyAlbumController.createFamilyMember(
            testPatient.getId(), "Sarah", "Daughter", "Nice", "Memories", image1, session);
        
        Map<String, Object> body1 = (Map<String, Object>) createResponse.getBody();
        Long id = (Long) body1.get("id");
        String filename1 = (String) body1.get("imageFilename");

        // Update with new image
        MockMultipartFile image2 = new MockMultipartFile("image", "photo2.webp", "image/webp", "img2".getBytes());
        ResponseEntity<?> updateResponse = familyAlbumController.updateFamilyMember(
            id, null, null, null, null, image2, session);
        
        Map<String, Object> body2 = (Map<String, Object>) updateResponse.getBody();
        String filename2 = (String) body2.get("imageFilename");

        assertNotEquals(filename1, filename2);
        assertTrue(filename2.endsWith(".webp"));

        // old image should be deleted
        assertFalse(Files.exists(Paths.get(uploadDir, filename1)));
        // new image exists
        assertTrue(Files.exists(Paths.get(uploadDir, filename2)));
    }

    @Test
    public void testDeleteFamilyMemberDeletesImage() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testPatient.getId());
        session.setAttribute("role", testPatient.getRole());

        MockMultipartFile image = new MockMultipartFile("image", "photo.jpg", "image/jpeg", "img".getBytes());
        ResponseEntity<?> createResponse = familyAlbumController.createFamilyMember(
            testPatient.getId(), "Sarah", "Daughter", "Nice", "Memories", image, session);
        
        Map<String, Object> body = (Map<String, Object>) createResponse.getBody();
        Long id = (Long) body.get("id");
        String filename = (String) body.get("imageFilename");

        assertTrue(Files.exists(Paths.get(uploadDir, filename)));

        familyAlbumController.deleteFamilyMember(id, session);

        assertFalse(Files.exists(Paths.get(uploadDir, filename)));
    }
}
