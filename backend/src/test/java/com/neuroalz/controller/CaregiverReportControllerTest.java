package com.neuroalz.controller;

import com.neuroalz.dto.PatientReportDto;
import com.neuroalz.entity.*;
import com.neuroalz.repository.*;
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
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class CaregiverReportControllerTest {

    @Autowired
    private CaregiverReportController caregiverReportController;

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private MedicationRepository medicationRepository;

    @Autowired
    private MedicationLogRepository medicationLogRepository;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private ConversationMemoryRepository conversationMemoryRepository;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private GeofenceRepository geofenceRepository;

    @Autowired
    private SafetyAlertRepository safetyAlertRepository;

    @Autowired
    private PatientLocationRepository patientLocationRepository;

    @Autowired
    private FaceReferenceRepository faceReferenceRepository;

    private User linkedPatient;
    private User unlinkedPatient;
    private User authorizedCaregiver;
    private User unauthorizedCaregiver;

    @BeforeEach
    public void setup() {
        patientLocationRepository.deleteAll();
        safetyAlertRepository.deleteAll();
        geofenceRepository.deleteAll();
        conversationMemoryRepository.deleteAll();
        faceReferenceRepository.deleteAll();
        personRepository.deleteAll();
        activityLogRepository.deleteAll();
        medicationLogRepository.deleteAll();
        medicationRepository.deleteAll();
        patientCaregiverRepository.deleteAll();

        long salt = System.currentTimeMillis();

        linkedPatient = new User();
        linkedPatient.setFullName("Linked Patient");
        linkedPatient.setEmail("linked_pat_" + salt + "@test.com");
        linkedPatient.setPassword("pass");
        linkedPatient.setRole("PATIENT");
        userService.registerUser(linkedPatient);

        unlinkedPatient = new User();
        unlinkedPatient.setFullName("Unlinked Patient");
        unlinkedPatient.setEmail("unlinked_pat_" + salt + "@test.com");
        unlinkedPatient.setPassword("pass");
        unlinkedPatient.setRole("PATIENT");
        userService.registerUser(unlinkedPatient);

        authorizedCaregiver = new User();
        authorizedCaregiver.setFullName("Authorized Caregiver");
        authorizedCaregiver.setEmail("auth_cg_" + salt + "@test.com");
        authorizedCaregiver.setPassword("pass");
        authorizedCaregiver.setRole("CAREGIVER");
        userService.registerUser(authorizedCaregiver);

        unauthorizedCaregiver = new User();
        unauthorizedCaregiver.setFullName("Unauthorized Caregiver");
        unauthorizedCaregiver.setEmail("unauth_cg_" + salt + "@test.com");
        unauthorizedCaregiver.setPassword("pass");
        unauthorizedCaregiver.setRole("CAREGIVER");
        userService.registerUser(unauthorizedCaregiver);

        // Link authorizedCaregiver to linkedPatient only
        patientCaregiverService.linkPatientToCaregiver(linkedPatient, authorizedCaregiver);
    }

    // 1. Caregiver access to linked patient report page
    @Test
    public void testCaregiverAccessToLinkedPatientReportPage() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");
        session.setAttribute("fullName", authorizedCaregiver.getFullName());

        Model model = new ConcurrentModel();
        String view = caregiverReportController.showReportsPage(linkedPatient.getId(), 7, session, model);

        assertEquals("caregiver/reports", view);
        assertTrue(model.containsAttribute("report"));
        assertTrue(model.containsAttribute("patients"));
        assertEquals(linkedPatient.getId(), model.getAttribute("selectedPatientId"));
        assertEquals(7, model.getAttribute("days"));
    }

    // 2. Rejection of access to unlinked patient report page
    @Test
    public void testRejectionOfAccessToUnlinkedPatientReportPage() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        Model model = new ConcurrentModel();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            caregiverReportController.showReportsPage(unlinkedPatient.getId(), 7, session, model);
        });

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Patient is not linked"));
    }

    // 3. Rejection of unauthorized patient access to report page
    @Test
    public void testRejectionOfUnauthorizedPatientAccessReportPage() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", linkedPatient.getId());
        session.setAttribute("role", "PATIENT");

        Model model = new ConcurrentModel();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            caregiverReportController.showReportsPage(linkedPatient.getId(), 7, session, model);
        });

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Patients cannot access caregiver reports"));
    }

    // 4. Unauthenticated access redirects to login
    @Test
    public void testUnauthenticatedAccessRedirectsToLogin() {
        MockHttpSession session = new MockHttpSession();
        Model model = new ConcurrentModel();

        String view = caregiverReportController.showReportsPage(linkedPatient.getId(), 7, session, model);
        assertEquals("redirect:/login", view);
    }

    // 5. API: Caregiver access linked patient with 7-day and 30-day filters
    @Test
    public void testApiCaregiverAccessLinkedPatient_7And30Days() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        // 7 days
        ResponseEntity<?> resp7 = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.OK, resp7.getStatusCode());
        assertTrue(resp7.getBody() instanceof PatientReportDto);
        PatientReportDto dto7 = (PatientReportDto) resp7.getBody();
        assertEquals(7, dto7.getDays());
        assertEquals(linkedPatient.getId(), dto7.getPatientId());
        assertEquals(LocalDate.now(), dto7.getEndDate());
        assertEquals(LocalDate.now().minusDays(6), dto7.getStartDate());

        // 30 days
        ResponseEntity<?> resp30 = caregiverReportController.getReportData(linkedPatient.getId(), 30, null, null, session);
        assertEquals(HttpStatus.OK, resp30.getStatusCode());
        PatientReportDto dto30 = (PatientReportDto) resp30.getBody();
        assertEquals(30, dto30.getDays());
        assertEquals(LocalDate.now().minusDays(29), dto30.getStartDate());
    }

    // 6. API: Rejection of unlinked patient
    @Test
    public void testApiRejectionOfUnlinkedPatient() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", unauthorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        ResponseEntity<?> resp = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
    }

    // 7. API: Rejection of patient role
    @Test
    public void testApiRejectionOfPatientRole() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", linkedPatient.getId());
        session.setAttribute("role", "PATIENT");

        ResponseEntity<?> resp = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
    }

    // 8. API: Date-range validation
    @Test
    public void testApiDateRangeValidation() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        // Invalid days <= 0
        ResponseEntity<?> respNegative = caregiverReportController.getReportData(linkedPatient.getId(), -5, null, null, session);
        assertEquals(HttpStatus.BAD_REQUEST, respNegative.getStatusCode());

        // Invalid days > 365
        ResponseEntity<?> respTooLarge = caregiverReportController.getReportData(linkedPatient.getId(), 400, null, null, session);
        assertEquals(HttpStatus.BAD_REQUEST, respTooLarge.getStatusCode());

        // Start date after end date
        ResponseEntity<?> respInverted = caregiverReportController.getReportData(
                linkedPatient.getId(), 0, LocalDate.now(), LocalDate.now().minusDays(5), session);
        assertEquals(HttpStatus.BAD_REQUEST, respInverted.getStatusCode());

        // End date in future
        ResponseEntity<?> respFuture = caregiverReportController.getReportData(
                linkedPatient.getId(), 0, LocalDate.now(), LocalDate.now().plusDays(2), session);
        assertEquals(HttpStatus.BAD_REQUEST, respFuture.getStatusCode());
    }

    // 9. Correct medication adherence calculations
    @Test
    public void testMedicationAdherenceCalculations() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        Medication med = new Medication();
        med.setName("Donepezil");
        med.setDosage("10mg");
        med.setFrequency(MedicationFrequency.ONCE_DAILY);
        med.setReminderTime(LocalTime.of(8, 0));
        med.setPatient(linkedPatient);
        med.setActive(true);
        medicationRepository.save(med);

        LocalDate today = LocalDate.now();

        // 7 TAKEN
        for (int i = 0; i < 7; i++) {
            MedicationLog log = new MedicationLog();
            log.setPatient(linkedPatient);
            log.setMedication(med);
            log.setMedicationNameSnapshot(med.getName());
            log.setDosageSnapshot(med.getDosage());
            log.setScheduledDate(today.minusDays(i));
            log.setScheduledTime(LocalTime.of(8, 0));
            log.setStatus(MedicationLogStatus.TAKEN);
            log.setRespondedAt(today.minusDays(i).atTime(8, 5));
            medicationLogRepository.save(log);
        }

        // 2 SKIPPED
        for (int i = 1; i <= 2; i++) {
            MedicationLog log = new MedicationLog();
            log.setPatient(linkedPatient);
            log.setMedication(med);
            log.setMedicationNameSnapshot(med.getName());
            log.setDosageSnapshot(med.getDosage());
            log.setScheduledDate(today.minusDays(i));
            log.setScheduledTime(LocalTime.of(12, 0));
            log.setStatus(MedicationLogStatus.SKIPPED);
            log.setRespondedAt(today.minusDays(i).atTime(12, 10));
            medicationLogRepository.save(log);
        }

        // 1 MISSED
        MedicationLog missedLog = new MedicationLog();
        missedLog.setPatient(linkedPatient);
        missedLog.setMedication(med);
        missedLog.setMedicationNameSnapshot(med.getName());
        missedLog.setDosageSnapshot(med.getDosage());
        missedLog.setScheduledDate(today.minusDays(3));
        missedLog.setScheduledTime(LocalTime.of(20, 0));
        missedLog.setStatus(MedicationLogStatus.MISSED);
        medicationLogRepository.save(missedLog);

        ResponseEntity<?> resp = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        PatientReportDto dto = (PatientReportDto) resp.getBody();

        PatientReportDto.MedicationAdherenceReportDto medSection = dto.getMedicationAdherence();
        assertTrue(medSection.isHasData());
        assertEquals(10, medSection.getTotalScheduled());
        assertEquals(7, medSection.getTakenCount());
        assertEquals(2, medSection.getSkippedCount());
        assertEquals(1, medSection.getMissedCount());
        assertEquals(70.0, medSection.getAdherencePercentage());
        assertFalse(medSection.getRecentLogs().isEmpty());
    }

    // 10. Empty dataset handling
    @Test
    public void testEmptyDatasetHandling() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        ResponseEntity<?> resp = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        PatientReportDto dto = (PatientReportDto) resp.getBody();

        // Medication section
        assertFalse(dto.getMedicationAdherence().isHasData());
        assertEquals(0, dto.getMedicationAdherence().getTotalScheduled());
        assertNull(dto.getMedicationAdherence().getAdherencePercentage());
        assertTrue(dto.getMedicationAdherence().getStatusNote().contains("Insufficient data"));

        // Activity section
        assertFalse(dto.getActivitySummary().isHasData());
        assertEquals(0, dto.getActivitySummary().getTotalCount());
        assertTrue(dto.getActivitySummary().getRecentActivities().isEmpty());

        // Conversation section
        assertFalse(dto.getConversationSummary().isHasData());
        assertEquals(0, dto.getConversationSummary().getTotalConversations());

        // Safety section
        assertFalse(dto.getSafetySummary().isHasData());
        assertFalse(dto.getSafetySummary().isHasActiveAlert());
        assertEquals(0, dto.getSafetySummary().getSafetyZoneExits());
        assertEquals(0, dto.getSafetySummary().getSafetyZoneReturns());
    }

    // 11. Activity counts by type & strictly ignoring GPS telemetry coordinate updates
    @Test
    public void testActivityCountsAndNoGPSSpam() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        // Save real activities
        ActivityLog act1 = new ActivityLog();
        act1.setPatient(linkedPatient);
        act1.setActivityType(ActivityType.MEMORY_GAME_PLAYED);
        act1.setTitle("Memory Match completed");
        act1.setDescription("Score: 100%");
        activityLogRepository.save(act1);

        ActivityLog act2 = new ActivityLog();
        act2.setPatient(linkedPatient);
        act2.setActivityType(ActivityType.MEMORY_GAME_PLAYED);
        act2.setTitle("Sequence Recall completed");
        act2.setDescription("Level 4 reached");
        activityLogRepository.save(act2);

        ActivityLog act3 = new ActivityLog();
        act3.setPatient(linkedPatient);
        act3.setActivityType(ActivityType.LOGIN);
        act3.setTitle("Patient logged in");
        activityLogRepository.save(act3);

        // Add 50 GPS location coordinate updates in PatientLocation
        for (int i = 0; i < 50; i++) {
            PatientLocation loc = new PatientLocation();
            loc.setPatient(linkedPatient);
            loc.setLatitude(12.9716 + (i * 0.0001));
            loc.setLongitude(77.5946 + (i * 0.0001));
            patientLocationRepository.save(loc);
        }

        ResponseEntity<?> resp = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        PatientReportDto dto = (PatientReportDto) resp.getBody();

        // Exactly 3 activities, not 53!
        assertEquals(3, dto.getActivitySummary().getTotalCount());
        Map<String, Long> counts = dto.getActivitySummary().getCountsByType();
        assertEquals(2L, counts.get("MEMORY_GAME_PLAYED"));
        assertEquals(1L, counts.get("LOGIN"));
        assertNull(counts.get("PATIENT_LOCATION"));
    }

    // 12. Conversation and Main Summary without invented diagnosis
    @Test
    public void testConversationAndMainSummary() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        Person person = new Person();
        person.setPatient(linkedPatient);
        person.setName("Alice");
        person.setRelationship("Daughter");
        person.setMainSummary("Alice visited on the weekend. They enjoyed looking at old photographs.");
        personRepository.save(person);

        ConversationMemory memory = new ConversationMemory();
        memory.setPatient(linkedPatient);
        memory.setPerson(person);
        memory.setTranscription("Hello Mom, I bought some fresh fruit.");
        memory.setSummary("Alice brought fresh fruit and checked on mom.");
        conversationMemoryRepository.save(memory);

        ResponseEntity<?> resp = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        PatientReportDto dto = (PatientReportDto) resp.getBody();

        PatientReportDto.ConversationReportDto conv = dto.getConversationSummary();
        assertTrue(conv.isHasData());
        assertEquals(1, conv.getTotalConversations());
        assertEquals(1, conv.getMainSummaries().size());
        assertEquals("Alice", conv.getMainSummaries().get(0).getPersonName());
        assertEquals("Alice visited on the weekend. They enjoyed looking at old photographs.", conv.getMainSummaries().get(0).getSummary());
        assertEquals(1, conv.getRecentConversations().size());
        assertEquals("Alice brought fresh fruit and checked on mom.", conv.getRecentConversations().get(0).getSummary());
        assertTrue(conv.getDisclaimer().contains("clinical assessment"));
    }

    // 13. Safety summary with geofence, exits, returns, and active alerts
    @Test
    public void testSafetySummaryWithGeofenceAndAlerts() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", authorizedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        Geofence geofence = new Geofence();
        geofence.setPatient(linkedPatient);
        geofence.setLatitude(12.9716);
        geofence.setLongitude(77.5946);
        geofence.setRadiusMeters(100.0);
        geofence.setEnabled(true);
        geofenceRepository.save(geofence);

        // 2 exits, 1 return
        ActivityLog exit1 = new ActivityLog();
        exit1.setPatient(linkedPatient);
        exit1.setActivityType(ActivityType.SAFETY_ZONE_EXITED);
        exit1.setTitle("Safety zone exited");
        activityLogRepository.save(exit1);

        ActivityLog exit2 = new ActivityLog();
        exit2.setPatient(linkedPatient);
        exit2.setActivityType(ActivityType.SAFETY_ZONE_EXITED);
        exit2.setTitle("Safety zone exited");
        activityLogRepository.save(exit2);

        ActivityLog ret1 = new ActivityLog();
        ret1.setPatient(linkedPatient);
        ret1.setActivityType(ActivityType.SAFETY_ZONE_ENTERED);
        ret1.setTitle("Safety zone entered");
        activityLogRepository.save(ret1);

        // Active safety alert
        SafetyAlert alert = new SafetyAlert();
        alert.setPatient(linkedPatient);
        alert.setStatus(SafetyStatus.OUTSIDE);
        alert.setDistanceMeters(160.0);
        alert.setRadiusMeters(100.0);
        alert.setActive(true);
        safetyAlertRepository.save(alert);

        ResponseEntity<?> resp = caregiverReportController.getReportData(linkedPatient.getId(), 7, null, null, session);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        PatientReportDto dto = (PatientReportDto) resp.getBody();

        PatientReportDto.SafetyReportDto safety = dto.getSafetySummary();
        assertTrue(safety.isHasData());
        assertTrue(safety.isGeofenceConfigured());
        assertEquals(100.0, safety.getGeofenceRadius());
        assertTrue(safety.isHasActiveAlert());
        assertEquals(2, safety.getSafetyZoneExits());
        assertEquals(1, safety.getSafetyZoneReturns());
        assertEquals(1, safety.getRecentAlerts().size());
    }
}
