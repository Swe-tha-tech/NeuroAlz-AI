package com.neuroalz.controller;

import com.neuroalz.dto.CaregiverLocationAlertDto;
import com.neuroalz.dto.CaregiverPatientDto;
import com.neuroalz.entity.*;
import com.neuroalz.repository.ActivityLogRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.SafetyAlertRepository;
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
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class CaregiverLocationAlertsAndActivityStatusTest {

    @Autowired
    private DashboardController dashboardController;

    @Autowired
    private CaregiverApiController caregiverApiController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private SafetyAlertRepository safetyAlertRepository;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    private User caregiverA;
    private User caregiverB;
    private User patient1;
    private User patient2;
    private User patient3;

    @BeforeEach
    public void setup() {
        safetyAlertRepository.deleteAll();
        activityLogRepository.deleteAll();

        long now = System.currentTimeMillis();

        // 1. Caregiver A
        caregiverA = new User();
        caregiverA.setEmail("caregiver_a_" + now + "@test.com");
        caregiverA.setPassword("Pass1234!");
        caregiverA.setFullName("Dr. Beverly Crusher");
        caregiverA.setPhone("+1-555-0101");
        caregiverA.setRole("CAREGIVER");
        caregiverA = userRepository.save(caregiverA);

        // 2. Caregiver B (for patient isolation testing)
        caregiverB = new User();
        caregiverB.setEmail("caregiver_b_" + now + "@test.com");
        caregiverB.setPassword("Pass1234!");
        caregiverB.setFullName("Dr. Leonard McCoy");
        caregiverB.setPhone("+1-555-0102");
        caregiverB.setRole("CAREGIVER");
        caregiverB = userRepository.save(caregiverB);

        // 3. Patient 1 (Linked to Caregiver A)
        patient1 = new User();
        patient1.setEmail("patient_1_" + now + "@test.com");
        patient1.setPassword("Pass1234!");
        patient1.setFullName("Jean-Luc Picard");
        patient1.setPhone("+1-555-0103");
        patient1.setRole("PATIENT");
        patient1.setPatientCode("PAT_P1_" + (now % 10000));
        patient1 = userRepository.save(patient1);

        // 4. Patient 2 (Linked to Caregiver A)
        patient2 = new User();
        patient2.setEmail("patient_2_" + now + "@test.com");
        patient2.setPassword("Pass1234!");
        patient2.setFullName("William Riker");
        patient2.setPhone("+1-555-0104");
        patient2.setRole("PATIENT");
        patient2.setPatientCode("PAT_P2_" + (now % 10000));
        patient2 = userRepository.save(patient2);

        // 5. Patient 3 (Linked to Caregiver B only)
        patient3 = new User();
        patient3.setEmail("patient_3_" + now + "@test.com");
        patient3.setPassword("Pass1234!");
        patient3.setFullName("James T. Kirk");
        patient3.setPhone("+1-555-0105");
        patient3.setRole("PATIENT");
        patient3.setPatientCode("PAT_P3_" + (now % 10000));
        patient3 = userRepository.save(patient3);

        // Link Patient 1 & 2 to Caregiver A
        PatientCaregiver linkA1 = new PatientCaregiver();
        linkA1.setCaregiver(caregiverA);
        linkA1.setPatient(patient1);
        patientCaregiverRepository.save(linkA1);

        PatientCaregiver linkA2 = new PatientCaregiver();
        linkA2.setCaregiver(caregiverA);
        linkA2.setPatient(patient2);
        patientCaregiverRepository.save(linkA2);

        // Link Patient 3 to Caregiver B
        PatientCaregiver linkB3 = new PatientCaregiver();
        linkB3.setCaregiver(caregiverB);
        linkB3.setPatient(patient3);
        patientCaregiverRepository.save(linkB3);
    }

    private MockHttpSession createCaregiverSession(User caregiver) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", caregiver.getId());
        session.setAttribute("role", "CAREGIVER");
        session.setAttribute("fullName", caregiver.getFullName());
        return session;
    }

    // --- PART A: LOCATION ALERTS TESTS ---

    @Test
    @DisplayName("Caregiver should see location alerts across all linked patients")
    public void testCaregiverLocationAlertsAllLinkedPatients() {
        // Create an active OUTSIDE alert for Patient 1
        SafetyAlert alert1 = new SafetyAlert();
        alert1.setPatient(patient1);
        alert1.setStatus(SafetyStatus.OUTSIDE);
        alert1.setDistanceMeters(350.0);
        alert1.setRadiusMeters(200.0);
        alert1.setActive(true);
        safetyAlertRepository.save(alert1);

        // Create a resolved INSIDE alert for Patient 2
        SafetyAlert alert2 = new SafetyAlert();
        alert2.setPatient(patient2);
        alert2.setStatus(SafetyStatus.INSIDE);
        alert2.setDistanceMeters(80.0);
        alert2.setRadiusMeters(150.0);
        alert2.setActive(false);
        alert2.setResolvedAt(LocalDateTime.now());
        safetyAlertRepository.save(alert2);

        MockHttpSession session = createCaregiverSession(caregiverA);
        Model model = new ConcurrentModel();

        String view = dashboardController.caregiverLocationAlerts(null, session, model);
        assertEquals("caregiver/location-alerts", view);

        @SuppressWarnings("unchecked")
        List<CaregiverLocationAlertDto> alerts = (List<CaregiverLocationAlertDto>) model.getAttribute("alerts");
        assertNotNull(alerts);
        assertEquals(2, alerts.size());

        assertEquals(2, model.getAttribute("totalAlertsCount"));
        assertEquals(1L, model.getAttribute("activeAlertsCount"));
        assertEquals(1L, model.getAttribute("resolvedAlertsCount"));

        // Verify DTO fields and message mapping
        CaregiverLocationAlertDto first = alerts.get(0);
        assertNotNull(first.getPatientName());
        assertNotNull(first.getFormattedCreatedAt());
        assertNotNull(first.getMessage());
        assertTrue(first.getMessage().contains("outside the safe zone") || first.getMessage().contains("inside the configured safety zone"));

        @SuppressWarnings("unchecked")
        List<CaregiverPatientDto> patients = (List<CaregiverPatientDto>) model.getAttribute("patients");
        assertNotNull(patients);
        assertEquals(2, patients.size());
    }

    @Test
    @DisplayName("Caregiver can filter alerts by specific linked patient")
    public void testCaregiverLocationAlertsFilterBySpecificLinkedPatient() {
        SafetyAlert alert1 = new SafetyAlert();
        alert1.setPatient(patient1);
        alert1.setStatus(SafetyStatus.OUTSIDE);
        alert1.setDistanceMeters(400.0);
        alert1.setRadiusMeters(200.0);
        alert1.setActive(true);
        safetyAlertRepository.save(alert1);

        SafetyAlert alert2 = new SafetyAlert();
        alert2.setPatient(patient2);
        alert2.setStatus(SafetyStatus.OUTSIDE);
        alert2.setDistanceMeters(250.0);
        alert2.setRadiusMeters(100.0);
        alert2.setActive(true);
        safetyAlertRepository.save(alert2);

        MockHttpSession session = createCaregiverSession(caregiverA);
        Model model = new ConcurrentModel();

        // Filter specifically for Patient 1
        String view = dashboardController.caregiverLocationAlerts(patient1.getId(), session, model);
        assertEquals("caregiver/location-alerts", view);

        @SuppressWarnings("unchecked")
        List<CaregiverLocationAlertDto> alerts = (List<CaregiverLocationAlertDto>) model.getAttribute("alerts");
        assertNotNull(alerts);
        assertEquals(1, alerts.size());
        assertEquals(patient1.getId(), alerts.get(0).getPatientId());
        assertEquals(patient1.getId(), model.getAttribute("selectedPatientId"));
    }

    @Test
    @DisplayName("Patient isolation: Caregiver A never sees alerts for patients linked only to Caregiver B")
    public void testPatientIsolationAcrossCaregivers() {
        // Alert for Caregiver B's patient (Patient 3)
        SafetyAlert alertB = new SafetyAlert();
        alertB.setPatient(patient3);
        alertB.setStatus(SafetyStatus.OUTSIDE);
        alertB.setDistanceMeters(600.0);
        alertB.setRadiusMeters(200.0);
        alertB.setActive(true);
        safetyAlertRepository.save(alertB);

        // Caregiver A views alerts
        MockHttpSession sessionA = createCaregiverSession(caregiverA);
        Model modelA = new ConcurrentModel();

        String viewA = dashboardController.caregiverLocationAlerts(null, sessionA, modelA);
        assertEquals("caregiver/location-alerts", viewA);

        @SuppressWarnings("unchecked")
        List<CaregiverLocationAlertDto> alertsA = (List<CaregiverLocationAlertDto>) modelA.getAttribute("alerts");
        assertNotNull(alertsA);
        assertTrue(alertsA.isEmpty(), "Caregiver A must NOT see alerts for Patient 3 linked to Caregiver B");
        assertEquals(0, modelA.getAttribute("totalAlertsCount"));
    }

    @Test
    @DisplayName("Caregiver requesting alerts for an unlinked patient is rejected with 403 FORBIDDEN")
    public void testUnauthorizedCaregiverCannotFilterByUnlinkedPatient() {
        MockHttpSession sessionA = createCaregiverSession(caregiverA);
        Model model = new ConcurrentModel();

        // Caregiver A attempts to access Patient 3 (linked to Caregiver B)
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            dashboardController.caregiverLocationAlerts(patient3.getId(), sessionA, model);
        });
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    @DisplayName("Unauthenticated or non-caregiver access to location-alerts redirects to login")
    public void testUnauthenticatedAccessRedirectsToLogin() {
        // 1. No session
        MockHttpSession emptySession = new MockHttpSession();
        assertEquals("redirect:/login", dashboardController.caregiverLocationAlerts(null, emptySession, new ConcurrentModel()));

        // 2. Patient session
        MockHttpSession patientSession = new MockHttpSession();
        patientSession.setAttribute("userId", patient1.getId());
        patientSession.setAttribute("role", "PATIENT");
        assertEquals("redirect:/login", dashboardController.caregiverLocationAlerts(null, patientSession, new ConcurrentModel()));
    }

    @Test
    @DisplayName("Empty alert history displays empty state safely with zero counts")
    public void testEmptyAlertHistoryHandledGracefully() {
        MockHttpSession session = createCaregiverSession(caregiverA);
        Model model = new ConcurrentModel();

        String view = dashboardController.caregiverLocationAlerts(null, session, model);
        assertEquals("caregiver/location-alerts", view);

        @SuppressWarnings("unchecked")
        List<CaregiverLocationAlertDto> alerts = (List<CaregiverLocationAlertDto>) model.getAttribute("alerts");
        assertNotNull(alerts);
        assertTrue(alerts.isEmpty());
        assertEquals(0, model.getAttribute("totalAlertsCount"));
        assertEquals(0L, model.getAttribute("activeAlertsCount"));
        assertEquals(0L, model.getAttribute("resolvedAlertsCount"));
    }

    // --- PART B: REAL PATIENT ACTIVITY STATUS TESTS ---

    @Test
    @DisplayName("/api/caregiver/patients derives real activity timestamp and title from activity logs")
    public void testApiCaregiverPatientsWithRealActivityStatus() {
        // Patient 1 has an activity log
        ActivityLog log = new ActivityLog();
        log.setPatient(patient1);
        log.setActivityType(ActivityType.MEMORY_GAME_PLAYED);
        log.setTitle("Completed Memory Match");
        log.setDescription("Completed Level 2 in 10 moves");
        activityLogRepository.save(log);

        MockHttpSession session = createCaregiverSession(caregiverA);
        ResponseEntity<List<Map<String, String>>> response = caregiverApiController.getLinkedPatients(session);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<Map<String, String>> patients = response.getBody();
        assertNotNull(patients);
        assertEquals(2, patients.size());

        // Find Patient 1 in the response
        Map<String, String> p1Data = patients.stream()
                .filter(p -> p.get("id").equals(patient1.getId().toString()))
                .findFirst()
                .orElse(null);
        assertNotNull(p1Data);
        assertEquals(patient1.getFullName(), p1Data.get("name"));
        assertEquals(patient1.getPatientCode(), p1Data.get("code"));

        // Status must NOT be a static claim of online/Active, but reflect last activity timestamp
        assertTrue(p1Data.get("status").startsWith("Last active: "), "Status should display last active time");
        assertEquals("Completed Memory Match", p1Data.get("lastActivity"));
        assertNotNull(p1Data.get("lastActivityTime"));
        assertFalse(p1Data.get("lastActivityTime").isBlank());
    }

    @Test
    @DisplayName("/api/caregiver/patients handles patients with no activity history safely without false claims")
    public void testApiCaregiverPatientsWithNoActivityHistory() {
        // Neither Patient 1 nor 2 has any activity logs
        MockHttpSession session = createCaregiverSession(caregiverA);
        ResponseEntity<List<Map<String, String>>> response = caregiverApiController.getLinkedPatients(session);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<Map<String, String>> patients = response.getBody();
        assertNotNull(patients);
        assertEquals(2, patients.size());

        for (Map<String, String> pData : patients) {
            assertEquals("No activity recorded", pData.get("status"));
            assertEquals("No activity yet", pData.get("lastActivity"));
            assertEquals("", pData.get("lastActivityTime"));
            assertEquals("No activity yet", pData.get("lastActivityDescription"));
        }
    }

    @Test
    @DisplayName("/api/caregiver/patients enforces caregiver authentication and role access")
    public void testApiCaregiverPatientsSecurity() {
        // 1. Unauthenticated request
        MockHttpSession emptySession = new MockHttpSession();
        assertEquals(401, caregiverApiController.getLinkedPatients(emptySession).getStatusCode().value());

        // 2. Patient attempting to access caregiver patients API
        MockHttpSession patientSession = new MockHttpSession();
        patientSession.setAttribute("userId", patient1.getId());
        patientSession.setAttribute("role", "PATIENT");
        assertEquals(403, caregiverApiController.getLinkedPatients(patientSession).getStatusCode().value());

        // 3. Caregiver B only receives Patient 3, not Patient 1 or 2
        MockHttpSession sessionB = createCaregiverSession(caregiverB);
        ResponseEntity<List<Map<String, String>>> responseB = caregiverApiController.getLinkedPatients(sessionB);
        assertEquals(HttpStatus.OK, responseB.getStatusCode());
        List<Map<String, String>> patientsB = responseB.getBody();
        assertNotNull(patientsB);
        assertEquals(1, patientsB.size());
        assertEquals(patient3.getId().toString(), patientsB.get(0).get("id"));
    }
}
