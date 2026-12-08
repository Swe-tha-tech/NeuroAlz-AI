package com.neuroalz.controller;

import com.neuroalz.entity.ConversationMemory;
import com.neuroalz.entity.FamilyMember;
import com.neuroalz.entity.User;
import com.neuroalz.service.ConversationMemoryService;
import com.neuroalz.service.FamilyMemberService;
import com.neuroalz.service.SpeechToTextService;
import com.neuroalz.service.ConversationSummaryService;
import com.neuroalz.service.UserService;
import com.neuroalz.entity.Person;
import com.neuroalz.service.PersonService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

@Controller
public class PatientConversationController {

    @Autowired
    private UserService userService;

    @Autowired
    private FamilyMemberService familyMemberService;

    @Autowired
    private ConversationMemoryService conversationMemoryService;

    @Autowired
    private SpeechToTextService speechToTextService;

    @Autowired
    private ConversationSummaryService conversationSummaryService;

    @Autowired
    private PersonService personService;

    @Autowired
    private com.neuroalz.service.ActivityLogService activityLogService;
    
    @Autowired
    private com.neuroalz.service.NotificationService notificationService;

    @GetMapping("/patient/conversation/{familyMemberId}")
    public String patientConversationPage(@PathVariable Long familyMemberId, HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        
        if (userId == null) {
            return "redirect:/login";
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }

        Optional<FamilyMember> fmOpt = familyMemberService.getFamilyMemberById(familyMemberId);
        if (fmOpt.isEmpty()) {
            return "redirect:/patient/family-album";
        }

        FamilyMember familyMember = fmOpt.get();

        // Ensure the family member belongs to the logged-in patient
        if (!familyMember.getPatient().getId().equals(userId)) {
            return "redirect:/patient/family-album"; // Unauthorized, redirect back
        }

        List<ConversationMemory> memories = conversationMemoryService.getConversationMemories(userId, familyMemberId);

        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        model.addAttribute("familyMember", familyMember);
        model.addAttribute("memories", memories);
        
        return "patient/conversation-memory";
    }

    @GetMapping("/patient/person-conversation/{personId}")
    public String patientPersonConversationPage(@PathVariable Long personId, HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        
        if (userId == null) {
            return "redirect:/login";
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }

        Optional<Person> personOpt = personService.getPersonById(personId);
        if (personOpt.isEmpty()) {
            return "redirect:/patient/dashboard";
        }

        Person person = personOpt.get();

        // Ensure the person belongs to the logged-in patient
        if (!person.getPatient().getId().equals(userId)) {
            return "redirect:/patient/dashboard"; // Unauthorized, redirect back
        }

        List<ConversationMemory> memories = conversationMemoryService.getConversationMemoriesForPerson(userId, personId);

        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        model.addAttribute("person", person);
        model.addAttribute("memories", memories);
        
        return "patient/conversation-memory";
    }

    private static final List<String> ALLOWED_AUDIO_TYPES = Arrays.asList(
            "audio/webm", "audio/wav", "audio/mpeg", "audio/ogg", "audio/mp4", "audio/webm;codecs=opus", "video/webm"
    );

