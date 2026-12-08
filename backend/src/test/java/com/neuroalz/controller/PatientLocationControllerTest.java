package com.neuroalz.controller;

import com.neuroalz.dto.PatientLocationRequest;
import com.neuroalz.dto.PatientLocationResponse;
import com.neuroalz.entity.PatientLocation;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.PatientLocationRepository;
import com.neuroalz.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class PatientLocationControllerTest {

    @Autowired
    private PatientLocationController patientLocationController;

    @Autowired
    private PatientLocationRepository patientLocationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    private User patient;
    private User caregiver;
    private User unrelatedPatient;
    private User unrelatedCaregiver;

    @BeforeEach
    public void setup() {
        patientLocationRepository.deleteAll();
        patientCaregiverRepository.deleteAll();

        long salt = System.currentTimeMillis();

        patient = new User();
        patient.setEmail("patient_loc_" + salt + "@test.com");
        patient.setFullName("Patient Test");
        patient.setPassword("password");
        patient.setRole("PATIENT");
        patient = userRepository.save(patient);

        caregiver = new User();
        caregiver.setEmail("caregiver_loc_" + salt + "@test.com");
        caregiver.setFullName("Caregiver Test");
        caregiver.setPassword("password");
        caregiver.setRole("CAREGIVER");
        caregiver = userRepository.save(caregiver);

        unrelatedPatient = new User();
        unrelatedPatient.setEmail("unrelatedp_loc_" + salt + "@test.com");
        unrelatedPatient.setFullName("Unrelated Patient");
        unrelatedPatient.setPassword("password");
        unrelatedPatient.setRole("PATIENT");
        unrelatedPatient = userRepository.save(unrelatedPatient);

        unrelatedCaregiver = new User();
        unrelatedCaregiver.setEmail("unrelatedc_loc_" + salt + "@test.com");
        unrelatedCaregiver.setFullName("Unrelated Caregiver");
        unrelatedCaregiver.setPassword("password");
        unrelatedCaregiver.setRole("CAREGIVER");
        unrelatedCaregiver = userRepository.save(unrelatedCaregiver);

        com.neuroalz.entity.PatientCaregiver pc = new com.neuroalz.entity.PatientCaregiver();
        pc.setPatient(patient);
        pc.setCaregiver(caregiver);
        patientCaregiverRepository.save(pc);
    }

    // 1. Patient can save own location.
    @Test
    public void testPatientCanSaveOwnLocation() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(10.0);
        req.setLongitude(20.0);

        ResponseEntity<?> response = patientLocationController.updateLocation(patient.getId(), req, session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        PatientLocationResponse body = (PatientLocationResponse) response.getBody();
        assertNotNull(body);
        assertEquals(10.0, body.getLatitude());

        Optional<PatientLocation> loc = patientLocationRepository.findTopByPatientOrderByUpdatedAtDesc(patient);
        assertTrue(loc.isPresent());
        assertEquals(10.0, loc.get().getLatitude());
    }

    // 2. Patient can retrieve own location.
    @Test
    public void testPatientCanRetrieveOwnLocation() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(15.0);
        req.setLongitude(25.0);
        patientLocationController.updateLocation(patient.getId(), req, session);

        ResponseEntity<?> response = patientLocationController.getLocation(patient.getId(), session);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        PatientLocationResponse body = (PatientLocationResponse) response.getBody();
        assertNotNull(body);
        assertEquals(15.0, body.getLatitude());
    }

    // 3. Patient cannot save another patient's location.
    @Test
    public void testPatientCannotSaveAnotherPatientsLocation() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(10.0);
        req.setLongitude(20.0);

        ResponseEntity<?> response = patientLocationController.updateLocation(unrelatedPatient.getId(), req, session);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    // 4. Patient cannot retrieve another patient's location.
    @Test
    public void testPatientCannotRetrieveAnotherPatientsLocation() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        ResponseEntity<?> response = patientLocationController.getLocation(unrelatedPatient.getId(), session);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    // 5. Linked caregiver can retrieve patient's location.
    @Test
    public void testLinkedCaregiverCanRetrievePatientsLocation() {
        MockHttpSession pSession = new MockHttpSession();
        pSession.setAttribute("userId", patient.getId());
        pSession.setAttribute("role", "PATIENT");
        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(30.0);
        req.setLongitude(40.0);
        patientLocationController.updateLocation(patient.getId(), req, pSession);

        MockHttpSession cSession = new MockHttpSession();
        cSession.setAttribute("userId", caregiver.getId());
        cSession.setAttribute("role", "CAREGIVER");

        ResponseEntity<?> response = patientLocationController.getLocation(patient.getId(), cSession);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        PatientLocationResponse body = (PatientLocationResponse) response.getBody();
        assertEquals(30.0, body.getLatitude());
    }

    // 6. Unlinked caregiver cannot retrieve patient's location.
    @Test
    public void testUnlinkedCaregiverCannotRetrievePatientsLocation() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", unrelatedCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");

        ResponseEntity<?> response = patientLocationController.getLocation(patient.getId(), session);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    // 7. Invalid latitude rejected.
    @Test
    public void testInvalidLatitudeRejected() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(100.0); // Invalid
        req.setLongitude(20.0);

        ResponseEntity<?> response = patientLocationController.updateLocation(patient.getId(), req, session);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    // 8. Invalid longitude rejected.
    @Test
    public void testInvalidLongitudeRejected() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        PatientLocationRequest req = new PatientLocationRequest();
        req.setLatitude(10.0);
        req.setLongitude(200.0); // Invalid

        ResponseEntity<?> response = patientLocationController.updateLocation(patient.getId(), req, session);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    // 9. Latest location updates correctly (only one record).
    @Test
    public void testLatestLocationUpdatesCorrectly() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", patient.getId());
        session.setAttribute("role", "PATIENT");

        PatientLocationRequest req1 = new PatientLocationRequest();
        req1.setLatitude(10.0);
        req1.setLongitude(20.0);
        patientLocationController.updateLocation(patient.getId(), req1, session);

        PatientLocationRequest req2 = new PatientLocationRequest();
        req2.setLatitude(15.0);
        req2.setLongitude(25.0);
        patientLocationController.updateLocation(patient.getId(), req2, session);

        long count = patientLocationRepository.findAll().stream()
                .filter(l -> l.getPatient().getId().equals(patient.getId()))
                .count();

        assertEquals(1, count); // Should only keep/update the latest one record for the patient

        ResponseEntity<?> response = patientLocationController.getLocation(patient.getId(), session);
        PatientLocationResponse body = (PatientLocationResponse) response.getBody();
        assertEquals(15.0, body.getLatitude());
    }
}
