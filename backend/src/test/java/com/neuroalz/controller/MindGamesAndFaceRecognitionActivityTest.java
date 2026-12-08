package com.neuroalz.controller;

import com.neuroalz.dto.ActivityLogResponse;
import com.neuroalz.entity.ActivityLog;
import com.neuroalz.entity.ActivityType;
import com.neuroalz.entity.PatientCaregiver;
import com.neuroalz.entity.User;
import com.neuroalz.repository.ActivityLogRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class MindGamesAndFaceRecognitionActivityTest {

    @Autowired
    private ActivityLogController activityLogController;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    private User testPatient;
    private User authorizedCaregiver;
    private User unauthorizedCaregiver;

    @BeforeEach
    public void setup() {
        activityLogRepository.deleteAll();

        // 1. Create Patient
        testPatient = new User();
        testPatient.setEmail("game_patient_" + System.currentTimeMillis() + "@test.com");
        testPatient.setPassword("Pass1234!");
        testPatient.setFullName("Arthur Dent");
        testPatient.setPhone("+1-555-4242");
        testPatient.setRole("PATIENT");
        testPatient.setPatientCode("PAT_GAME_" + (System.currentTimeMillis() % 10000));
        testPatient = userRepository.save(testPatient);

        // 2. Create Authorized Caregiver
        authorizedCaregiver = new User();
        authorizedCaregiver.setEmail("caregiver_auth_" + System.currentTimeMillis() + "@test.com");
        authorizedCaregiver.setPassword("Pass1234!");
        authorizedCaregiver.setFullName("Dr. Ford Prefect");
        authorizedCaregiver.setPhone("+1-555-4243");
        authorizedCaregiver.setRole("CAREGIVER");
        authorizedCaregiver = userRepository.save(authorizedCaregiver);

        // Link Patient to Caregiver
        PatientCaregiver link = new PatientCaregiver();
        link.setPatient(testPatient);
        link.setCaregiver(authorizedCaregiver);
        patientCaregiverRepository.save(link);

        // 3. Create Unauthorized Caregiver (not linked)
        unauthorizedCaregiver = new User();
        unauthorizedCaregiver.setEmail("caregiver_unauth_" + System.currentTimeMillis() + "@test.com");
        unauthorizedCaregiver.setPassword("Pass1234!");
        unauthorizedCaregiver.setFullName("Zaphod Beeblebrox");
        unauthorizedCaregiver.setPhone("+1-555-4244");
        unauthorizedCaregiver.setRole("CAREGIVER");
        unauthorizedCaregiver = userRepository.save(unauthorizedCaregiver);
    }

    private MockHttpSession createPatientSession(User patient) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");
        return session;
    }

    private MockHttpSession createCaregiverSession(User caregiver) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", caregiver.getId());
        session.setAttribute("role", "CAREGIVER");
        return session;
    }

    // 1. Successful Memory Match Game Completion Logging
    @Test
    @DisplayName("Should successfully log Memory Match completion with MEMORY_GAME_PLAYED")
    public void testLogMemoryMatchCompletion() {
        MockHttpSession session = createPatientSession(testPatient);

        Map<String, String> payload = new HashMap<>();
        payload.put("type", "MEMORY_GAME_PLAYED");
        payload.put("title", "Completed Memory Match");
        payload.put("description", "Completed Level 1 in 8 moves");

        ResponseEntity<?> response = activityLogController.logClientActivity(payload, session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        List<ActivityLog> logs = activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc(testPatient);
        assertEquals(1, logs.size());
        ActivityLog log = logs.get(0);
        assertEquals(ActivityType.MEMORY_GAME_PLAYED, log.getActivityType());
        assertEquals("Completed Memory Match", log.getTitle());
        assertEquals("Completed Level 1 in 8 moves", log.getDescription());
        assertEquals(testPatient.getId(), log.getPatient().getId());
        assertNotNull(log.getCreatedAt());
    }

    // 2. All Five Mind Games Completion Logging
    @Test
    @DisplayName("Should log completions for all five mind games with MEMORY_GAME_PLAYED")
    public void testLogAllFiveMindGames() {
        MockHttpSession session = createPatientSession(testPatient);

        String[] gameTitles = {
            "Completed Memory Match",
            "Completed Sequence Recall",
            "Completed Pattern Recall",
            "Completed Find the Different",
            "Completed Arrow Clear"
        };

        for (int i = 0; i < gameTitles.length; i++) {
            Map<String, String> payload = new HashMap<>();
            payload.put("type", "MEMORY_GAME_PLAYED");
            payload.put("title", gameTitles[i]);
            payload.put("description", "Completed Level " + (i + 1) + " with 3 successful rounds");

            ResponseEntity<?> response = activityLogController.logClientActivity(payload, session);
            assertEquals(HttpStatus.OK, response.getStatusCode());
        }

        List<ActivityLog> logs = activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc(testPatient);
        assertEquals(5, logs.size());
        for (ActivityLog log : logs) {
            assertEquals(ActivityType.MEMORY_GAME_PLAYED, log.getActivityType());
            assertTrue(log.getTitle().startsWith("Completed "));
        }
    }

    // 3. Duplicate Prevention for Mind Games
    @Test
    @DisplayName("Should prevent duplicate mind game completion logging when called multiple times")
    public void testDuplicateGameCompletionPrevention() {
        MockHttpSession session = createPatientSession(testPatient);

        Map<String, String> payload = new HashMap<>();
        payload.put("type", "MEMORY_GAME_PLAYED");
        payload.put("title", "Completed Memory Match");
        payload.put("description", "Completed Level 2 in 12 moves");

        // First call - should succeed
        ResponseEntity<?> resp1 = activityLogController.logClientActivity(payload, session);
        assertEquals(HttpStatus.OK, resp1.getStatusCode());
        @SuppressWarnings("unchecked")
        Map<String, Object> body1 = (Map<String, Object>) resp1.getBody();
        assertEquals("created", body1.get("status"));

        // Second call with same type and title immediately - should be suppressed
        ResponseEntity<?> resp2 = activityLogController.logClientActivity(payload, session);
        assertEquals(HttpStatus.OK, resp2.getStatusCode());
        @SuppressWarnings("unchecked")
        Map<String, Object> body2 = (Map<String, Object>) resp2.getBody();
        assertEquals("duplicate", body2.get("status"));

        // Verify only 1 log row exists in repository
        List<ActivityLog> logs = activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc(testPatient);
        assertEquals(1, logs.size());
    }

    // 4. Successful Face Recognition Activity Logging
    @Test
    @DisplayName("Should successfully log verified face recognition with FACE_RECOGNIZED")
    public void testLogFaceRecognitionSuccess() {
        MockHttpSession session = createPatientSession(testPatient);

        Map<String, String> payload = new HashMap<>();
        payload.put("type", "FACE_RECOGNIZED");
        payload.put("title", "Recognized Jane Doe");
        payload.put("description", "Recognized Jane Doe (Daughter) with 94% confidence");

        ResponseEntity<?> response = activityLogController.logClientActivity(payload, session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        List<ActivityLog> logs = activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc(testPatient);
        assertEquals(1, logs.size());
        ActivityLog log = logs.get(0);
        assertEquals(ActivityType.FACE_RECOGNIZED, log.getActivityType());
        assertEquals("Recognized Jane Doe", log.getTitle());
        assertEquals("Recognized Jane Doe (Daughter) with 94% confidence", log.getDescription());
        assertEquals(testPatient.getId(), log.getPatient().getId());
    }

    // 5. Duplicate Prevention for Face Recognition
    @Test
    @DisplayName("Should prevent duplicate face recognition logging within debounce window")
    public void testDuplicateFaceRecognitionPrevention() {
        MockHttpSession session = createPatientSession(testPatient);

        Map<String, String> payload = new HashMap<>();
        payload.put("type", "FACE_RECOGNIZED");
        payload.put("title", "Recognized Jane Doe");
        payload.put("description", "Recognized Jane Doe (Daughter) with 94% confidence");

        // First recognition
        ResponseEntity<?> resp1 = activityLogController.logClientActivity(payload, session);
        assertEquals(HttpStatus.OK, resp1.getStatusCode());

        // Second recognition for same person immediately
        ResponseEntity<?> resp2 = activityLogController.logClientActivity(payload, session);
        assertEquals(HttpStatus.OK, resp2.getStatusCode());
        @SuppressWarnings("unchecked")
        Map<String, Object> body2 = (Map<String, Object>) resp2.getBody();
        assertEquals("duplicate", body2.get("status"));

        // Only one entry stored
        List<ActivityLog> logs = activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc(testPatient);
        assertEquals(1, logs.size());
    }

    // 6. Caregiver Visibility of Patient Mind Games and Face Recognition Activities
    @Test
    @DisplayName("Authorized caregiver should see both game and face recognition activities in patient history")
    public void testCaregiverVisibilityOfActivities() {
        MockHttpSession patientSession = createPatientSession(testPatient);

        // Patient logs a game
        Map<String, String> gamePayload = new HashMap<>();
        gamePayload.put("type", "MEMORY_GAME_PLAYED");
        gamePayload.put("title", "Completed Pattern Recall");
        gamePayload.put("description", "Completed Level 3 with 3 successful rounds");
        activityLogController.logClientActivity(gamePayload, patientSession);

        // Patient logs face recognition
        Map<String, String> facePayload = new HashMap<>();
        facePayload.put("type", "FACE_RECOGNIZED");
        facePayload.put("title", "Recognized Dr. Ford Prefect");
        facePayload.put("description", "Recognized Dr. Ford Prefect (Physician) with 96% confidence");
        activityLogController.logClientActivity(facePayload, patientSession);

        // Authorized Caregiver views activities
        MockHttpSession caregiverSession = createCaregiverSession(authorizedCaregiver);
        ResponseEntity<?> recentResp = activityLogController.getRecentActivity(testPatient.getId(), 20, caregiverSession);
        assertEquals(HttpStatus.OK, recentResp.getStatusCode());

        @SuppressWarnings("unchecked")
        List<ActivityLogResponse> activities = (List<ActivityLogResponse>) recentResp.getBody();
        assertNotNull(activities);
        assertEquals(2, activities.size());

        assertTrue(activities.stream().anyMatch(a -> "MEMORY_GAME_PLAYED".equals(a.getActivityType()) && "Completed Pattern Recall".equals(a.getTitle())));
        assertTrue(activities.stream().anyMatch(a -> "FACE_RECOGNIZED".equals(a.getActivityType()) && "Recognized Dr. Ford Prefect".equals(a.getTitle())));
    }

    // 7. Security: Unauthenticated Request Rejection
    @Test
    @DisplayName("Unauthenticated request to log activity should be rejected with 401 UNAUTHORIZED")
    public void testUnauthenticatedRequestRejected() {
        MockHttpSession emptySession = new MockHttpSession();

        Map<String, String> payload = new HashMap<>();
        payload.put("type", "MEMORY_GAME_PLAYED");
        payload.put("title", "Completed Memory Match");

        ResponseEntity<?> response = activityLogController.logClientActivity(payload, emptySession);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(0, activityLogRepository.count());
    }

    // 8. Security: Caregiver Cannot Post to Client Activity Endpoint
    @Test
    @DisplayName("Caregiver role attempting to log patient activity directly should be rejected with 401 UNAUTHORIZED")
    public void testCaregiverCannotLogDirectActivity() {
        MockHttpSession caregiverSession = createCaregiverSession(authorizedCaregiver);

        Map<String, String> payload = new HashMap<>();
        payload.put("type", "MEMORY_GAME_PLAYED");
        payload.put("title", "Completed Memory Match");

        ResponseEntity<?> response = activityLogController.logClientActivity(payload, caregiverSession);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(0, activityLogRepository.count());
    }

    // 9. Security: Patient Identity Comes Strictly from Server Session, Not Client Payload
    @Test
    @DisplayName("Patient identity must be strictly derived from session, ignoring any client-supplied userId")
    public void testPatientIdentityEnforcedFromSession() {
        MockHttpSession session = createPatientSession(testPatient);

        Map<String, String> payload = new HashMap<>();
        payload.put("type", "MEMORY_GAME_PLAYED");
        payload.put("title", "Completed Arrow Clear");
        payload.put("description", "Completed Level 1 with 3 successful rounds");
        payload.put("userId", "999999"); // Fake client-injected userId
        payload.put("patientId", "999999");

        ResponseEntity<?> response = activityLogController.logClientActivity(payload, session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        List<ActivityLog> logs = activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc(testPatient);
        assertEquals(1, logs.size());
        assertEquals(testPatient.getId(), logs.get(0).getPatient().getId(), "Log must belong to session patient");
    }

    // 10. Security: Unauthorized Caregiver Cannot Access Patient Activities
    @Test
    @DisplayName("Caregiver not linked to patient should be forbidden from accessing patient activities")
    public void testUnauthorizedCaregiverForbidden() {
        MockHttpSession unauthSession = createCaregiverSession(unauthorizedCaregiver);

        ResponseEntity<?> response = activityLogController.getRecentActivity(testPatient.getId(), 20, unauthSession);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    // 11. Validation: Missing Type or Title Rejected
    @Test
    @DisplayName("Request with missing or blank type/title should be rejected with 400 BAD REQUEST")
    public void testMissingTypeOrTitleValidation() {
        MockHttpSession session = createPatientSession(testPatient);

        // Missing type
        Map<String, String> noType = new HashMap<>();
        noType.put("title", "Completed Memory Match");
        assertEquals(HttpStatus.BAD_REQUEST, activityLogController.logClientActivity(noType, session).getStatusCode());

        // Blank title
        Map<String, String> blankTitle = new HashMap<>();
        blankTitle.put("type", "MEMORY_GAME_PLAYED");
        blankTitle.put("title", "   ");
        assertEquals(HttpStatus.BAD_REQUEST, activityLogController.logClientActivity(blankTitle, session).getStatusCode());

        // Null payload
        assertEquals(HttpStatus.BAD_REQUEST, activityLogController.logClientActivity(null, session).getStatusCode());

        assertEquals(0, activityLogRepository.count());
    }

    // 12. Validation: Invalid Activity Type Rejected
    @Test
    @DisplayName("Request with invalid activity type enum value should be rejected with 400 BAD REQUEST")
    public void testInvalidActivityTypeValidation() {
        MockHttpSession session = createPatientSession(testPatient);

        Map<String, String> invalidType = new HashMap<>();
        invalidType.put("type", "NOT_A_REAL_TYPE");
        invalidType.put("title", "Fake activity");

        ResponseEntity<?> response = activityLogController.logClientActivity(invalidType, session);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(0, activityLogRepository.count());
    }
}