    @PostMapping("/patient/conversation/{familyMemberId}/audio")
    @ResponseBody
    public ResponseEntity<?> uploadConversationAudio(@PathVariable Long familyMemberId,
                                                     @RequestParam("audio") MultipartFile audio,
                                                     HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "User not found"));
        }

        Optional<FamilyMember> fmOpt = familyMemberService.getFamilyMemberById(familyMemberId);
        if (fmOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Family member not found"));
        }

        FamilyMember familyMember = fmOpt.get();

        // Ensure the family member belongs to the logged-in patient
        if (!familyMember.getPatient().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this family member"));
        }

        if (audio == null || audio.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Audio file is missing or empty"));
        }

        String contentType = audio.getContentType();
        boolean isAllowed = false;
        if (contentType != null) {
            for (String allowed : ALLOWED_AUDIO_TYPES) {
                if (contentType.startsWith(allowed)) {
                    isAllowed = true;
                    break;
                }
            }
        }
        
        if (!isAllowed) {
             return ResponseEntity.badRequest().body(Map.of("error", "Invalid file type. Only audio formats are allowed."));
        }

        try {
            Path uploadPath = Paths.get("uploads/conversations/").toAbsolutePath().normalize();
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String originalFilename = audio.getOriginalFilename();
            String extension = ".webm";
            if (originalFilename != null && originalFilename.lastIndexOf(".") > 0) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }

            String newFilename = UUID.randomUUID().toString() + extension;
            Path filePath = uploadPath.resolve(newFilename);

            Files.copy(audio.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            ConversationMemory memory = new ConversationMemory();
            memory.setPatient(userOpt.get());
            memory.setFamilyMember(familyMember);
            memory.setAudioFilename(newFilename);
            
            ConversationMemory savedMemory = conversationMemoryService.saveConversationMemory(memory);
            
            activityLogService.logActivity(userOpt.get(), com.neuroalz.entity.ActivityType.CONVERSATION_RECORDED, "Recorded a conversation", "Patient recorded a conversation");

            return ResponseEntity.ok(Map.of(
                "message", "Conversation audio saved successfully",
                "audioUrl", "/uploads/conversations/" + newFilename,
                "memoryId", savedMemory.getId()
            ));

        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Failed to upload audio"));
        }
    }

    @PostMapping("/patient/person-conversation/{personId}/audio")
    @ResponseBody
    public ResponseEntity<?> uploadPersonConversationAudio(@PathVariable Long personId,
                                                           @RequestParam("audio") MultipartFile audio,
                                                           HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "User not found"));
        }

        Optional<Person> personOpt = personService.getPersonById(personId);
        if (personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Person not found"));
        }

        Person person = personOpt.get();

        if (!person.getPatient().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this person"));
        }

        if (audio == null || audio.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Audio file is missing or empty"));
        }

        String contentType = audio.getContentType();
        boolean isAllowed = false;
        if (contentType != null) {
            for (String allowed : ALLOWED_AUDIO_TYPES) {
                if (contentType.startsWith(allowed)) {
                    isAllowed = true;
                    break;
                }
            }
        }
        
        if (!isAllowed) {
             return ResponseEntity.badRequest().body(Map.of("error", "Invalid file type. Only audio formats are allowed."));
        }
        
        System.out.println("[SERVER AUDIO] content type: " + contentType);
        System.out.println("[SERVER AUDIO] original filename: " + audio.getOriginalFilename());
        System.out.println("[SERVER AUDIO] uploaded size: " + audio.getSize());

        try {
            Path uploadPath = Paths.get("uploads/conversations/").toAbsolutePath().normalize();
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String originalFilename = audio.getOriginalFilename();
            String extension = ".webm";
            if (originalFilename != null && originalFilename.lastIndexOf(".") > 0) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }

            String newFilename = UUID.randomUUID().toString() + extension;
            Path filePath = uploadPath.resolve(newFilename);

            Files.copy(audio.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
            
            long savedSize = Files.size(filePath);
            System.out.println("[SERVER AUDIO] saved path: " + filePath.toString());
            System.out.println("[SERVER AUDIO] saved file size: " + savedSize);
            
            if (savedSize <= 0) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Saved file is empty"));
            }

            ConversationMemory memory = new ConversationMemory();
            memory.setPatient(userOpt.get());
            memory.setPerson(person);
            memory.setAudioFilename(newFilename);
            
            ConversationMemory savedMemory = conversationMemoryService.saveConversationMemory(memory);
            
            activityLogService.logActivity(userOpt.get(), com.neuroalz.entity.ActivityType.CONVERSATION_RECORDED, "Recorded a conversation", "Patient recorded a conversation");

            return ResponseEntity.ok(Map.of(
                "message", "Conversation audio saved successfully",
                "audioUrl", "/uploads/conversations/" + newFilename,
                "memoryId", savedMemory.getId()
            ));

        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Failed to upload audio"));
        }
    }

    @PostMapping("/patient/conversation/{memoryId}/process")
    @ResponseBody
    public ResponseEntity<?> processConversationMemory(@PathVariable Long memoryId, @RequestBody Map<String, String> payload, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }

        Optional<ConversationMemory> memoryOpt = conversationMemoryService.getConversationMemoryById(memoryId);
        if (memoryOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Memory not found"));
        }

        ConversationMemory memory = memoryOpt.get();

        // Verify ownership
        if (!memory.getPatient().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this memory"));
        }

        String audioFilename = memory.getAudioFilename();
        if (audioFilename == null || audioFilename.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No audio file associated with this memory"));
        }

        try {
            // Step 1: Local Whisper Transcription
            String transcription = speechToTextService.transcribeAudio(audioFilename);
            memory.setTranscription(transcription);
            conversationMemoryService.saveConversationMemory(memory); // Save early so we don't lose transcription

            // Step 2: Summary
            String summary = "";
            if (memory.getPerson() != null) {
                Person person = memory.getPerson();
                ConversationSummaryService.SummaryResult result = conversationSummaryService.extractFactsAndSummarize(transcription);
                summary = result.getConversationSummary();
                
                String newMainSummary = conversationSummaryService.combineFactsWithMainSummary(
                        result.getImportantFacts(), person.getMainSummary(), person.getName());
                
                person.setMainSummary(newMainSummary);
                personService.savePerson(person);
            } else {
                summary = conversationSummaryService.summarizeConversation(transcription);
            }
            
            memory.setSummary(summary);
            conversationMemoryService.saveConversationMemory(memory);
            
            activityLogService.logActivity(memory.getPatient(), com.neuroalz.entity.ActivityType.CONVERSATION_PROCESSED, "Processed a conversation", "Conversation was transcribed and summarized");
            
            notificationService.createNotification(
                memory.getPatient(),
                com.neuroalz.entity.NotificationType.CONVERSATION_PROCESSED,
                "Conversation processed",
                "Your conversation has been successfully transcribed and summarized.",
                "CONVERSATION_MEMORY",
                memory.getId()
            );

            return ResponseEntity.ok(Map.of(
                    "message", "Memory processed successfully",
                    "transcription", transcription,
                    "summary", summary,
                    "mainSummary", memory.getPerson() != null ? memory.getPerson().getMainSummary() : ""
            ));

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/patient/person-conversation/{personId}/demo")
    @ResponseBody
    public ResponseEntity<?> processPersonDemoConversation(@PathVariable Long personId, @RequestBody Map<String, String> payload, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");
        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        
        Optional<User> userOpt = userService.findById(userId);
        Optional<Person> personOpt = personService.getPersonById(personId);
        if (userOpt.isEmpty() || personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "User or Person not found"));
        }
        
        Person person = personOpt.get();
        if (!person.getPatient().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this person"));
        }

        try {
            String transcription = payload.get("transcription");
            if (transcription == null || transcription.trim().isEmpty()) {
                transcription = "No speech was detected.";
            }

            ConversationMemory memory = new ConversationMemory();
            memory.setPatient(userOpt.get());
            memory.setPerson(person);
            memory.setAudioFilename("demo_mode_no_audio.webm");
            memory.setTranscription(transcription);
            conversationMemoryService.saveConversationMemory(memory);

            String summary = "";
            ConversationSummaryService.SummaryResult result = conversationSummaryService.extractFactsAndSummarize(transcription);
            summary = result.getConversationSummary();
            
            String newMainSummary = conversationSummaryService.combineFactsWithMainSummary(
                    result.getImportantFacts(), person.getMainSummary(), person.getName());
            
            person.setMainSummary(newMainSummary);
            personService.savePerson(person);
            
            memory.setSummary(summary);
            conversationMemoryService.saveConversationMemory(memory);
            
            activityLogService.logActivity(memory.getPatient(), com.neuroalz.entity.ActivityType.CONVERSATION_PROCESSED, "Processed a conversation", "Conversation was transcribed and summarized");
            
            notificationService.createNotification(
                memory.getPatient(),
                com.neuroalz.entity.NotificationType.CONVERSATION_PROCESSED,
                "Conversation processed",
                "Your conversation has been successfully transcribed and summarized.",
                "CONVERSATION_MEMORY",
                memory.getId()
            );

            return ResponseEntity.ok(Map.of(
                    "message", "Demo memory processed successfully",
                    "transcription", transcription,
                    "summary", summary,
                    "mainSummary", person.getMainSummary() != null ? person.getMainSummary() : ""
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/patient/person-conversation/{personId}/rebuild-summary")
    @ResponseBody
    public ResponseEntity<?> rebuildPersonMainSummary(@PathVariable Long personId, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");
        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }

        Optional<User> userOpt = userService.findById(userId);
        Optional<Person> personOpt = personService.getPersonById(personId);
        if (userOpt.isEmpty() || personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "User or Person not found"));
        }

        Person person = personOpt.get();
        if (!person.getPatient().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this person"));
        }

        try {
            List<ConversationMemory> previousMemories = conversationMemoryService.getConversationMemoriesForPersonAsc(userId, person.getId());
            
            List<String> allFacts = new ArrayList<>();
            for (ConversationMemory m : previousMemories) {
                if (m.getTranscription() != null 
                        && !m.getTranscription().trim().isEmpty() 
                        && !m.getTranscription().equalsIgnoreCase("No speech was detected.") 
                        && !m.getTranscription().toLowerCase().contains("could not detect understandable speech")) {
                    
                    String textToExtract = m.getTranscription();
                    if (m.getSummary() != null && !m.getSummary().isEmpty() && !m.getSummary().toLowerCase().contains("no understandable") && !m.getSummary().toLowerCase().contains("error")) {
                         textToExtract += "\nSummary: " + m.getSummary();
                    }
                    ConversationSummaryService.SummaryResult res = conversationSummaryService.extractFactsAndSummarize(textToExtract);
                    if (res.getImportantFacts() != null) {
                        allFacts.addAll(res.getImportantFacts());
                    }
                }
            }

            if (allFacts.isEmpty()) {
                return ResponseEntity.ok(Map.of(
                        "message", "No valid previous facts found to rebuild from.",
                        "mainSummary", person.getMainSummary() != null ? person.getMainSummary() : ""
                ));
            }

            String newMainSummary = conversationSummaryService.consolidateFacts(allFacts, person.getName());
            person.setMainSummary(newMainSummary);
            personService.savePerson(person);

            return ResponseEntity.ok(Map.of(
                    "message", "Main Summary rebuilt successfully",
                    "mainSummary", newMainSummary
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/patient/conversation/{familyMemberId}/demo")
    @ResponseBody
    public ResponseEntity<?> processFamilyMemberDemoConversation(@PathVariable Long familyMemberId, @RequestBody Map<String, String> payload, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");
        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        
        Optional<User> userOpt = userService.findById(userId);
        Optional<FamilyMember> fmOpt = familyMemberService.getFamilyMemberById(familyMemberId);
        if (userOpt.isEmpty() || fmOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "User or Family Member not found"));
        }
        
        FamilyMember familyMember = fmOpt.get();
        if (!familyMember.getPatient().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this family member"));
        }

        try {
            String transcription = payload.get("transcription");
            if (transcription == null || transcription.trim().isEmpty()) {
                transcription = "No speech was detected.";
            }

            ConversationMemory memory = new ConversationMemory();
            memory.setPatient(userOpt.get());
            memory.setFamilyMember(familyMember);
            memory.setAudioFilename("demo_mode_no_audio.webm");
            memory.setTranscription(transcription);
            conversationMemoryService.saveConversationMemory(memory);

            String summary = conversationSummaryService.summarizeConversation(transcription);
            memory.setSummary(summary);
            conversationMemoryService.saveConversationMemory(memory);
            
            activityLogService.logActivity(memory.getPatient(), com.neuroalz.entity.ActivityType.CONVERSATION_PROCESSED, "Processed a conversation", "Conversation was transcribed and summarized");
            
            notificationService.createNotification(
                memory.getPatient(),
                com.neuroalz.entity.NotificationType.CONVERSATION_PROCESSED,
                "Conversation processed",
                "Your conversation has been successfully transcribed and summarized.",
                "CONVERSATION_MEMORY",
                memory.getId()
            );

            return ResponseEntity.ok(Map.of(
                    "message", "Demo memory processed successfully",
                    "transcription", transcription,
                    "summary", summary
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }
}
