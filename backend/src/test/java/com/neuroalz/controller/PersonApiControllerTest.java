package com.neuroalz.controller;

import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.service.PersonService;
import com.neuroalz.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class PersonApiControllerTest {

    private MockMvc mockMvc;

    @Mock
    private PersonService personService;

    @Mock
    private UserService userService;

    @Mock
    private PatientCaregiverRepository patientCaregiverRepository;

    @Mock
    private com.neuroalz.repository.FaceReferenceRepository faceReferenceRepository;

    @InjectMocks
    private PersonApiController personApiController;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        mockMvc = MockMvcBuilders.standaloneSetup(personApiController).build();
        ReflectionTestUtils.setField(personApiController, "uploadDir", "target/test-uploads");
    }

    @Test
    public void testGetPersonAuthorizedPatient() throws Exception {
        User patient = new User();
        patient.setId(1L);

        Person person = new Person();
        person.setId(10L);
        person.setName("John Doe");
        person.setRelationship("Son");
        person.setPatient(patient);
        person.setStatus(PersonStatus.VERIFIED);
        person.setDateOfBirth(LocalDate.of(1990, 1, 1));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));

        mockMvc.perform(get("/api/people/10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("John Doe"))
                .andExpect(jsonPath("$.relationship").value("Son"))
                .andExpect(jsonPath("$.dateOfBirth").value("1990-01-01"));
    }

    @Test
    public void testGetPersonUnauthorizedPatient() throws Exception {
        User patient = new User();
        patient.setId(1L);

        Person person = new Person();
        person.setId(10L);
        person.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 2L); // Different patient
        session.setAttribute("role", "PATIENT");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));

        mockMvc.perform(get("/api/people/10").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    public void testGetPersonAuthorizedCaregiver() throws Exception {
        User patient = new User();
        patient.setId(1L);

        User caregiver = new User();
        caregiver.setId(2L);

        Person person = new Person();
        person.setId(10L);
        person.setName("John Doe");
        person.setPatient(patient);
        person.setStatus(PersonStatus.VERIFIED);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 2L);
        session.setAttribute("role", "CAREGIVER");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));
        when(userService.findById(2L)).thenReturn(Optional.of(caregiver));
        when(patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)).thenReturn(true);

        mockMvc.perform(get("/api/people/10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("John Doe"));
    }

    @Test
    public void testGetPersonUnauthorizedCaregiver() throws Exception {
        User patient = new User();
        patient.setId(1L);

        User caregiver = new User();
        caregiver.setId(2L);

        Person person = new Person();
        person.setId(10L);
        person.setPatient(patient);
        person.setStatus(PersonStatus.VERIFIED);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 2L);
        session.setAttribute("role", "CAREGIVER");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));
        when(userService.findById(2L)).thenReturn(Optional.of(caregiver));
        when(patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)).thenReturn(false);

        mockMvc.perform(get("/api/people/10").session(session))
                .andExpect(status().isForbidden());
    }
    
    @Test
    public void testGetPersonUnverifiedCaregiver() throws Exception {
        User patient = new User();
        patient.setId(1L);

        User caregiver = new User();
        caregiver.setId(2L);

        Person person = new Person();
        person.setId(10L);
        person.setPatient(patient);
        person.setStatus(PersonStatus.PENDING); // Not verified

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 2L);
        session.setAttribute("role", "CAREGIVER");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));
        when(userService.findById(2L)).thenReturn(Optional.of(caregiver));
        when(patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)).thenReturn(true);

        mockMvc.perform(get("/api/people/10").session(session))
                .andExpect(status().isForbidden()); // Caregiver cannot view pending
    }

    @Test
    public void testUpdatePersonAuthorized() throws Exception {
        User patient = new User();
        patient.setId(1L);

        Person person = new Person();
        person.setId(10L);
        person.setName("Old Name");
        person.setPatient(patient);
        person.setStatus(PersonStatus.VERIFIED);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));
        when(personService.savePerson(any(Person.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(put("/api/people/10")
                        .session(session)
                        .param("name", "New Name")
                        .param("phone", "1234567890"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.phone").value("1234567890"));
    }

    @Test
    public void testDeletePersonAuthorized() throws Exception {
        User patient = new User();
        patient.setId(1L);

        Person person = new Person();
        person.setId(10L);
        person.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));
        when(faceReferenceRepository.findByPersonId(10L)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/api/people/10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Person deleted successfully"));
    }

    @Test
    public void testDeletePersonUnauthorizedOtherPatient() throws Exception {
        User patient1 = new User();
        patient1.setId(1L);

        Person person = new Person();
        person.setId(10L);
        person.setPatient(patient1);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 2L); // Different patient attempting deletion
        session.setAttribute("role", "PATIENT");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));

        mockMvc.perform(delete("/api/people/10").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Unauthorized to delete this person"));
    }

    @Test
    public void testDeletePersonNotFound() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(personService.getPersonById(999L)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/api/people/999").session(session))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Person not found"));
    }

    @Test
    public void testDeletePersonNotLoggedIn() throws Exception {
        mockMvc.perform(delete("/api/people/10"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void testDeletePersonWithImageAndFaceReference() throws Exception {
        User patient = new User();
        patient.setId(1L);

        Person person = new Person();
        person.setId(10L);
        person.setName("Jane Doe");
        person.setImageFilename("jane.jpg");
        person.setPatient(patient);

        com.neuroalz.entity.FaceReference faceRef = new com.neuroalz.entity.FaceReference();
        faceRef.setPerson(person);
        faceRef.setReferenceImageFilename("jane_ref.jpg");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(personService.getPersonById(10L)).thenReturn(Optional.of(person));
        when(faceReferenceRepository.findByPersonId(10L)).thenReturn(Optional.of(faceRef));

        mockMvc.perform(delete("/api/people/10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Person deleted successfully"));
    }
}
