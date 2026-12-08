package com.neuroalz.controller;

import com.neuroalz.entity.Person;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.entity.PatientCaregiver;
import com.neuroalz.service.PersonService;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/people")
public class PersonApiController {

    @Autowired
    private PersonService personService;

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private com.neuroalz.service.ConversationMemoryService conversationMemoryService;

    @Autowired
    private com.neuroalz.service.ActivityLogService activityLogService;
    
    @Autowired
    private com.neuroalz.service.NotificationService notificationService;

    @Autowired
    private com.neuroalz.repository.FaceReferenceRepository faceReferenceRepository;

    @Value("${file.upload-dir}")
    private String uploadDir;

    private static final List<String> ALLOWED_IMAGE_TYPES = Arrays.asList(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );

    // Helper: Check Authorization
    private boolean isAuthorized(Long loggedInUserId, String role, User patient) {
        if (loggedInUserId == null || role == null || patient == null) {
            return false;
        }

        if ("PATIENT".equals(role)) {
            return loggedInUserId.equals(patient.getId());
        } else if ("CAREGIVER".equals(role)) {
            Optional<User> caregiverOpt = userService.findById(loggedInUserId);
            if (caregiverOpt.isPresent()) {
                return patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiverOpt.get());
            }
        }
        return false;
    }

    private Map<String, Object> mapToResponse(Person p) {
        Map<String, Object> response = new HashMap<>();
        response.put("id", p.getId());
        response.put("name", p.getName());
        response.put("relationship", p.getRelationship());
        response.put("description", p.getDescription() != null ? p.getDescription() : "");
        response.put("dateOfBirth", p.getDateOfBirth() != null ? p.getDateOfBirth().toString() : "");
        response.put("phone", p.getPhone() != null ? p.getPhone() : "");
        response.put("email", p.getEmail() != null ? p.getEmail() : "");
        response.put("address", p.getAddress() != null ? p.getAddress() : "");
        response.put("importantNotes", p.getImportantNotes() != null ? p.getImportantNotes() : "");
        response.put("imageFilename", p.getImageFilename() != null ? p.getImageFilename() : "");
        response.put("mainSummary", p.getMainSummary() != null ? p.getMainSummary() : "");
        response.put("status", p.getStatus().name());
        response.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
        response.put("updatedAt", p.getUpdatedAt() != null ? p.getUpdatedAt().toString() : "");
        return response;
    }

    private String saveImage(MultipartFile image) throws IOException {
        if (image == null || image.isEmpty()) {
            return null;
        }

        if (!ALLOWED_IMAGE_TYPES.contains(image.getContentType())) {
            throw new IllegalArgumentException("Invalid file type. Only JPEG, PNG, and WEBP are allowed.");
        }

        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        String originalFilename = image.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.lastIndexOf(".") > 0) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        String newFilename = UUID.randomUUID().toString() + extension;
        Path filePath = uploadPath.resolve(newFilename);

        Files.copy(image.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        return newFilename;
    }

    private void deleteImage(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            return;
        }
        try {
            Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path filePath = uploadPath.resolve(filename).normalize();
            if (filePath.startsWith(uploadPath)) {
                Files.deleteIfExists(filePath);
            }
        } catch (IOException e) {
            System.err.println("Failed to delete old image: " + filename);
        }
    }

    @GetMapping
    public ResponseEntity<?> getPeopleForPatient(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }

        List<Map<String, Object>> responseList = personService.getPeopleByPatientId(userId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return ResponseEntity.ok(responseList);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getPerson(@PathVariable Long id, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not logged in"));

        Optional<Person> personOpt = personService.getPersonById(id);
        if (personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Person not found"));
        }

        Person person = personOpt.get();
        if (!isAuthorized(userId, role, person.getPatient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this person"));
        }
        
        if ("CAREGIVER".equals(role) && !"VERIFIED".equals(person.getStatus().name())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Caregiver cannot view an unapproved person"));
        }

        return ResponseEntity.ok(mapToResponse(person));
    }

    @GetMapping("/{id}/memories")
    public ResponseEntity<?> getMemoriesForPerson(@PathVariable Long id, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not logged in"));

        Optional<Person> personOpt = personService.getPersonById(id);
        if (personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Person not found"));
        }

        Person person = personOpt.get();
        if (!isAuthorized(userId, role, person.getPatient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized access to this person"));
        }

        List<com.neuroalz.entity.ConversationMemory> memories = conversationMemoryService.getConversationMemoriesForPerson(person.getPatient().getId(), id);
        
        List<Map<String, Object>> response = memories.stream().map(m -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", m.getId());
            map.put("transcription", m.getTranscription());
            map.put("summary", m.getSummary());
            map.put("audioFilename", m.getAudioFilename());
            map.put("createdAt", m.getCreatedAt() != null ? m.getCreatedAt().toString() : "");
            return map;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<?> createPerson(
            @RequestParam("name") String name,
            @RequestParam("relationship") String relationship,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @RequestParam(value = "dateOfBirth", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateOfBirth,
            @RequestParam(value = "phone", required = false, defaultValue = "") String phone,
            @RequestParam(value = "email", required = false, defaultValue = "") String email,
            @RequestParam(value = "address", required = false, defaultValue = "") String address,
            @RequestParam(value = "importantNotes", required = false, defaultValue = "") String importantNotes,
            @RequestParam(value = "image", required = false) MultipartFile image,
            HttpSession session) {

        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }

        Optional<User> patientOpt = userService.findById(userId);
        if (patientOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Patient not found"));
        }

        User patient = patientOpt.get();

        Person person = new Person();
        person.setPatient(patient);
        person.setName(name);
        person.setRelationship(relationship);
        person.setDescription(description);
        person.setDateOfBirth(dateOfBirth);
        person.setPhone(phone);
        person.setEmail(email);
        person.setAddress(address);
        person.setImportantNotes(importantNotes);

        try {
            if (image != null && !image.isEmpty()) {
                String filename = saveImage(image);
                person.setImageFilename(filename);
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Failed to upload image"));
        }

        Person savedPerson = personService.savePerson(person);
        
        if ("PATIENT".equals(role)) {
            activityLogService.logActivity(patient, com.neuroalz.entity.ActivityType.PERSON_ADDED, "Added a person", "Patient added a new person");
            
            // Notify caregivers
            java.util.List<PatientCaregiver> links = patientCaregiverRepository.findByPatient(patient);
            for (PatientCaregiver link : links) {
                notificationService.createNotification(
                    link.getCaregiver(),
                    com.neuroalz.entity.NotificationType.PERSON_ADDED,
                    "New person added",
                    "A patient has added a new person that needs caregiver review.",
                    "PERSON",
                    savedPerson.getId()
                );
            }
        }

        return ResponseEntity.ok(mapToResponse(savedPerson));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updatePerson(
            @PathVariable Long id,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "relationship", required = false) String relationship,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "dateOfBirth", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateOfBirth,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "email", required = false) String email,
            @RequestParam(value = "address", required = false) String address,
            @RequestParam(value = "importantNotes", required = false) String importantNotes,
            @RequestParam(value = "image", required = false) MultipartFile image,
            HttpSession session) {
        
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not logged in"));

        Optional<Person> personOpt = personService.getPersonById(id);
        if (personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Person not found"));
        }

        Person person = personOpt.get();
        if (!isAuthorized(userId, role, person.getPatient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized to modify this person"));
        }

        if (name != null) person.setName(name);
        if (relationship != null) person.setRelationship(relationship);
        if (description != null) person.setDescription(description);
        if (dateOfBirth != null) person.setDateOfBirth(dateOfBirth);
        if (phone != null) person.setPhone(phone);
        if (email != null) person.setEmail(email);
        if (address != null) person.setAddress(address);
        if (importantNotes != null) person.setImportantNotes(importantNotes);

        try {
            if (image != null && !image.isEmpty()) {
                String oldFilename = person.getImageFilename();
                String newFilename = saveImage(image);
                person.setImageFilename(newFilename);
                if (oldFilename != null) {
                    deleteImage(oldFilename);
                }
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Failed to upload new image"));
        }

        Person updatedPerson = personService.savePerson(person);

        return ResponseEntity.ok(mapToResponse(updatedPerson));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletePerson(@PathVariable Long id, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not logged in"));

        Optional<Person> personOpt = personService.getPersonById(id);
        if (personOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Person not found"));
        }

        Person person = personOpt.get();
        if (!isAuthorized(userId, role, person.getPatient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Unauthorized to delete this person"));
        }

        // Collect person-specific image file references before deleting database records
        List<String> filesToDelete = new java.util.ArrayList<>();
        if (person.getImageFilename() != null && !person.getImageFilename().trim().isEmpty()) {
            filesToDelete.add(person.getImageFilename());
        }

        Optional<com.neuroalz.entity.FaceReference> faceRefOpt = faceReferenceRepository.findByPersonId(id);
        if (faceRefOpt.isPresent()) {
            String refImage = faceRefOpt.get().getReferenceImageFilename();
            if (refImage != null && !refImage.trim().isEmpty() && !filesToDelete.contains(refImage)) {
                filesToDelete.add(refImage);
            }
        }

        personService.deletePerson(id);
        
        for (String file : filesToDelete) {
            deleteImage(file);
        }

        return ResponseEntity.ok(Map.of("message", "Person deleted successfully"));
    }
}
