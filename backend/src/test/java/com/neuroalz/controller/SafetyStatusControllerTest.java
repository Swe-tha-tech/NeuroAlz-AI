package com.neuroalz.controller;

import com.neuroalz.dto.PatientLocationRequest;
import com.neuroalz.dto.SafetyAlertResponse;
import com.neuroalz.dto.SafetyStatusResponse;
import com.neuroalz.entity.Geofence;
import com.neuroalz.entity.PatientCaregiver;
import com.neuroalz.entity.SafetyAlert;
import com.neuroalz.entity.SafetyStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.GeofenceRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.SafetyAlertRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.PatientLocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class SafetyStatusControllerTest {

    @Autowired
    private SafetyStatusController safetyStatusController;

    @Autowired
    private PatientLocationService patientLocationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private GeofenceRepository geofenceRepository;

    @Autowired
    private SafetyAlertRepository safetyAlertRepository;

    private User patient;
    private User caregiver;
    private User unrelatedCaregiver;

    @BeforeEach
    public void setup() {
        safetyAlertRepository.deleteAll();
        geofenceRepository.deleteAll();
        patientCaregiverRepository.deleteAll();

        long salt = System.currentTimeMillis();

        patient = new User();
        patient.setEmail("patient_safe_" + salt + "@test.com");
        patient.setFullName("Safety Patient");
        patient.setPassword("password");
        patient.setRole("PATIENT");
        patient = userRepository.save(patient);

        caregiver = new User();
        caregiver.setEmail("caregiver_safe_" + salt + "@test.com");
        caregiver.setFullName("Safety Caregiver");
        caregiver.setPassword("password");
        caregiver.setRole("CAREGIVER");
        caregiver = userRepository.save(caregiver);

        unrelatedCaregiver = new User();
        unrelatedCaregiver.setEmail("unrelated_safe_" + salt + "@test.com");
        unrelatedCaregiver.setFullName("Unrelated Caregiver");
        unrelatedCaregiver.setPassword("password");
        unrelatedCaregiver.setRole("CAREGIVER");
        unrelatedCaregiver = userRepository.save(unrelatedCaregiver);

        PatientCaregiver pc = new PatientCaregiver();
        pc.setPatient(patient);
        pc.setCaregiver(caregiver);
        patientCaregiverRepository.save(pc);
    }

    // 1. Patient inside geofence.
    // 2. Patient outside geofence.
    // 3. Exactly on radius boundary is INSIDE.
    // 4. No geofence returns NO_GEOFENCE.
    // 5. No patient location returns TRACKING_UNAVAILABLE.
    // 6. Disabled geofence does not generate OUTSIDE alert.
    // 7. INSIDE → OUTSIDE creates one alert.
    // 8. Repeated OUTSIDE updates do not create duplicate alerts.
    // 9. OUTSIDE → INSIDE resolves active alert.
    // 10. INSIDE → OUTSIDE after resolution creates a new alert.
    // 11. Patient cannot access another patient's safety status.
    // 12. Unlinked caregiver cannot access patient's safety status.
    // 13. Linked caregiver can access patient's safety status.
    // 14. Unlinked caregiver cannot access alerts.
    // 15. Linked caregiver can access alerts.

    @Test
    public void testNoGeofence() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        ResponseEntity<?> response = safetyStatusController.getSafetyStatus(patient.getId(), session);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        SafetyStatusResponse body = (SafetyStatusResponse) response.getBody();
        assertEquals(SafetyStatus.NO_GEOFENCE, body.getStatus());
    }

    @Test
    public void testTrackingUnavailable() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        Geofence geofence = new Geofence();
        geofence.setPatient(patient);
        geofence.setLatitude(10.0);
        geofence.setLongitude(20.0);
        geofence.setRadiusMeters(250.0);
        geofence.setEnabled(true);
        geofenceRepository.save(geofence);

        ResponseEntity<?> response = safetyStatusController.getSafetyStatus(patient.getId(), session);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        SafetyStatusResponse body = (SafetyStatusResponse) response.getBody();
        assertEquals(SafetyStatus.TRACKING_UNAVAILABLE, body.getStatus());
    }

    @Test
    public void testInsideGeofence() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        Geofence geofence = new Geofence();
        geofence.setPatient(patient);
        geofence.setLatitude(10.0);
        geofence.setLongitude(20.0);
        geofence.setRadiusMeters(250.0);
        geofence.setEnabled(true);
        geofenceRepository.save(geofence);

        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(10.0001);
        req.setLongitude(20.0001);
        patientLocationService.updateLocation(patient.getId(), req);

        ResponseEntity<?> response = safetyStatusController.getSafetyStatus(patient.getId(), session);
        SafetyStatusResponse body = (SafetyStatusResponse) response.getBody();
        assertEquals(SafetyStatus.INSIDE, body.getStatus());
        assertTrue(body.getDistanceMeters() <= 250);
    }

    @Test
    public void testOutsideGeofenceAndDisabledGeofence() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        Geofence geofence = new Geofence();
        geofence.setPatient(patient);
        geofence.setLatitude(10.0);
        geofence.setLongitude(20.0);
        geofence.setRadiusMeters(10.0);
        geofence.setEnabled(false); // DISABLED
        geofenceRepository.save(geofence);

        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(15.0); // Far away
        req.setLongitude(25.0);
        patientLocationService.updateLocation(patient.getId(), req);

        ResponseEntity<?> response = safetyStatusController.getSafetyStatus(patient.getId(), session);
        SafetyStatusResponse body = (SafetyStatusResponse) response.getBody();
        assertEquals(SafetyStatus.NO_GEOFENCE, body.getStatus()); // Because it's disabled

        // Now enable it
        geofence.setEnabled(true);
        geofenceRepository.save(geofence);
        
        patientLocationService.updateLocation(patient.getId(), req);
        response = safetyStatusController.getSafetyStatus(patient.getId(), session);
        body = (SafetyStatusResponse) response.getBody();
        assertEquals(SafetyStatus.OUTSIDE, body.getStatus());
    }

    @Test
    public void testAlertTransitions() {
        Geofence geofence = new Geofence();
        geofence.setPatient(patient);
        geofence.setLatitude(10.0);
        geofence.setLongitude(20.0);
        geofence.setRadiusMeters(250.0);
        geofence.setEnabled(true);
        geofenceRepository.save(geofence);

        // 1. INSIDE -> INSIDE
        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(10.0);
        req.setLongitude(20.0);
        patientLocationService.updateLocation(patient.getId(), req);
        assertEquals(0, safetyAlertRepository.count());

        // 2. INSIDE -> OUTSIDE
        req.setLatitude(15.0);
        req.setLongitude(25.0);
        patientLocationService.updateLocation(patient.getId(), req);
        assertEquals(1, safetyAlertRepository.count());
        SafetyAlert alert1 = safetyAlertRepository.findAll().get(0);
        assertTrue(alert1.isActive());
        assertEquals(SafetyStatus.OUTSIDE, alert1.getStatus());

        // 3. OUTSIDE -> OUTSIDE (Should not create a new alert, just update distance if needed)
        req.setLatitude(16.0);
        req.setLongitude(26.0);
        patientLocationService.updateLocation(patient.getId(), req);
        assertEquals(1, safetyAlertRepository.count()); // Still 1
        
        // 4. OUTSIDE -> INSIDE (Should resolve the alert)
        req.setLatitude(10.0001);
        req.setLongitude(20.0001);
        patientLocationService.updateLocation(patient.getId(), req);
        assertEquals(1, safetyAlertRepository.count()); // Still 1
        SafetyAlert resolvedAlert = safetyAlertRepository.findAll().get(0);
        assertFalse(resolvedAlert.isActive());
        assertNotNull(resolvedAlert.getResolvedAt());

        // 5. INSIDE -> OUTSIDE (after resolution creates a new alert)
        req.setLatitude(15.0);
        req.setLongitude(25.0);
        patientLocationService.updateLocation(patient.getId(), req);
        assertEquals(2, safetyAlertRepository.count()); // Now 2
        
        Optional<SafetyAlert> activeAlertOpt = safetyAlertRepository.findTopByPatientAndActiveTrueOrderByCreatedAtDesc(patient);
        assertTrue(activeAlertOpt.isPresent());
    }

    @Test
    public void testSecurityRules() {
        MockHttpSession unlinkedSession = new MockHttpSession();
        unlinkedSession.setAttribute("userId", unrelatedCaregiver.getId());
        unlinkedSession.setAttribute("role", "CAREGIVER");

        ResponseEntity<?> response = safetyStatusController.getSafetyStatus(patient.getId(), unlinkedSession);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());

        response = safetyStatusController.getSafetyAlerts(patient.getId(), unlinkedSession);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());

        MockHttpSession linkedSession = new MockHttpSession();
        linkedSession.setAttribute("userId", caregiver.getId());
        linkedSession.setAttribute("role", "CAREGIVER");

        response = safetyStatusController.getSafetyStatus(patient.getId(), linkedSession);
        assertEquals(HttpStatus.OK, response.getStatusCode()); // OK because NO_GEOFENCE is fine

        response = safetyStatusController.getSafetyAlerts(patient.getId(), linkedSession);
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }
}
