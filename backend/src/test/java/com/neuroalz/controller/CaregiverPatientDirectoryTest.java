package com.neuroalz.controller;

import com.neuroalz.dto.CaregiverPatientDto;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.repository.UserRepository;
import com.neuroalz.service.PatientCaregiverService;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class CaregiverPatientDirectoryTest {

    @Autowired
    private DashboardController dashboardController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    private User primaryCaregiver;
    private User secondaryCaregiver;
    private User patientOne;
    private User patientTwo;
    private User patientThree;

    @BeforeEach
    public void setup() {
        patientCaregiverRepository.deleteAll();

        // Primary Caregiver
        primaryCaregiver = new User();
        primaryCaregiver.setEmail("caregiver_dir_1_" + System.currentTimeMillis() + "@test.com");
        primaryCaregiver.setPassword("SecretPass123!");
        primaryCaregiver.setFullName("Primary Caregiver");
        primaryCaregiver.setRole("CAREGIVER");
        primaryCaregiver = userRepository.save(primaryCaregiver);

        // Secondary Caregiver (for data isolation testing)
        secondaryCaregiver = new User();
        secondaryCaregiver.setEmail("caregiver_dir_2_" + System.currentTimeMillis() + "@test.com");
        secondaryCaregiver.setPassword("SecretPass123!");
        secondaryCaregiver.setFullName("Secondary Caregiver");
        secondaryCaregiver.setRole("CAREGIVER");
        secondaryCaregiver = userRepository.save(secondaryCaregiver);

        // Patient 1
        patientOne = new User();
        patientOne.setEmail("patient_dir_1_" + System.currentTimeMillis() + "@test.com");
        patientOne.setPassword("SecretPass123!");
        patientOne.setFullName("Alice Smith");
        patientOne.setPhone("+1-555-0101");
        patientOne.setRole("PATIENT");
        patientOne.setPatientCode("PAT_DIR_01_" + (System.currentTimeMillis() % 10000));
        patientOne = userRepository.save(patientOne);

        // Patient 2 (Optional fields missing: null phone)
        patientTwo = new User();
        patientTwo.setEmail("patient_dir_2_" + System.currentTimeMillis() + "@test.com");
        patientTwo.setPassword("SecretPass123!");
        patientTwo.setFullName("Bob Jones");
        patientTwo.setPhone(null);
        patientTwo.setRole("PATIENT");
        patientTwo.setPatientCode("PAT_DIR_02_" + (System.currentTimeMillis() % 10000));
        patientTwo = userRepository.save(patientTwo);

        // Patient 3 (Linked to secondary caregiver only)
        patientThree = new User();
        patientThree.setEmail("patient_dir_3_" + System.currentTimeMillis() + "@test.com");
        patientThree.setPassword("SecretPass123!");
        patientThree.setFullName("Charlie Brown");
        patientThree.setPhone("+1-555-0303");
        patientThree.setRole("PATIENT");
        patientThree.setPatientCode("PAT_DIR_03_" + (System.currentTimeMillis() % 10000));
        patientThree = userRepository.save(patientThree);
    }

    @Test
    @DisplayName("Unauthenticated request with missing session redirects to /login")
    void testUnauthenticatedMissingSessionRedirectsToLogin() {
        Model model = new ConcurrentModel();
        String view = dashboardController.caregiverPatients(null, model);
        assertEquals("redirect:/login", view);
    }

    @Test
    @DisplayName("Unauthenticated request with empty session redirects to /login")
    void testUnauthenticatedEmptySessionRedirectsToLogin() {
        MockHttpSession emptySession = new MockHttpSession();
        Model model = new ConcurrentModel();
        String view = dashboardController.caregiverPatients(emptySession, model);
        assertEquals("redirect:/login", view);
    }

    @Test
    @DisplayName("Patient role attempting to access caregiver directory returns 403 Forbidden")
    void testPatientRoleForbiddenFromCaregiverPatients() {
        MockHttpSession patientSession = new MockHttpSession();
        patientSession.setAttribute("userId", patientOne.getId());
        patientSession.setAttribute("role", "PATIENT");
        Model model = new ConcurrentModel();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                dashboardController.caregiverPatients(patientSession, model)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Access denied"));
    }

    @Test
    @DisplayName("Empty state is correctly represented when caregiver has no linked patients")
    void testEmptyStateWhenNoPatientsLinked() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", primaryCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");
        session.setAttribute("fullName", primaryCaregiver.getFullName());
        Model model = new ConcurrentModel();

        String view = dashboardController.caregiverPatients(session, model);

        assertEquals("caregiver/patients", view);
        assertEquals(false, model.getAttribute("hasLinkedPatients"));
        assertEquals(0, model.getAttribute("patientCount"));

        @SuppressWarnings("unchecked")
        List<CaregiverPatientDto> patients = (List<CaregiverPatientDto>) model.getAttribute("patients");
        assertNotNull(patients);
        assertTrue(patients.isEmpty());
    }

    @Test
    @DisplayName("Caregiver sees only their own linked patients (data isolation)")
    void testCaregiverSeesOnlyTheirLinkedPatients() {
        // Link Patient 1 and Patient 2 to Primary Caregiver
        patientCaregiverService.linkPatientToCaregiver(patientOne, primaryCaregiver);
        patientCaregiverService.linkPatientToCaregiver(patientTwo, primaryCaregiver);

        // Link Patient 3 to Secondary Caregiver
        patientCaregiverService.linkPatientToCaregiver(patientThree, secondaryCaregiver);

        // Test Primary Caregiver
        MockHttpSession primarySession = new MockHttpSession();
        primarySession.setAttribute("userId", primaryCaregiver.getId());
        primarySession.setAttribute("role", "CAREGIVER");
        primarySession.setAttribute("fullName", primaryCaregiver.getFullName());
        Model primaryModel = new ConcurrentModel();

        String primaryView = dashboardController.caregiverPatients(primarySession, primaryModel);
        assertEquals("caregiver/patients", primaryView);
        assertEquals(true, primaryModel.getAttribute("hasLinkedPatients"));
        assertEquals(2, primaryModel.getAttribute("patientCount"));

        @SuppressWarnings("unchecked")
        List<CaregiverPatientDto> primaryList = (List<CaregiverPatientDto>) primaryModel.getAttribute("patients");
        assertNotNull(primaryList);
        assertEquals(2, primaryList.size());

        List<Long> primaryPatientIds = primaryList.stream().map(CaregiverPatientDto::getId).toList();
        assertTrue(primaryPatientIds.contains(patientOne.getId()));
        assertTrue(primaryPatientIds.contains(patientTwo.getId()));
        assertFalse(primaryPatientIds.contains(patientThree.getId()), "Primary caregiver must NOT see secondary caregiver's patient");

        // Test Secondary Caregiver
        MockHttpSession secondarySession = new MockHttpSession();
        secondarySession.setAttribute("userId", secondaryCaregiver.getId());
        secondarySession.setAttribute("role", "CAREGIVER");
        secondarySession.setAttribute("fullName", secondaryCaregiver.getFullName());
        Model secondaryModel = new ConcurrentModel();

        String secondaryView = dashboardController.caregiverPatients(secondarySession, secondaryModel);
        assertEquals("caregiver/patients", secondaryView);
        assertEquals(true, secondaryModel.getAttribute("hasLinkedPatients"));
        assertEquals(1, secondaryModel.getAttribute("patientCount"));

        @SuppressWarnings("unchecked")
        List<CaregiverPatientDto> secondaryList = (List<CaregiverPatientDto>) secondaryModel.getAttribute("patients");
        assertNotNull(secondaryList);
        assertEquals(1, secondaryList.size());
        assertEquals(patientThree.getId(), secondaryList.get(0).getId());
        assertFalse(secondaryList.stream().anyMatch(p -> p.getId().equals(patientOne.getId())));
        assertFalse(secondaryList.stream().anyMatch(p -> p.getId().equals(patientTwo.getId())));
    }

    @Test
    @DisplayName("CaregiverPatientDto handles missing optional details gracefully without exposing credentials")
    void testCaregiverPatientDtoGracefulDefaultsAndNoCredentials() {
        patientCaregiverService.linkPatientToCaregiver(patientTwo, primaryCaregiver);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", primaryCaregiver.getId());
        session.setAttribute("role", "CAREGIVER");
        Model model = new ConcurrentModel();

        dashboardController.caregiverPatients(session, model);

        @SuppressWarnings("unchecked")
        List<CaregiverPatientDto> list = (List<CaregiverPatientDto>) model.getAttribute("patients");
        assertNotNull(list);
        assertEquals(1, list.size());

        CaregiverPatientDto dto = list.get(0);
        assertEquals(patientTwo.getId(), dto.getId());
        assertEquals("Bob Jones", dto.getFullName());
        assertNull(dto.getPhone());
        assertFalse(dto.isHasPhone());
        assertNull(dto.getEmergencyContact());
        assertFalse(dto.isHasEmergencyContact());
        assertNotNull(dto.getFormattedCreatedAt());

        // Verify no password property exists on the DTO class
        assertThrows(NoSuchFieldException.class, () ->
                CaregiverPatientDto.class.getDeclaredField("password")
        );
    }
}
