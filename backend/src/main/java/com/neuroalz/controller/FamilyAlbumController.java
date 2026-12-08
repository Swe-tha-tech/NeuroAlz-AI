package com.neuroalz.controller;

import com.neuroalz.entity.FamilyMember;
import com.neuroalz.entity.User;
import com.neuroalz.repository.PatientCaregiverRepository;
import com.neuroalz.service.FamilyMemberService;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Arrays;
import java.nio.file.StandardCopyOption;

@RestController
@RequestMapping("/api/family-members")
public class FamilyAlbumController {

    @Autowired
    private FamilyMemberService familyMemberService;

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverRepository patientCaregiverRepository;

    @Autowired
    private com.neuroalz.service.ActivityLogService activityLogService;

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

    // Helper: Map Entity to Response DTO format (prevents password exposure)
    private Map<String, Object> mapToResponse(FamilyMember fm) {
        return Map.of(
                "id", fm.getId(),
                "name", fm.getName(),
                "relation", fm.getRelation(),
                "description", fm.getDescription() != null ? fm.getDescription() : "",
                "memories", fm.getMemories() != null ? fm.getMemories() : "",
                "imageFilename", fm.getImageFilename() != null ? fm.getImageFilename() : ""
        );
    }

    private String saveImage(MultipartFile image) throws IOException {
        if (image == null || image.isEmpty()) {
            return null;
        }
        
        if (!ALLOWED_IMAGE_TYPES.contains(image.getContentType())) {
            throw new IllegalArgumentException("Invalid file type. Only JPEG, PNG, and WEBP are allowed.");
        }

        // 5MB limit check (handled by Spring as well, but good to double check)
        if (image.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("File size exceeds the 5MB limit.");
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
        
        // validate extension safely, if empty or invalid fall back to a safe default or rely on content type.
        // We ensure UUID filename.
        String newFilename = UUID.randomUUID().toString() + extension;
        Path filePath = uploadPath.resolve(newFilename);
        
        // Use Files.copy to avoid MultipartFile.transferTo relative path quirks, or pass absolute file.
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
            // Ensure we don't delete files outside the upload directory
            if (filePath.startsWith(uploadPath)) {
                Files.deleteIfExists(filePath);
            }
        } catch (IOException e) {
            // Log error, but don't fail the transaction
            System.err.println("Failed to delete old image: " + filename);
        }
    }

    @GetMapping("/patient/{patientId}")
    public ResponseEntity<?> getFamilyMembersForPatient(@PathVariable Long patientId, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not logged in");

        Optional<User> patientOpt = userService.findById(patientId);
        if (patientOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Patient not found");
        }

        User patient = patientOpt.get();
        if (!isAuthorized(userId, role, patient)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access to this patient's album");
        }

        List<Map<String, Object>> responseList = familyMemberService.getFamilyMembersByPatientId(patientId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
                
        // Only log if it's the PATIENT themselves requesting the list.
        if ("PATIENT".equals(role) && userId.equals(patientId)) {
            activityLogService.logActivity(patient, com.neuroalz.entity.ActivityType.FAMILY_ALBUM_VIEW, "Viewed family album", "Patient viewed the family album");
        }

        return ResponseEntity.ok(responseList);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getFamilyMember(@PathVariable Long id, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not logged in");

        Optional<FamilyMember> fmOpt = familyMemberService.getFamilyMemberById(id);
        if (fmOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Family member not found");
        }

        FamilyMember fm = fmOpt.get();
        if (!isAuthorized(userId, role, fm.getPatient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized access to this family member");
        }

        return ResponseEntity.ok(mapToResponse(fm));
    }

    @PostMapping
    public ResponseEntity<?> createFamilyMember(
            @RequestParam("patientId") Long patientId,
            @RequestParam("name") String name,
            @RequestParam("relation") String relation,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @RequestParam(value = "memories", required = false, defaultValue = "") String memories,
            @RequestParam(value = "image", required = false) MultipartFile image,
            HttpSession session) {
        
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not logged in");

        if (patientId == null || name == null || relation == null) {
            return ResponseEntity.badRequest().body("Missing required fields: patientId, name, or relation");
        }

        Optional<User> patientOpt = userService.findById(patientId);
        if (patientOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Patient not found");
        }

        User patient = patientOpt.get();
        if (!isAuthorized(userId, role, patient)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized to add to this patient's album");
        }

        FamilyMember fm = new FamilyMember();
        fm.setPatient(patient);
        fm.setName(name);
        fm.setRelation(relation);
        fm.setDescription(description);
        fm.setMemories(memories);

        try {
            if (image != null && !image.isEmpty()) {
                String filename = saveImage(image);
                fm.setImageFilename(filename);
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to upload image");
        }

        FamilyMember savedFm = familyMemberService.saveFamilyMember(fm);

        if ("PATIENT".equals(role)) {
            activityLogService.logActivity(patient, com.neuroalz.entity.ActivityType.FAMILY_PHOTO_ADDED, "Added family photo", "Patient added a photo to the family album");
        }

        return ResponseEntity.ok(mapToResponse(savedFm));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateFamilyMember(
            @PathVariable Long id,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "relation", required = false) String relation,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "memories", required = false) String memories,
            @RequestParam(value = "image", required = false) MultipartFile image,
            HttpSession session) {
        
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not logged in");

        Optional<FamilyMember> fmOpt = familyMemberService.getFamilyMemberById(id);
        if (fmOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Family member not found");
        }

        FamilyMember fm = fmOpt.get();
        if (!isAuthorized(userId, role, fm.getPatient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized to modify this family member");
        }

        if (name != null) fm.setName(name);
        if (relation != null) fm.setRelation(relation);
        if (description != null) fm.setDescription(description);
        if (memories != null) fm.setMemories(memories);

        try {
            if (image != null && !image.isEmpty()) {
                String oldFilename = fm.getImageFilename();
                String newFilename = saveImage(image);
                fm.setImageFilename(newFilename);
                if (oldFilename != null) {
                    deleteImage(oldFilename);
                }
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to upload new image");
        }

        FamilyMember updatedFm = familyMemberService.saveFamilyMember(fm);

        return ResponseEntity.ok(mapToResponse(updatedFm));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteFamilyMember(@PathVariable Long id, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Not logged in");

        Optional<FamilyMember> fmOpt = familyMemberService.getFamilyMemberById(id);
        if (fmOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Family member not found");
        }

        FamilyMember fm = fmOpt.get();
        if (!isAuthorized(userId, role, fm.getPatient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Unauthorized to delete this family member");
        }

        String oldImage = fm.getImageFilename();
        familyMemberService.deleteFamilyMember(id);
        
        if (oldImage != null) {
            deleteImage(oldImage);
        }

        return ResponseEntity.ok(Map.of("message", "Family member deleted successfully"));
    }
}
