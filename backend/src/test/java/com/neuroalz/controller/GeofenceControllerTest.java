package com.neuroalz.controller;

import com.neuroalz.dto.GeofenceRequest;
import com.neuroalz.dto.GeofenceResponse;
import com.neuroalz.entity.Geofence;
import com.neuroalz.entity.User;
import com.neuroalz.repository.GeofenceRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class GeofenceControllerTest {

    @Autowired
    private GeofenceController geofenceController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private GeofenceRepository geofenceRepository;

    private User patient;
    private User caregiver;
    private User unrelatedPatient;
    private User unrelatedCaregiver;

    @BeforeEach
    public void setup() {
        geofenceRepository.deleteAll();
        patientCaregiverRepository.deleteAll();

        long salt = System.currentTimeMillis();

        patient = new User();
        patient.setEmail("patient_geofence_" + salt + "@test.com");
        patient.setFullName("Patient Test");
        patient.setPassword("password");
        patient.setRole("PATIENT");
        patient = userRepository.save(patient);

        caregiver = new User();
        caregiver.setEmail("caregiver_geofence_" + salt + "@test.com");
        caregiver.setFullName("Caregiver Test");
        caregiver.setPassword("password");
        caregiver.setRole("CAREGIVER");
        caregiver = userRepository.save(caregiver);

        unrelatedPatient = new User();
        unrelatedPatient.setEmail("unrelatedp_geofence_" + salt + "@test.com");
        unrelatedPatient.setFullName("Unrelated Patient");
        unrelatedPatient.setPassword("password");
        unrelatedPatient.setRole("PATIENT");
        unrelatedPatient = userRepository.save(unrelatedPatient);

        unrelatedCaregiver = new User();
        unrelatedCaregiver.setEmail("unrelatedc_geofence_" + salt + "@test.com");
        unrelatedCaregiver.setFullName("Unrelated Caregiver");
        unrelatedCaregiver.setPassword("password");
        unrelatedCaregiver.setRole("CAREGIVER");
        unrelatedCaregiver = userRepository.save(unrelatedCaregiver);

        // Link caregiver and patient
        com.neuroalz.entity.PatientCaregiver link = new com.neuroalz.entity.PatientCaregiver();
        link.setPatient(patient);
        link.setCaregiver(caregiver);
        patientCaregiverRepository.save(link);
    }

    private MockHttpSession createSession(User user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", user.getId());
        session.setAttribute("role", user.getRole());
        return session;
    }

    @Test
    public void testCreateGeofenceWithValidCoordinates() {
        GeofenceRequest request = new GeofenceRequest();
        request.setLatitude(10.123);
        request.setLongitude(76.123);
        request.setRadiusMeters(250.0);

        ResponseEntity<?> response = geofenceController.createGeofence(patient.getId(), request, createSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());

        GeofenceResponse body = (GeofenceResponse) response.getBody();
        assertEquals(10.123, body.getLatitude());
        assertTrue(body.getEnabled());
        assertEquals(1, geofenceRepository.count());
    }

    @Test
    public void testUpdateExistingPatientGeofenceAndNoDuplicate() {
        GeofenceRequest req1 = new GeofenceRequest();
        req1.setLatitude(10.0);
        req1.setLongitude(20.0);
        req1.setRadiusMeters(500.0);

        geofenceController.createGeofence(patient.getId(), req1, createSession(caregiver));
        assertEquals(1, geofenceRepository.count());

        GeofenceRequest req2 = new GeofenceRequest();
        req2.setLatitude(15.0);
        req2.setLongitude(25.0);
        req2.setRadiusMeters(600.0);

        ResponseEntity<?> response = geofenceController.updateGeofence(patient.getId(), req2, createSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        GeofenceResponse body = (GeofenceResponse) response.getBody();
        assertEquals(15.0, body.getLatitude());
        assertEquals(1, geofenceRepository.count()); // Still only 1 geofence
    }

    @Test
    public void testInvalidLatitudeRejected() {
        GeofenceRequest req = new GeofenceRequest();
        req.setLatitude(91.0); // Invalid
        req.setLongitude(20.0);
        req.setRadiusMeters(500.0);

        ResponseEntity<?> response = geofenceController.createGeofence(patient.getId(), req, createSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void testInvalidLongitudeRejected() {
        GeofenceRequest req = new GeofenceRequest();
        req.setLatitude(10.0); 
        req.setLongitude(181.0); // Invalid
        req.setRadiusMeters(500.0);

        ResponseEntity<?> response = geofenceController.createGeofence(patient.getId(), req, createSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void testZeroRadiusRejected() {
        GeofenceRequest req = new GeofenceRequest();
        req.setLatitude(10.0); 
        req.setLongitude(20.0);
        req.setRadiusMeters(0.0); // Invalid

        ResponseEntity<?> response = geofenceController.createGeofence(patient.getId(), req, createSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void testNegativeRadiusRejected() {
        GeofenceRequest req = new GeofenceRequest();
        req.setLatitude(10.0); 
        req.setLongitude(20.0);
        req.setRadiusMeters(-50.0); // Invalid

        ResponseEntity<?> response = geofenceController.createGeofence(patient.getId(), req, createSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void testRadiusGreaterThan10000Rejected() {
        GeofenceRequest req = new GeofenceRequest();
        req.setLatitude(10.0); 
        req.setLongitude(20.0);
        req.setRadiusMeters(10001.0); // Invalid

        ResponseEntity<?> response = geofenceController.createGeofence(patient.getId(), req, createSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void testEnableAndDisableGeofence() {
        // Create first
        GeofenceRequest req = new GeofenceRequest();
        req.setLatitude(10.0);
        req.setLongitude(20.0);
        req.setRadiusMeters(500.0);
        geofenceController.createGeofence(patient.getId(), req, createSession(caregiver));

        // Disable
        ResponseEntity<?> resDisable = geofenceController.disableGeofence(patient.getId(), createSession(caregiver));
        assertEquals(HttpStatus.OK, resDisable.getStatusCode());
        assertFalse(((GeofenceResponse) resDisable.getBody()).getEnabled());

        // Enable
        ResponseEntity<?> resEnable = geofenceController.enableGeofence(patient.getId(), createSession(caregiver));
        assertEquals(HttpStatus.OK, resEnable.getStatusCode());
        assertTrue(((GeofenceResponse) resEnable.getBody()).getEnabled());
    }

    @Test
    public void testPatientCanAccessTheirOwnGeofence() {
        Geofence g = new Geofence();
        g.setPatient(patient);
        g.setLatitude(1.0);
        g.setLongitude(2.0);
        g.setRadiusMeters(100.0);
        g.setEnabled(true);
        geofenceRepository.save(g);

        ResponseEntity<?> response = geofenceController.getGeofence(patient.getId(), createSession(patient));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1.0, ((GeofenceResponse) response.getBody()).getLatitude());
    }

    @Test
    public void testCaregiverCanAccessLinkedPatientGeofence() {
        Geofence g = new Geofence();
        g.setPatient(patient);
        g.setLatitude(1.0);
        g.setLongitude(2.0);
        g.setRadiusMeters(100.0);
        g.setEnabled(true);
        geofenceRepository.save(g);

        ResponseEntity<?> response = geofenceController.getGeofence(patient.getId(), createSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    public void testCaregiverCannotAccessUnrelatedPatientGeofence() {
        ResponseEntity<?> response = geofenceController.getGeofence(unrelatedPatient.getId(), createSession(caregiver));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    public void testPatientCannotAccessAnotherPatientGeofence() {
        ResponseEntity<?> response = geofenceController.getGeofence(unrelatedPatient.getId(), createSession(patient));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }
}
