package com.neuroalz.controller;

import com.neuroalz.entity.User;
import com.neuroalz.service.NotificationService;
import com.neuroalz.service.PatientCaregiverService;
import com.neuroalz.service.PersonService;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import com.neuroalz.dto.CaregiverLocationAlertDto;
import com.neuroalz.dto.CaregiverPatientDto;
import com.neuroalz.entity.ActivityLog;
import com.neuroalz.entity.ActivityType;
import com.neuroalz.entity.MedicationLog;
import com.neuroalz.entity.MedicationLogStatus;
import com.neuroalz.entity.SafetyAlert;
import com.neuroalz.repository.ActivityLogRepository;
import com.neuroalz.repository.MedicationLogRepository;
import com.neuroalz.repository.SafetyAlertRepository;
import com.neuroalz.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private PersonService personService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MedicationLogRepository medicationLogRepository;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private SafetyAlertRepository safetyAlertRepository;

    @GetMapping("/patient/dashboard")
    public String patientDashboard(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        Optional<User> userOpt = userService.findById(userId);
        
        if (userOpt.isPresent()) {
            model.addAttribute("userId", userId);
            model.addAttribute("patientCode", userOpt.get().getPatientCode());
            model.addAttribute("fullName", userOpt.get().getFullName());
        }

        return "patient/dashboard";
    }

    @GetMapping("/caregiver/dashboard")
    public String caregiverDashboard(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("fullName", fullName);
        
        Optional<User> userOpt = userId != null ? userService.findById(userId) : Optional.empty();
        if (userOpt.isPresent()) {
            User caregiver = userOpt.get();
            List<User> patients = patientCaregiverService.getPatientsForCaregiver(caregiver);
            model.addAttribute("patientCount", patients.size());
            long pendingCount = personService.countPendingPeopleForPatients(patients);
            model.addAttribute("pendingPeopleCount", pendingCount);
            long unreadNotifications = notificationService.getUnreadCount(caregiver);
            model.addAttribute("unreadNotificationCount", unreadNotifications);
        } else {
            model.addAttribute("patientCount", 0);
            model.addAttribute("pendingPeopleCount", 0);
            model.addAttribute("unreadNotificationCount", 0);
        }
        
        return "caregiver/dashboard";
    }

    // --- PATIENT PLACEHOLDERS ---

    @GetMapping("/patient/family-album")
    public String patientFamilyAlbum(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/family-album";
    }

    @GetMapping("/patient/people")
    public String patientPeople(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/people";
    }

    @GetMapping("/patient/mind-games")
    public String patientMindGames(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/mind-games";
    }

    @GetMapping("/patient/mind-games/memory-match")
    public String patientMemoryMatch(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/memory-match";
    }

    @GetMapping("/patient/mind-games/sequence-recall")
    public String patientSequenceRecall(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/sequence-recall";
    }

    @GetMapping("/patient/mind-games/find-different")
    public String patientFindDifferent(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/find-different";
    }

    @GetMapping("/patient/mind-games/arrow-clear")
    public String patientArrowClear(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/arrow-clear";
    }

    @GetMapping("/patient/mind-games/pattern-recall")
    public String patientPatternRecall(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/pattern-recall";
    }

    @GetMapping({"/patient/medications", "/patient/reminders"})
    public String patientMedications(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/medications";
    }

    @GetMapping("/patient/location")
    public String patientLocation(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/location";
    }

    @GetMapping("/patient/progress")
    public String patientProgress(HttpSession session, Model model) {
        Long userId = session != null ? (Long) session.getAttribute("userId") : null;
        String role = session != null ? (String) session.getAttribute("role") : null;

        if (userId == null) {
            return "redirect:/login";
        }

        if (!"PATIENT".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Only patients can view patient progress");
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }

        User patient = userOpt.get();
        model.addAttribute("userId", patient.getId());
        model.addAttribute("fullName", patient.getFullName());
        model.addAttribute("patientCode", patient.getPatientCode());

        // 1. Medication adherence metrics
        List<MedicationLog> medLogs = medicationLogRepository.findByPatientOrderByScheduledDateDescScheduledTimeDesc(patient);
        long takenCount = medLogs.stream().filter(l -> l.getStatus() == MedicationLogStatus.TAKEN).count();
        long skippedCount = medLogs.stream().filter(l -> l.getStatus() == MedicationLogStatus.SKIPPED).count();
        long missedCount = medLogs.stream().filter(l -> l.getStatus() == MedicationLogStatus.MISSED).count();
        long totalCompleted = takenCount + skippedCount + missedCount;

        int adherencePercent = totalCompleted > 0 ? (int) Math.round(((double) takenCount / totalCompleted) * 100) : 0;

        model.addAttribute("medicationsTaken", takenCount);
        model.addAttribute("medicationsSkipped", skippedCount);
        model.addAttribute("medicationsMissed", missedCount);
        model.addAttribute("totalMedicationLogs", medLogs.size());
        model.addAttribute("adherencePercent", adherencePercent);

        // Recent medication logs (up to 5 for calm readability)
        List<MedicationLog> recentMedLogs = medLogs.stream().limit(5).collect(Collectors.toList());
        model.addAttribute("recentMedLogs", recentMedLogs);

        // 2. Mind games metrics (only persisted records, without inventing scores)
        List<ActivityLog> recentActivities = activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc(patient);
        long gamesPlayed = recentActivities.stream()
                .filter(a -> a.getActivityType() == ActivityType.MEMORY_GAME_PLAYED)
                .count();
        model.addAttribute("gamesPlayedCount", gamesPlayed);

        // 3. Recent milestones and activities (up to 8 for calm, simple display)
        List<ActivityLog> displayActivities = recentActivities.stream().limit(8).collect(Collectors.toList());
        model.addAttribute("recentActivities", displayActivities);

        return "patient/progress";
    }

    @GetMapping("/patient/notifications")
    public String patientNotifications(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        return "patient/notifications";
    }

    @GetMapping("/patient/profile")
    public String patientProfile(HttpSession session, Model model) {
        Long userId = session != null ? (Long) session.getAttribute("userId") : null;
        String role = session != null ? (String) session.getAttribute("role") : null;

        if (userId == null) {
            return "redirect:/login";
        }

        if (!"PATIENT".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Only patients can view patient profile");
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }

        User patient = userOpt.get();
        populatePatientProfileModel(model, patient);
        return "patient/profile";
    }

    @PostMapping("/patient/profile")
    public String updatePatientProfile(
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String phone,
            HttpSession session,
            Model model) {

        Long userId = session != null ? (Long) session.getAttribute("userId") : null;
        String role = session != null ? (String) session.getAttribute("role") : null;

        if (userId == null) {
            return "redirect:/login";
        }

        if (!"PATIENT".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Only patients can update patient profile");
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }

        User patient = userOpt.get();

        // Server-side validation and sanitization
        String sanitizedName = fullName != null ? fullName.trim() : "";
        if (sanitizedName.isEmpty()) {
            model.addAttribute("error", "Full name cannot be empty.");
            populatePatientProfileModel(model, patient);
            return "patient/profile";
        }
        if (sanitizedName.length() > 100) {
            model.addAttribute("error", "Full name cannot exceed 100 characters.");
            populatePatientProfileModel(model, patient);
            return "patient/profile";
        }

        String sanitizedPhone = phone != null ? phone.trim() : "";
        if (!sanitizedPhone.isEmpty()) {
            if (sanitizedPhone.length() > 20) {
                model.addAttribute("error", "Phone number cannot exceed 20 characters.");
                populatePatientProfileModel(model, patient);
                return "patient/profile";
            }
            if (!sanitizedPhone.matches("^[+0-9()\\s-]{1,20}$")) {
                model.addAttribute("error", "Phone number contains invalid characters. Use digits, spaces, +, -, and ( ).");
                populatePatientProfileModel(model, patient);
                return "patient/profile";
            }
        }

        // Apply permitted edits only. Protected fields (email, role, patientCode, password, id) are NEVER touched.
        patient.setFullName(sanitizedName);
        patient.setPhone(sanitizedPhone.isEmpty() ? null : sanitizedPhone);
        userRepository.save(patient);

        // Update session fullName for consistency across navbar/sidebar
        session.setAttribute("fullName", sanitizedName);

        model.addAttribute("success", "Profile updated successfully.");
        populatePatientProfileModel(model, patient);
        return "patient/profile";
    }

    private void populatePatientProfileModel(Model model, User patient) {
        model.addAttribute("userId", patient.getId());
        model.addAttribute("fullName", patient.getFullName());
        model.addAttribute("email", patient.getEmail());
        model.addAttribute("phone", patient.getPhone());
        model.addAttribute("patientCode", patient.getPatientCode());
        model.addAttribute("role", patient.getRole());
        model.addAttribute("createdAt", patient.getCreatedAt());
        if (patient.getCreatedAt() != null) {
            model.addAttribute("formattedCreatedAt", patient.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("MMMM d, yyyy")));
        } else {
            model.addAttribute("formattedCreatedAt", "—");
        }
    }

    // --- CAREGIVER PLACEHOLDERS ---

    @GetMapping("/caregiver/patients")
    public String caregiverPatients(HttpSession session, Model model) {
        Long caregiverId = session != null ? (Long) session.getAttribute("userId") : null;
        String role = session != null ? (String) session.getAttribute("role") : null;

        if (caregiverId == null) {
            return "redirect:/login";
        }

        if (!"CAREGIVER".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Patients cannot access caregiver directory");
        }

        Optional<User> caregiverOpt = userService.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return "redirect:/login";
        }

        User caregiver = caregiverOpt.get();
        List<User> linkedPatients = patientCaregiverService.getPatientsForCaregiver(caregiver);

        List<CaregiverPatientDto> patientDtos = linkedPatients.stream()
                .map(CaregiverPatientDto::fromUser)
                .collect(Collectors.toList());

        model.addAttribute("fullName", session.getAttribute("fullName"));
        model.addAttribute("patients", patientDtos);
        model.addAttribute("patientCount", patientDtos.size());
        model.addAttribute("hasLinkedPatients", !patientDtos.isEmpty());

        long pendingPeopleCount = personService.countPendingPeopleForPatients(linkedPatients);
        model.addAttribute("pendingPeopleCount", pendingPeopleCount);

        long unreadNotifications = notificationService.getUnreadCount(caregiver);
        model.addAttribute("unreadNotificationCount", unreadNotifications);

        return "caregiver/patients";
    }

    @GetMapping("/caregiver/activities")
    public String caregiverActivities(Model model, HttpSession session) {
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("fullName", fullName);
        return "caregiver/activity";
    }

    @GetMapping("/caregiver/medications")
    public String caregiverMedications(HttpSession session, Model model) {
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("fullName", fullName);
        return "caregiver/medications";
    }

    @GetMapping("/caregiver/location-alerts")
    public String caregiverLocationAlerts(
            @RequestParam(required = false) Long patientId,
            HttpSession session,
            Model model) {
        Long caregiverId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");
        String fullName = (String) session.getAttribute("fullName");

        if (caregiverId == null || !"CAREGIVER".equals(role)) {
            return "redirect:/login";
        }

        Optional<User> caregiverOpt = userRepository.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return "redirect:/login";
        }
        User caregiver = caregiverOpt.get();

        List<User> linkedPatients = patientCaregiverService.getPatientsForCaregiver(caregiver);
        List<CaregiverPatientDto> patientDtos = linkedPatients.stream()
                .map(CaregiverPatientDto::fromUser)
                .collect(Collectors.toList());

        List<SafetyAlert> rawAlerts;
        if (patientId != null) {
            // Validate that the requested patientId belongs to a linked patient
            boolean isLinked = linkedPatients.stream().anyMatch(p -> p.getId().equals(patientId));
            if (!isLinked) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unauthorized access to patient alerts");
            }
            Optional<User> selectedPatientOpt = linkedPatients.stream()
                    .filter(p -> p.getId().equals(patientId))
                    .findFirst();
            rawAlerts = selectedPatientOpt.map(user -> safetyAlertRepository.findByPatientOrderByCreatedAtDesc(user))
                    .orElse(List.of());
        } else {
            if (linkedPatients.isEmpty()) {
                rawAlerts = List.of();
            } else {
                rawAlerts = safetyAlertRepository.findByPatientInOrderByCreatedAtDesc(linkedPatients);
            }
        }

        List<CaregiverLocationAlertDto> alertDtos = rawAlerts.stream()
                .map(CaregiverLocationAlertDto::fromEntity)
                .collect(Collectors.toList());

        long activeCount = alertDtos.stream().filter(CaregiverLocationAlertDto::isActive).count();
        long resolvedCount = alertDtos.size() - activeCount;

        model.addAttribute("fullName", fullName);
        model.addAttribute("patients", patientDtos);
        model.addAttribute("alerts", alertDtos);
        model.addAttribute("selectedPatientId", patientId);
        model.addAttribute("totalAlertsCount", alertDtos.size());
        model.addAttribute("activeAlertsCount", activeCount);
        model.addAttribute("resolvedAlertsCount", resolvedCount);

        long pendingPeople = personService.countPendingPeopleForPatients(linkedPatients);
        model.addAttribute("pendingPeopleCount", pendingPeople);
        long unreadNotifs = notificationService.getUnreadCount(caregiver);
        model.addAttribute("unreadNotificationCount", unreadNotifs);

        return "caregiver/location-alerts";
    }

    @GetMapping("/caregiver/family-album")
    public String caregiverFamilyAlbum(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("fullName", fullName);
        return "caregiver/family-album";
    }

    @GetMapping("/caregiver/people-approval")
    public String caregiverPeopleApproval(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("fullName", fullName);
        return "caregiver/people-approval";
    }

    @GetMapping("/caregiver/geofence")
    public String caregiverGeofence(HttpSession session, Model model) {
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("fullName", fullName);
        return "caregiver/geofence";
    }

    @GetMapping("/patient/person-profile/{id}")
    public String patientPersonProfile(@org.springframework.web.bind.annotation.PathVariable Long id, HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        model.addAttribute("personId", id);
        return "patient/person-profile";
    }

    @GetMapping("/caregiver/person-profile/{id}")
    public String caregiverPersonProfile(@org.springframework.web.bind.annotation.PathVariable Long id, HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("userId", userId);
        model.addAttribute("fullName", fullName);
        model.addAttribute("personId", id);
        return "caregiver/person-profile";
    }

    @GetMapping("/caregiver/notifications")
    public String caregiverNotifications(HttpSession session, Model model) {
        Long caregiverId = session != null ? (Long) session.getAttribute("userId") : null;
        String role = session != null ? (String) session.getAttribute("role") : null;

        if (caregiverId == null) {
            return "redirect:/login";
        }

        if (!"CAREGIVER".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Patients cannot access caregiver notifications");
        }

        String fullName = (String) session.getAttribute("fullName");
        model.addAttribute("fullName", fullName);

        Optional<User> userOpt = userService.findById(caregiverId);
        if (userOpt.isPresent()) {
            User caregiver = userOpt.get();
            long unreadNotifications = notificationService.getUnreadCount(caregiver);
            model.addAttribute("unreadNotificationCount", unreadNotifications);

            List<User> patients = patientCaregiverService.getPatientsForCaregiver(caregiver);
            long pendingCount = personService.countPendingPeopleForPatients(patients);
            model.addAttribute("pendingPeopleCount", pendingCount);
        } else {
            model.addAttribute("unreadNotificationCount", 0);
            model.addAttribute("pendingPeopleCount", 0);
        }

        return "caregiver/notifications";
    }
}
