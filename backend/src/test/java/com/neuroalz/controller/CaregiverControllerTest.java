package com.neuroalz.controller;

import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class CaregiverControllerTest {

    @Autowired
    private CaregiverController caregiverController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    private User testCaregiver;
    private User testPatient;
    private User nonPatientUser;

    @BeforeEach
    public void setup() {
        patientCaregiverRepository.deleteAll();

        testCaregiver = new User();
        testCaregiver.setEmail("caregiver_link_test_" + System.currentTimeMillis() + "@test.com");
        testCaregiver.setPassword("SecretPass123!");
        testCaregiver.setFullName("Test Caregiver");
        testCaregiver.setRole("CAREGIVER");
        testCaregiver = userRepository.save(testCaregiver);

        testPatient = new User();
        testPatient.setEmail("patient_link_test_" + System.currentTimeMillis() + "@test.com");
        testPatient.setPassword("SecretPass123!");
        testPatient.setFullName("Test Patient");
        testPatient.setRole("PATIENT");
        testPatient.setPatientCode("PAT_TEST_" + (System.currentTimeMillis() % 10000));
        testPatient = userRepository.save(testPatient);

        nonPatientUser = new User();
        nonPatientUser.setEmail("caregiver_other_" + System.currentTimeMillis() + "@test.com");
        nonPatientUser.setPassword("SecretPass123!");
        nonPatientUser.setFullName("Other Caregiver");
        nonPatientUser.setRole("CAREGIVER");
        nonPatientUser.setPatientCode("PAT_INVALID_" + (System.currentTimeMillis() % 10000));
        nonPatientUser = userRepository.save(nonPatientUser);
    }

    @Test
    @DisplayName("Missing caregiver session ID safely redirects to /login")
    void testMissingCaregiverIdRedirectsToLogin() {
        MockHttpSession emptySession = new MockHttpSession();
        Model model = new ConcurrentModel();

        String view = caregiverController.linkPatient("PAT1234", emptySession, model);
        assertEquals("redirect:/login", view, "Missing caregiver ID must redirect to /login");

        String viewNullSession = caregiverController.linkPatient("PAT1234", null, model);
        assertEquals("redirect:/login", viewNullSession, "Null session must redirect to /login");
    }

    @Test
    @DisplayName("Non-existent caregiver ID in session safely redirects to /login")
    void testInvalidCaregiverIdRedirectsToLogin() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 999999999L);
        Model model = new ConcurrentModel();

        String view = caregiverController.linkPatient("PAT1234", session, model);
        assertEquals("redirect:/login", view, "Non-existent caregiver ID must redirect to /login");
    }

    @Test
    @DisplayName("Patient code with surrounding whitespace is safely trimmed and linked")
    void testPatientCodeWithWhitespaceIsTrimmedAndLinked() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");
        Model model = new ConcurrentModel();

        String paddedCode = "   \t " + testPatient.getPatientCode() + "  \n  ";
        String view = caregiverController.linkPatient(paddedCode, session, model);

        assertEquals("caregiver/link-patient", view);
        assertEquals("Patient linked successfully.", model.getAttribute("success"));
        assertNull(model.getAttribute("error"));

        assertTrue(patientCaregiverRepository.existsByPatientAndCaregiver(testPatient, testCaregiver),
            "Patient-caregiver relationship should be persisted in MySQL test database");
    }

    @Test
    @DisplayName("Null or empty patient code safely results in 'Patient not found' error")
    void testNullOrBlankPatientCodeHandledSafely() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        Model modelNull = new ConcurrentModel();

        String viewNull = caregiverController.linkPatient(null, session, modelNull);
        assertEquals("caregiver/link-patient", viewNull);
        assertEquals("Patient not found.", modelNull.getAttribute("error"));

        Model modelBlank = new ConcurrentModel();
        String viewBlank = caregiverController.linkPatient("    ", session, modelBlank);
        assertEquals("caregiver/link-patient", viewBlank);
        assertEquals("Patient not found.", modelBlank.getAttribute("error"));
    }

    @Test
    @DisplayName("Linking a non-patient user code returns invalid patient code error")
    void testNonPatientCodeReturnsError() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        Model model = new ConcurrentModel();

        String view = caregiverController.linkPatient(nonPatientUser.getPatientCode(), session, model);
        assertEquals("caregiver/link-patient", view);
        assertEquals("Invalid patient code.", model.getAttribute("error"));
    }

    @Test
    @DisplayName("Duplicate linking returns error message")
    void testDuplicateLinkReturnsError() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", testCaregiver.getId());
        Model model1 = new ConcurrentModel();

        caregiverController.linkPatient(testPatient.getPatientCode(), session, model1);
        assertEquals("Patient linked successfully.", model1.getAttribute("success"));

        Model model2 = new ConcurrentModel();
        String view2 = caregiverController.linkPatient(testPatient.getPatientCode(), session, model2);
        assertEquals("caregiver/link-patient", view2);
        assertEquals("Failed to link. Patient may already be linked.", model2.getAttribute("error"));
    }
}
