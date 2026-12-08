package com.neuroalz.controller;

import com.neuroalz.dto.MedicationRequest;
import com.neuroalz.dto.MedicationResponse;
import com.neuroalz.entity.MedicationFrequency;
import com.neuroalz.entity.User;
import com.neuroalz.repository.MedicationRepository;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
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

import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class MedicationControllerTest {

    @Autowired
    private MedicationController medicationController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private MedicationRepository medicationRepository;

    @Autowired
    private UserService userService;

    private User patient;
    private User caregiver;
    private User unlinkedCaregiver;
    private User anotherPatient;
    
    @BeforeEach
    public void setup() {
        patientCaregiverRepository.deleteAll();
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

    @Test
    public void test1_CaregiverCanAddMedication() {
        MedicationRequest req = new MedicationRequest();
        req.setName("Paracetamol");
        req.setDosage("500mg");
        req.setFrequency(MedicationFrequency.ONCE_DAILY);
        req.setReminderTime(LocalTime.of(8, 0));

        ResponseEntity<?> response = medicationController.createMedication(patient.getId(), req, getSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody() instanceof MedicationResponse);
        assertEquals("Paracetamol", ((MedicationResponse)response.getBody()).getName());
    }

    @Test
    public void test2_UnlinkedCaregiverCannotAddMedication() {
        MedicationRequest req = new MedicationRequest();
        req.setName("Paracetamol");
        req.setDosage("500mg");
        req.setFrequency(MedicationFrequency.ONCE_DAILY);
        req.setReminderTime(LocalTime.of(8, 0));

        ResponseEntity<?> response = medicationController.createMedication(patient.getId(), req, getSession(unlinkedCaregiver));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    public void test3_PatientCanViewOwnMedications() {
        test1_CaregiverCanAddMedication();

        ResponseEntity<?> response = medicationController.getPatientMedications(patient.getId(), getSession(patient));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<MedicationResponse> list = (List<MedicationResponse>) response.getBody();
        assertEquals(1, list.size());
        assertEquals("Paracetamol", list.get(0).getName());
    }

    @Test
    public void test4_PatientCannotViewAnotherPatientMedications() {
        ResponseEntity<?> response = medicationController.getPatientMedications(patient.getId(), getSession(anotherPatient));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    public void test5_CaregiverCanViewLinkedPatientMedications() {
        test1_CaregiverCanAddMedication();
        ResponseEntity<?> response = medicationController.getPatientMedications(patient.getId(), getSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    public void test6_CaregiverCannotViewUnlinkedPatientMedications() {
        ResponseEntity<?> response = medicationController.getPatientMedications(patient.getId(), getSession(unlinkedCaregiver));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    public void test7_CaregiverCanUpdateMedication() {
        test1_CaregiverCanAddMedication();
        Long medId = medicationRepository.findAll().get(0).getId();

        MedicationRequest req = new MedicationRequest();
        req.setName("Ibuprofen");
        req.setDosage("200mg");
        req.setFrequency(MedicationFrequency.ONCE_DAILY);
        req.setReminderTime(LocalTime.of(8, 0));

        ResponseEntity<?> response = medicationController.updateMedication(medId, req, getSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Ibuprofen", ((MedicationResponse)response.getBody()).getName());
    }

    @Test
    public void test8_CaregiverCanEnableMedication() {
        test1_CaregiverCanAddMedication();
        Long medId = medicationRepository.findAll().get(0).getId();

        medicationController.disableMedication(medId, getSession(caregiver));
        ResponseEntity<?> response = medicationController.enableMedication(medId, getSession(caregiver));
        
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(((MedicationResponse)response.getBody()).getActive());
    }

    @Test
    public void test9_CaregiverCanDisableMedication() {
        test1_CaregiverCanAddMedication();
        Long medId = medicationRepository.findAll().get(0).getId();

        ResponseEntity<?> response = medicationController.disableMedication(medId, getSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertFalse(((MedicationResponse)response.getBody()).getActive());
    }

    @Test
    public void test10_CaregiverCanDeleteMedication() {
        test1_CaregiverCanAddMedication();
        Long medId = medicationRepository.findAll().get(0).getId();

        ResponseEntity<?> response = medicationController.deleteMedication(medId, getSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());

        ResponseEntity<?> getResp = medicationController.getMedication(medId, getSession(caregiver));
        assertEquals(HttpStatus.NOT_FOUND, getResp.getStatusCode());
    }

    @Test
    public void test11_PatientCannotModifyMedication() {
        test1_CaregiverCanAddMedication();
        Long medId = medicationRepository.findAll().get(0).getId();

        ResponseEntity<?> response = medicationController.deleteMedication(medId, getSession(patient));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    public void test12_InvalidMedicationNameRejected() {
        MedicationRequest req = new MedicationRequest();
        req.setName("");
        req.setDosage("500mg");
        req.setFrequency(MedicationFrequency.ONCE_DAILY);
        req.setReminderTime(LocalTime.of(8, 0));

        ResponseEntity<?> response = medicationController.createMedication(patient.getId(), req, getSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void test13_InvalidDosageRejected() {
        MedicationRequest req = new MedicationRequest();
        req.setName("Para");
        req.setDosage("");
        req.setFrequency(MedicationFrequency.ONCE_DAILY);
        req.setReminderTime(LocalTime.of(8, 0));

        ResponseEntity<?> response = medicationController.createMedication(patient.getId(), req, getSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void test14_InvalidFrequencyRejected() {
        MedicationRequest req = new MedicationRequest();
        req.setName("Para");
        req.setDosage("500mg");
        req.setFrequency(null);
        req.setReminderTime(LocalTime.of(8, 0));

        ResponseEntity<?> response = medicationController.createMedication(patient.getId(), req, getSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void test15_MissingReminderTimeRejectedWhenRequired() {
        MedicationRequest req = new MedicationRequest();
        req.setName("Para");
        req.setDosage("500mg");
        req.setFrequency(MedicationFrequency.ONCE_DAILY);
        req.setReminderTime(null);

        ResponseEntity<?> response = medicationController.createMedication(patient.getId(), req, getSession(caregiver));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    public void test16_AsNeededMedicationNoReminderTimeAllowed() {
        MedicationRequest req = new MedicationRequest();
        req.setName("Para");
        req.setDosage("500mg");
        req.setFrequency(MedicationFrequency.AS_NEEDED);
        req.setReminderTime(null);

        ResponseEntity<?> response = medicationController.createMedication(patient.getId(), req, getSession(caregiver));
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }
}
