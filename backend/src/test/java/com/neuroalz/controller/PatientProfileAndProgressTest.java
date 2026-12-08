package com.neuroalz.controller;

import com.neuroalz.entity.*;
import com.neuroalz.repository.ActivityLogRepository;
import com.neuroalz.repository.MedicationLogRepository;
import com.neuroalz.repository.MedicationRepository;
import com.neuroalz.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class PatientProfileAndProgressTest {

    @Autowired
    private DashboardController dashboardController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MedicationRepository medicationRepository;

    @Autowired
    private MedicationLogRepository medicationLogRepository;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    private User primaryPatient;
    private User otherPatient;
    private User caregiverUser;

    @BeforeEach
    public void setup() {
        activityLogRepository.deleteAll();
        medicationLogRepository.deleteAll();
        medicationRepository.deleteAll();

        // Primary Patient
        primaryPatient = new User();
        primaryPatient.setEmail("patient_prof_1_" + System.currentTimeMillis() + "@test.com");
        primaryPatient.setPassword("SecretPass123!");
        primaryPatient.setFullName("John Doe");
        primaryPatient.setPhone("+1-555-0101");
        primaryPatient.setRole("PATIENT");
        primaryPatient.setPatientCode("PAT_P1_" + (System.currentTimeMillis() % 10000));
        primaryPatient = userRepository.save(primaryPatient);

        // Other Patient (for data isolation testing)
        otherPatient = new User();
        otherPatient.setEmail("patient_prof_2_" + System.currentTimeMillis() + "@test.com");
        otherPatient.setPassword("SecretPass123!");
        otherPatient.setFullName("Jane Smith");
        otherPatient.setPhone("+1-555-0202");
        otherPatient.setRole("PATIENT");
        otherPatient.setPatientCode("PAT_P2_" + (System.currentTimeMillis() % 10000));
        otherPatient = userRepository.save(otherPatient);

        // Caregiver User
        caregiverUser = new User();
        caregiverUser.setEmail("caregiver_prof_" + System.currentTimeMillis() + "@test.com");
        caregiverUser.setPassword("SecretPass123!");
        caregiverUser.setFullName("Dr. Robert");
        caregiverUser.setRole("CAREGIVER");
        caregiverUser = userRepository.save(caregiverUser);
    }

    // --- PATIENT PROFILE TESTS ---

    @Test
    @DisplayName("Patient profile requires authentication")
    void testPatientProfileUnauthenticatedRedirectsToLogin() {
        Model model = new ConcurrentModel();
        assertEquals("redirect:/login", dashboardController.patientProfile(null, model));

        MockHttpSession emptySession = new MockHttpSession();
        assertEquals("redirect:/login", dashboardController.patientProfile(emptySession, model));
    }

    @Test
    @DisplayName("Caregiver role cannot access patient profile")
    void testPatientProfileCaregiverRoleForbidden() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", caregiverUser.getId());
        session.setAttribute("role", "CAREGIVER");
        Model model = new ConcurrentModel();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                dashboardController.patientProfile(session, model)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    @DisplayName("Authenticated patient loads profile with existing details")
    void testPatientProfileLoadsModelSuccessfully() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", primaryPatient.getId());
        session.setAttribute("role", "PATIENT");
        Model model = new ConcurrentModel();

        String view = dashboardController.patientProfile(session, model);
        assertEquals("patient/profile", view);
        assertEquals(primaryPatient.getFullName(), model.getAttribute("fullName"));
        assertEquals(primaryPatient.getEmail(), model.getAttribute("email"));
        assertEquals(primaryPatient.getPhone(), model.getAttribute("phone"));
        assertEquals(primaryPatient.getPatientCode(), model.getAttribute("patientCode"));
        assertEquals("PATIENT", model.getAttribute("role"));
        assertNotNull(model.getAttribute("formattedCreatedAt"));
    }

    @Test
    @DisplayName("Patient can safely update phone number and name")
    void testUpdatePatientProfileSafeFields() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", primaryPatient.getId());
        session.setAttribute("role", "PATIENT");
        session.setAttribute("fullName", primaryPatient.getFullName());
        Model model = new ConcurrentModel();

        String view = dashboardController.updatePatientProfile("Johnathan Doe", "+1-555-9999", session, model);
        assertEquals("patient/profile", view);
        assertEquals("Profile updated successfully.", model.getAttribute("success"));

        // Verify in database
        User updated = userRepository.findById(primaryPatient.getId()).orElseThrow();
        assertEquals("Johnathan Doe", updated.getFullName());
        assertEquals("+1-555-9999", updated.getPhone());

        // Verify session updated
        assertEquals("Johnathan Doe", session.getAttribute("fullName"));

        // Verify protected fields remained unchanged
        assertEquals(primaryPatient.getEmail(), updated.getEmail());
        assertEquals(primaryPatient.getRole(), updated.getRole());
        assertEquals(primaryPatient.getPatientCode(), updated.getPatientCode());
        assertEquals(primaryPatient.getPassword(), updated.getPassword());
    }

    @Test
    @DisplayName("Validation fails when updating profile with invalid phone or empty name")
    void testUpdatePatientProfileValidationErrors() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", primaryPatient.getId());
        session.setAttribute("role", "PATIENT");
        Model model = new ConcurrentModel();

        // 1. Empty name
        String viewEmptyName = dashboardController.updatePatientProfile("   ", "+1-555-0101", session, model);
        assertEquals("patient/profile", viewEmptyName);
        assertNotNull(model.getAttribute("error"));
        assertTrue(model.getAttribute("error").toString().contains("Full name cannot be empty"));

        // 2. Invalid phone format (letters)
        model = new ConcurrentModel();
        String viewBadPhone = dashboardController.updatePatientProfile("John Doe", "NOT-A-PHONE-NUMBER", session, model);
        assertEquals("patient/profile", viewBadPhone);
        assertNotNull(model.getAttribute("error"));
        assertTrue(model.getAttribute("error").toString().contains("invalid characters"));

        // 3. Phone exceeding 20 chars
        model = new ConcurrentModel();
        String viewLongPhone = dashboardController.updatePatientProfile("John Doe", "+1-555-0101-2222-3333-4444", session, model);
        assertEquals("patient/profile", viewLongPhone);
        assertNotNull(model.getAttribute("error"));
        assertTrue(model.getAttribute("error").toString().contains("exceed 20 characters"));
    }

    // --- PATIENT PROGRESS TESTS ---

    @Test
    @DisplayName("Patient progress requires authentication")
    void testPatientProgressUnauthenticatedRedirectsToLogin() {
        Model model = new ConcurrentModel();
        assertEquals("redirect:/login", dashboardController.patientProgress(null, model));

        MockHttpSession emptySession = new MockHttpSession();
        assertEquals("redirect:/login", dashboardController.patientProgress(emptySession, model));
    }

    @Test
    @DisplayName("Caregiver role cannot access patient progress")
    void testPatientProgressCaregiverRoleForbidden() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", caregiverUser.getId());
        session.setAttribute("role", "CAREGIVER");
        Model model = new ConcurrentModel();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                dashboardController.patientProgress(session, model)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    @DisplayName("Patient progress handles empty/absent data gracefully without inventing scores")
    void testPatientProgressEmptyDataHandledGracefully() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", primaryPatient.getId());
        session.setAttribute("role", "PATIENT");
        Model model = new ConcurrentModel();

        String view = dashboardController.patientProgress(session, model);
        assertEquals("patient/progress", view);

        assertEquals(0L, model.getAttribute("medicationsTaken"));
        assertEquals(0L, model.getAttribute("medicationsSkipped"));
        assertEquals(0L, model.getAttribute("medicationsMissed"));
        assertEquals(0, model.getAttribute("totalMedicationLogs"));
        assertEquals(0, model.getAttribute("adherencePercent"));
        assertEquals(0L, model.getAttribute("gamesPlayedCount"));

        @SuppressWarnings("unchecked")
        List<?> recentMeds = (List<?>) model.getAttribute("recentMedLogs");
        assertNotNull(recentMeds);
        assertTrue(recentMeds.isEmpty());

        @SuppressWarnings("unchecked")
        List<?> recentActs = (List<?>) model.getAttribute("recentActivities");
        assertNotNull(recentActs);
        assertTrue(recentActs.isEmpty());
    }

    @Test
    @DisplayName("Patient progress calculates real medication metrics and scopes to authenticated patient")
    void testPatientProgressCalculatesMetricsAndDataIsolation() {
        // Create medications
        Medication med1 = new Medication();
        med1.setPatient(primaryPatient);
        med1.setName("Donepezil");
        med1.setDosage("5mg");
        med1.setFrequency(MedicationFrequency.ONCE_DAILY);
        med1.setReminderTime(LocalTime.of(9, 0));
        med1 = medicationRepository.save(med1);

        // Primary patient logs: 2 TAKEN, 1 SKIPPED (Total 3, Adherence = 2/3 = 67%)
        MedicationLog log1 = new MedicationLog();
        log1.setPatient(primaryPatient);
        log1.setMedication(med1);
        log1.setScheduledDate(LocalDate.now());
        log1.setScheduledTime(LocalTime.of(9, 0));
        log1.setStatus(MedicationLogStatus.TAKEN);
        medicationLogRepository.save(log1);

        MedicationLog log2 = new MedicationLog();
        log2.setPatient(primaryPatient);
        log2.setMedication(med1);
        log2.setScheduledDate(LocalDate.now().minusDays(1));
        log2.setScheduledTime(LocalTime.of(9, 0));
        log2.setStatus(MedicationLogStatus.TAKEN);
        medicationLogRepository.save(log2);

        MedicationLog log3 = new MedicationLog();
        log3.setPatient(primaryPatient);
        log3.setMedication(med1);
        log3.setScheduledDate(LocalDate.now().minusDays(2));
        log3.setScheduledTime(LocalTime.of(9, 0));
        log3.setStatus(MedicationLogStatus.SKIPPED);
        medicationLogRepository.save(log3);

        // Other patient log: 1 MISSED (Must NOT bleed into Primary Patient's metrics)
        MedicationLog otherLog = new MedicationLog();
        otherLog.setPatient(otherPatient);
        otherLog.setMedication(med1);
        otherLog.setScheduledDate(LocalDate.now());
        otherLog.setScheduledTime(LocalTime.of(9, 0));
        otherLog.setStatus(MedicationLogStatus.MISSED);
        medicationLogRepository.save(otherLog);

        // Activity log for primary patient
        ActivityLog act = new ActivityLog();
        act.setPatient(primaryPatient);
        act.setActivityType(ActivityType.MEDICATION_TAKEN);
        act.setTitle("Medication Taken");
        act.setDescription("Donepezil 5mg");
        activityLogRepository.save(act);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", primaryPatient.getId());
        session.setAttribute("role", "PATIENT");
        Model model = new ConcurrentModel();

        dashboardController.patientProgress(session, model);

        assertEquals(2L, model.getAttribute("medicationsTaken"));
        assertEquals(1L, model.getAttribute("medicationsSkipped"));
        assertEquals(0L, model.getAttribute("medicationsMissed"), "Other patient's missed log must not count");
        assertEquals(3, model.getAttribute("totalMedicationLogs"));
        assertEquals(67, model.getAttribute("adherencePercent")); // 2 / 3 * 100 = 66.67% -> 67%

        @SuppressWarnings("unchecked")
        List<?> recentActs = (List<?>) model.getAttribute("recentActivities");
        assertEquals(1, recentActs.size());
    }
}
