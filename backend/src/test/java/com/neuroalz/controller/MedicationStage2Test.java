package com.neuroalz.controller;

import com.neuroalz.dto.MedicationLogResponse;
import com.neuroalz.entity.Medication;
import com.neuroalz.entity.MedicationFrequency;
import com.neuroalz.entity.MedicationLog;
import com.neuroalz.entity.MedicationLogStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.MedicationLogRepository;
import com.neuroalz.repository.MedicationRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.MedicationReminderService;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class MedicationStage2Test {

    @Autowired
    private MedicationReminderService reminderService;

    @Autowired
    private MedicationLogController logController;

    @Autowired
    private MedicationController medController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private MedicationRepository medicationRepository;

    @Autowired
    private MedicationLogRepository medicationLogRepository;

    @Autowired
    private UserService userService;

    private User patient;
    private User caregiver;
    private User unlinkedCaregiver;
    private User anotherPatient;

    @BeforeEach
    public void setup() {
        patientCaregiverRepository.deleteAll();
        medicationLogRepository.deleteAll();
        medicationRepository.deleteAll();

        long salt = System.currentTimeMillis();

        patient = new User();
        patient.setFullName("Patient 1");
        patient.setEmail("p1_" + salt + "@test.com");
        patient.setPassword("pass");
        patient.setRole("PATIENT");
        userService.registerUser(patient);

        anotherPatient = new User();
        anotherPatient.setFullName("Patient 2");
        anotherPatient.setEmail("p2_" + salt + "@test.com");
        anotherPatient.setPassword("pass");
        anotherPatient.setRole("PATIENT");
        userService.registerUser(anotherPatient);

        caregiver = new User();
        caregiver.setFullName("Caregiver 1");
        caregiver.setEmail("c1_" + salt + "@test.com");
        caregiver.setPassword("pass");
        caregiver.setRole("CAREGIVER");
        userService.registerUser(caregiver);

        unlinkedCaregiver = new User();
        unlinkedCaregiver.setFullName("Caregiver 2");
        unlinkedCaregiver.setEmail("c2_" + salt + "@test.com");
        unlinkedCaregiver.setPassword("pass");
        unlinkedCaregiver.setRole("CAREGIVER");
        userService.registerUser(unlinkedCaregiver);

        patientCaregiverService.linkPatientToCaregiver(patient, caregiver);
    }

    private MockHttpSession getSession(User user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", user.getId());
        session.setAttribute("role", user.getRole());
        return session;
    }

    private Medication createMedication(MedicationFrequency freq, LocalTime time, boolean active) {
        Medication med = new Medication();
        med.setPatient(patient);
        med.setName("Test Med");
        med.setDosage("10mg");
        med.setFrequency(freq);
        med.setReminderTime(time);
        med.setActive(active);
        return medicationRepository.save(med);
    }

    @Test
    public void test1_DailyReminderCreation() {
        createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.of(8, 0), true);
        reminderService.processReminders();
        
        List<MedicationLog> logs = medicationLogRepository.findAll();
        assertEquals(1, logs.size());
        assertEquals(LocalTime.of(8, 0), logs.get(0).getScheduledTime());
    }

    @Test
    public void test2_TwiceDailyReminderCreation() {
        createMedication(MedicationFrequency.TWICE_DAILY, LocalTime.of(8, 0), true);
        reminderService.processReminders();
        
        List<MedicationLog> logs = medicationLogRepository.findAll();
        assertEquals(2, logs.size());
        assertTrue(logs.stream().anyMatch(l -> l.getScheduledTime().equals(LocalTime.of(8, 0))));
        assertTrue(logs.stream().anyMatch(l -> l.getScheduledTime().equals(LocalTime.of(20, 0))));
    }

    @Test
    public void test3_ThreeTimesDailyReminderCreation() {
        createMedication(MedicationFrequency.THREE_TIMES_DAILY, LocalTime.of(6, 0), true);
        reminderService.processReminders();
        
        List<MedicationLog> logs = medicationLogRepository.findAll();
        assertEquals(3, logs.size());
        assertTrue(logs.stream().anyMatch(l -> l.getScheduledTime().equals(LocalTime.of(6, 0))));
        assertTrue(logs.stream().anyMatch(l -> l.getScheduledTime().equals(LocalTime.of(14, 0))));
        assertTrue(logs.stream().anyMatch(l -> l.getScheduledTime().equals(LocalTime.of(22, 0))));
    }

    @Test
    public void test4_AsNeededCreatesNoAutomaticReminder() {
        createMedication(MedicationFrequency.AS_NEEDED, null, true);
        reminderService.processReminders();
        
        List<MedicationLog> logs = medicationLogRepository.findAll();
        assertEquals(0, logs.size());
    }

    @Test
    public void test5_InactiveMedicationCreatesNoReminder() {
        createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.of(8, 0), false);
        reminderService.processReminders();
        
        List<MedicationLog> logs = medicationLogRepository.findAll();
        assertEquals(0, logs.size());
    }

    @Test
    public void test6_DuplicatePrevention() {
        createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.of(8, 0), true);
        reminderService.processReminders();
        reminderService.processReminders(); // Should not create duplicates
        
        List<MedicationLog> logs = medicationLogRepository.findAll();
        assertEquals(1, logs.size());
    }
    
    @Test
    public void test19_SchedulerDoesNotCreateDuplicates() {
        test6_DuplicatePrevention();
    }

    @Test
    public void test7_TakeMedication() {
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.now().minusMinutes(30), true);
        reminderService.processReminders();
        
        MedicationLog log = medicationLogRepository.findAll().get(0);
        
        ResponseEntity<?> resp = logController.markTaken(log.getId(), getSession(patient));
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        
        MedicationLog updated = medicationLogRepository.findById(log.getId()).get();
        assertEquals(MedicationLogStatus.TAKEN, updated.getStatus());
        assertNotNull(updated.getRespondedAt());
    }

    @Test
    public void test8_SkipMedication() {
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.now().minusMinutes(30), true);
        reminderService.processReminders();
        
        MedicationLog log = medicationLogRepository.findAll().get(0);
        
        ResponseEntity<?> resp = logController.markSkipped(log.getId(), getSession(patient));
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        
        MedicationLog updated = medicationLogRepository.findById(log.getId()).get();
        assertEquals(MedicationLogStatus.PENDING, updated.getStatus()); // Should remain pending
        assertNotNull(updated.getNextReminderAt());
        assertTrue(updated.getNextReminderAt().isAfter(LocalDateTime.now().plusMinutes(19))); // About 20 mins
    }
    
    @Test
    public void test20_SkipReReminder() {
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.now().minusMinutes(30), true);
        reminderService.processReminders();
        MedicationLog log = medicationLogRepository.findAll().get(0);
        
        // Skip first time
        logController.markSkipped(log.getId(), getSession(patient));
        
        // Simulate time passing (advance nextReminderAt to past)
        log = medicationLogRepository.findById(log.getId()).get();
        log.setNextReminderAt(LocalDateTime.now().minusMinutes(1));
        medicationLogRepository.save(log);
        
        // Skip second time
        ResponseEntity<?> resp2 = logController.markSkipped(log.getId(), getSession(patient));
        assertEquals(HttpStatus.OK, resp2.getStatusCode());
        
        MedicationLog updated = medicationLogRepository.findById(log.getId()).get();
        assertEquals(MedicationLogStatus.PENDING, updated.getStatus());
        assertTrue(updated.getNextReminderAt().isAfter(LocalDateTime.now().plusMinutes(19)));
    }

    @Test
    public void test9_CannotTakeBeforeScheduledTime() {
        LocalTime safeFutureTime = LocalTime.now().plusMinutes(5);
        if (safeFutureTime.isBefore(LocalTime.now())) { safeFutureTime = LocalTime.MAX; }
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, safeFutureTime, true);
        reminderService.processReminders();
        
        MedicationLog log = medicationLogRepository.findAll().get(0);
        
        ResponseEntity<?> resp = logController.markTaken(log.getId(), getSession(patient));
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
    }

    @Test
    public void test10_CannotSkipBeforeScheduledTime() {
        LocalTime safeFutureTime = LocalTime.now().plusMinutes(5);
        if (safeFutureTime.isBefore(LocalTime.now())) { safeFutureTime = LocalTime.MAX; }
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, safeFutureTime, true);
        reminderService.processReminders();
        
        MedicationLog log = medicationLogRepository.findAll().get(0);
        
        ResponseEntity<?> resp = logController.markSkipped(log.getId(), getSession(patient));
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
    }

    @Test
    public void test11_CannotModifyTaken() {
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.now().minusMinutes(30), true);
        reminderService.processReminders();
        
        MedicationLog log = medicationLogRepository.findAll().get(0);
        logController.markTaken(log.getId(), getSession(patient));
        
        ResponseEntity<?> resp = logController.markSkipped(log.getId(), getSession(patient));
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
    }

    @Test
    public void test12_CanTakeAfterSkip() {
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.now().minusMinutes(30), true);
        reminderService.processReminders();
        
        MedicationLog log = medicationLogRepository.findAll().get(0);
        logController.markSkipped(log.getId(), getSession(patient));
        
        // Simulate time passing (advance nextReminderAt to past)
        log = medicationLogRepository.findById(log.getId()).get();
        log.setNextReminderAt(LocalDateTime.now().minusMinutes(1));
        medicationLogRepository.save(log);
        
        ResponseEntity<?> resp = logController.markTaken(log.getId(), getSession(patient));
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        
        MedicationLog updated = medicationLogRepository.findById(log.getId()).get();
        assertEquals(MedicationLogStatus.TAKEN, updated.getStatus());
    }

    @Test
    public void test13_MissedAfterResponseWindow() {
        // Create log manually to bypass LocalTime.now() limitations for window testing
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.now(), true);
        
        MedicationLog log = new MedicationLog();
        log.setPatient(patient);
        log.setMedication(med);
        log.setScheduledDate(LocalDate.now());
        log.setScheduledTime(LocalTime.now().minusHours(3)); // 3 hours ago, window is 2 hrs
        log.setStatus(MedicationLogStatus.PENDING);
        medicationLogRepository.save(log);
        
        reminderService.processReminders();
        
        MedicationLog updated = medicationLogRepository.findById(log.getId()).get();
        assertEquals(MedicationLogStatus.MISSED, updated.getStatus());
    }

    @Test
    public void test14_SecurityPatientCannotAccessAnotherPatientsLogs() {
        ResponseEntity<?> resp = logController.getTodayLogs(patient.getId(), getSession(anotherPatient));
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
    }

    @Test
    public void test15_SecurityCaregiverCannotAccessUnlinkedPatientsLogs() {
        ResponseEntity<?> resp = logController.getLogHistory(patient.getId(), getSession(unlinkedCaregiver));
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
    }

    @Test
    public void test16_LinkedCaregiverCanAccessPatientHistory() {
        ResponseEntity<?> resp = logController.getLogHistory(patient.getId(), getSession(caregiver));
        assertEquals(HttpStatus.OK, resp.getStatusCode());
    }

    @Test
    public void test17_PatientCanAccessOwnHistory() {
        ResponseEntity<?> resp = logController.getLogHistory(patient.getId(), getSession(patient));
        assertEquals(HttpStatus.OK, resp.getStatusCode());
    }

    @Test
    public void test18_DeletedMedicationDoesNotCorruptHistoricalLogs() {
        Medication med = createMedication(MedicationFrequency.ONCE_DAILY, LocalTime.now(), true);
        reminderService.processReminders();
        
        MedicationLog log = medicationLogRepository.findAll().get(0);
        
        // Delete via controller
        medController.deleteMedication(med.getId(), getSession(caregiver));
        
        // Log should still exist but medication reference should be null
        MedicationLog updated = medicationLogRepository.findById(log.getId()).get();
        assertNull(updated.getMedication());
        assertEquals("Test Med", updated.getMedicationNameSnapshot());
        
        // Should successfully map to DTO without throwing NPE
        List<MedicationLogResponse> history = reminderService.getPatientLogHistory(patient.getId());
        assertEquals(1, history.size());
        assertEquals("Test Med", history.get(0).getMedicationName());
    }
}
