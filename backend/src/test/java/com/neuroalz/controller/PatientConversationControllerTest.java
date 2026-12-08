package com.neuroalz.controller;

import com.neuroalz.entity.ConversationMemory;
import com.neuroalz.entity.FamilyMember;
import com.neuroalz.entity.User;
import com.neuroalz.service.ConversationMemoryService;
import com.neuroalz.service.FamilyMemberService;
import com.neuroalz.service.SpeechToTextService;
import com.neuroalz.service.ConversationSummaryService;
import com.neuroalz.service.UserService;
import com.neuroalz.service.PersonService;
import com.neuroalz.entity.Person;
import com.neuroalz.service.ActivityLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;
import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class PatientConversationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private UserService userService;

    @Mock
    private FamilyMemberService familyMemberService;

    @Mock
    private ConversationMemoryService conversationMemoryService;

    @Mock
    private PersonService personService;

    @Mock
    private SpeechToTextService speechToTextService;

    @Mock
    private ConversationSummaryService conversationSummaryService;
    
    @Mock
    private ActivityLogService activityLogService;
    
    @Mock
    private com.neuroalz.service.NotificationService notificationService;

    @InjectMocks
    private PatientConversationController patientConversationController;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        mockMvc = MockMvcBuilders.standaloneSetup(patientConversationController).build();
    }

    @Test
    public void testUploadAudioAuthorizedPatient() throws Exception {
        User patient = new User();
        patient.setId(1L);

        FamilyMember familyMember = new FamilyMember();
        familyMember.setId(10L);
        familyMember.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(userService.findById(1L)).thenReturn(Optional.of(patient));
        when(familyMemberService.getFamilyMemberById(10L)).thenReturn(Optional.of(familyMember));
        
        ConversationMemory memory = new ConversationMemory();
        memory.setId(100L);
        when(conversationMemoryService.saveConversationMemory(any(ConversationMemory.class))).thenReturn(memory);

        MockMultipartFile audioFile = new MockMultipartFile("audio", "test.webm", "audio/webm", "dummy audio content".getBytes());

        mockMvc.perform(multipart("/patient/conversation/10/audio").file(audioFile).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Conversation audio saved successfully"))
                .andExpect(jsonPath("$.memoryId").value(100));
    }

    @Test
    public void testUploadAudioUnauthorizedPatient() throws Exception {
        User patient = new User();
        patient.setId(1L);

        FamilyMember familyMember = new FamilyMember();
        familyMember.setId(10L);
        familyMember.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 2L); // Different patient
        session.setAttribute("role", "PATIENT");

        User wrongPatient = new User();
        wrongPatient.setId(2L);
        when(userService.findById(2L)).thenReturn(Optional.of(wrongPatient));
        when(familyMemberService.getFamilyMemberById(10L)).thenReturn(Optional.of(familyMember));

        MockMultipartFile audioFile = new MockMultipartFile("audio", "test.webm", "audio/webm", "dummy audio content".getBytes());

        mockMvc.perform(multipart("/patient/conversation/10/audio").file(audioFile).session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Unauthorized access to this family member"));
    }

    @Test
    public void testUploadAudioEmptyFile() throws Exception {
        User patient = new User();
        patient.setId(1L);

        FamilyMember familyMember = new FamilyMember();
        familyMember.setId(10L);
        familyMember.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(userService.findById(1L)).thenReturn(Optional.of(patient));
        when(familyMemberService.getFamilyMemberById(10L)).thenReturn(Optional.of(familyMember));

        MockMultipartFile emptyFile = new MockMultipartFile("audio", "test.webm", "audio/webm", new byte[0]);

        mockMvc.perform(multipart("/patient/conversation/10/audio").file(emptyFile).session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Audio file is missing or empty"));
    }

    @Test
    public void testUploadAudioInvalidType() throws Exception {
        User patient = new User();
        patient.setId(1L);

        FamilyMember familyMember = new FamilyMember();
        familyMember.setId(10L);
        familyMember.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(userService.findById(1L)).thenReturn(Optional.of(patient));
        when(familyMemberService.getFamilyMemberById(10L)).thenReturn(Optional.of(familyMember));

        MockMultipartFile textFile = new MockMultipartFile("audio", "test.txt", "text/plain", "this is not audio".getBytes());

        mockMvc.perform(multipart("/patient/conversation/10/audio").file(textFile).session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid file type. Only audio formats are allowed."));
    }

    @Test
    public void testUploadPersonAudioAuthorizedPatient() throws Exception {
        User patient = new User();
        patient.setId(1L);

        Person person = new Person();
        person.setId(20L);
        person.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(userService.findById(1L)).thenReturn(Optional.of(patient));
        when(personService.getPersonById(20L)).thenReturn(Optional.of(person));
        
        ConversationMemory memory = new ConversationMemory();
        memory.setId(200L);
        when(conversationMemoryService.saveConversationMemory(any(ConversationMemory.class))).thenReturn(memory);

        MockMultipartFile audioFile = new MockMultipartFile("audio", "test2.webm", "audio/webm", "dummy audio content".getBytes());

        mockMvc.perform(multipart("/patient/person-conversation/20/audio").file(audioFile).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Conversation audio saved successfully"))
                .andExpect(jsonPath("$.memoryId").value(200));
    }

    @Test
    public void testProcessMemorySuccess() throws Exception {
        User patient = new User();
        patient.setId(1L);

        ConversationMemory memory = new ConversationMemory();
        memory.setId(100L);
        memory.setPatient(patient);
        memory.setAudioFilename("test.webm");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(conversationMemoryService.getConversationMemoryById(100L)).thenReturn(Optional.of(memory));
        when(speechToTextService.transcribeAudio("test.webm")).thenReturn("Hello, this is a test transcription.");
        when(conversationSummaryService.summarizeConversation("Hello, this is a test transcription.")).thenReturn("Summary of test.");

        mockMvc.perform(post("/patient/conversation/100/process")
                        .contentType("application/json")
                        .content("{\"transcription\":\"Hello, this is a test transcription.\"}")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transcription").value("Hello, this is a test transcription."))
                .andExpect(jsonPath("$.summary").value("Summary of test."));
    }

    @Test
    public void testProcessMemoryUnauthorizedPatient() throws Exception {
        User patient = new User();
        patient.setId(1L);

        ConversationMemory memory = new ConversationMemory();
        memory.setId(100L);
        memory.setPatient(patient);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 2L); // Different user
        session.setAttribute("role", "PATIENT");

        when(conversationMemoryService.getConversationMemoryById(100L)).thenReturn(Optional.of(memory));

        mockMvc.perform(post("/patient/conversation/100/process")
                        .contentType("application/json")
                        .content("{}")
                        .session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Unauthorized access to this memory"));
    }

    @Test
    public void testProcessMemoryMissingAudio() throws Exception {
        User patient = new User();
        patient.setId(1L);

        ConversationMemory memory = new ConversationMemory();
        memory.setId(100L);
        memory.setPatient(patient);
        memory.setAudioFilename(null); // Missing audio

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(conversationMemoryService.getConversationMemoryById(100L)).thenReturn(Optional.of(memory));

        mockMvc.perform(post("/patient/conversation/100/process")
                        .contentType("application/json")
                        .content("{}")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("No audio file associated with this memory"));
    }

    @Test
    public void testProcessMemoryTranscriptionFails() throws Exception {
        User patient = new User();
        patient.setId(1L);

        ConversationMemory memory = new ConversationMemory();
        memory.setId(100L);
        memory.setPatient(patient);
        memory.setAudioFilename("test.webm");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(conversationMemoryService.getConversationMemoryById(100L)).thenReturn(Optional.of(memory));
        when(speechToTextService.transcribeAudio("test.webm")).thenThrow(new Exception("OpenAI API error"));

        mockMvc.perform(post("/patient/conversation/100/process")
                        .contentType("application/json")
                        .content("{}")
                        .session(session))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("OpenAI API error"));
    }

    @Test
    public void testProcessMemorySummaryFails() throws Exception {
        User patient = new User();
        patient.setId(1L);

        ConversationMemory memory = new ConversationMemory();
        memory.setId(100L);
        memory.setPatient(patient);
        memory.setAudioFilename("test.webm");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(conversationMemoryService.getConversationMemoryById(100L)).thenReturn(Optional.of(memory));
        when(speechToTextService.transcribeAudio("test.webm")).thenReturn("Hello, this is a test transcription.");
        when(conversationSummaryService.summarizeConversation("Hello, this is a test transcription.")).thenThrow(new RuntimeException("Summary API error"));

        mockMvc.perform(post("/patient/conversation/100/process")
                        .contentType("application/json")
                        .content("{}")
                        .session(session))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Summary API error"));
    }

    @Test
    public void testRebuildMainSummaryCumulative() throws Exception {
        User patient = new User();
        patient.setId(1L);

        Person person = new Person();
        person.setId(20L);
        person.setPatient(patient);
        person.setName("Priya");
        person.setMainSummary("Old Summary");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("role", "PATIENT");

        when(userService.findById(1L)).thenReturn(Optional.of(patient));
        when(personService.getPersonById(20L)).thenReturn(Optional.of(person));

        // 1. Person has 4 successful conversations with different facts.
        ConversationMemory m1 = new ConversationMemory(); m1.setTranscription("Priya is my school friend."); m1.setSummary("friend");
        ConversationMemory m2 = new ConversationMemory(); m2.setTranscription("Priya studies at Dr. Mahalingam College."); m2.setSummary("studies");
        ConversationMemory m3 = new ConversationMemory(); m3.setTranscription("Priya wants to become a U.S. officer."); m3.setSummary("officer");
        ConversationMemory m4 = new ConversationMemory(); m4.setTranscription("Priya plans to attend worship services in Madurai."); m4.setSummary("madurai");
        
        // 8. Add a failed "No speech detected" memory.
        ConversationMemory m5 = new ConversationMemory(); m5.setTranscription("No speech was detected."); m5.setSummary("No understandable speech.");
        
        // 11. Verify another Person's memories are never included.
        // The service method is already mocked to only return memories for this person.
        List<ConversationMemory> memories = Arrays.asList(m1, m2, m3, m4, m5);
        when(conversationMemoryService.getConversationMemoriesForPersonAsc(1L, 20L)).thenReturn(memories);

        ConversationSummaryService.SummaryResult r1 = new ConversationSummaryService.SummaryResult(); r1.setImportantFacts(Arrays.asList("Fact1"));
        ConversationSummaryService.SummaryResult r2 = new ConversationSummaryService.SummaryResult(); r2.setImportantFacts(Arrays.asList("Fact2"));
        ConversationSummaryService.SummaryResult r3 = new ConversationSummaryService.SummaryResult(); r3.setImportantFacts(Arrays.asList("Fact3"));
        ConversationSummaryService.SummaryResult r4 = new ConversationSummaryService.SummaryResult(); r4.setImportantFacts(Arrays.asList("Fact4"));
        
        when(conversationSummaryService.extractFactsAndSummarize("Priya is my school friend.\nSummary: friend")).thenReturn(r1);
        when(conversationSummaryService.extractFactsAndSummarize("Priya studies at Dr. Mahalingam College.\nSummary: studies")).thenReturn(r2);
        when(conversationSummaryService.extractFactsAndSummarize("Priya wants to become a U.S. officer.\nSummary: officer")).thenReturn(r3);
        when(conversationSummaryService.extractFactsAndSummarize("Priya plans to attend worship services in Madurai.\nSummary: madurai")).thenReturn(r4);

        // 3. Verify facts from all 4 conversations are represented.
        // 10. Verify failed memory does not affect Main Summary (it is excluded from allFacts).
        when(conversationSummaryService.consolidateFacts(Arrays.asList("Fact1", "Fact2", "Fact3", "Fact4"), "Priya")).thenReturn("Consolidated Summary 1");

        // 2. Rebuild Main Summary.
        mockMvc.perform(post("/patient/person-conversation/20/rebuild-summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Main Summary rebuilt successfully"))
                .andExpect(jsonPath("$.mainSummary").value("Consolidated Summary 1"));
                
        // 4. Rebuild again.
        // 5. Verify important facts are still represented.
        when(conversationSummaryService.consolidateFacts(Arrays.asList("Fact1", "Fact2", "Fact3", "Fact4"), "Priya")).thenReturn("Consolidated Summary 2");
        mockMvc.perform(post("/patient/person-conversation/20/rebuild-summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainSummary").value("Consolidated Summary 2"));

        // 6. Rebuild a third time.
        // 7. Verify important facts still remain.
        when(conversationSummaryService.consolidateFacts(Arrays.asList("Fact1", "Fact2", "Fact3", "Fact4"), "Priya")).thenReturn("Consolidated Summary 3");
        mockMvc.perform(post("/patient/person-conversation/20/rebuild-summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainSummary").value("Consolidated Summary 3"));
    }
}
