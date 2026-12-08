package com.neuroalz.controller;

import com.neuroalz.entity.ActivityLog;
import com.neuroalz.entity.User;
import com.neuroalz.repository.ActivityLogRepository;
import com.neuroalz.service.PatientCaregiverService;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/caregiver")
public class CaregiverApiController {

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy h:mm a");

    @GetMapping("/patients")
    public ResponseEntity<List<Map<String, String>>> getLinkedPatients(HttpSession session) {
        Long caregiverId = (Long) session.getAttribute("userId");
        if (caregiverId == null) {
            return ResponseEntity.status(401).build();
        }

        String role = (String) session.getAttribute("role");
        if (!"CAREGIVER".equals(role)) {
            return ResponseEntity.status(403).build();
        }

        Optional<User> caregiverOpt = userService.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return ResponseEntity.status(404).build();
        }

        List<User> patients = patientCaregiverService.getPatientsForCaregiver(caregiverOpt.get());
        List<Map<String, String>> responseList = new ArrayList<>();

        for (User patient : patients) {
            Map<String, String> patientData = new HashMap<>();
            patientData.put("id", patient.getId().toString());
            patientData.put("name", patient.getFullName());
            patientData.put("code", patient.getPatientCode());

            Optional<ActivityLog> latestActivityOpt = activityLogRepository.findFirstByPatientOrderByCreatedAtDesc(patient);
            if (latestActivityOpt.isPresent()) {
                ActivityLog latest = latestActivityOpt.get();
                String formattedTime = latest.getCreatedAt() != null 
                        ? latest.getCreatedAt().format(TIME_FORMATTER) 
                        : "Unknown";
                patientData.put("status", "Last active: " + formattedTime);
                patientData.put("lastActivity", latest.getTitle() != null ? latest.getTitle() : "Activity recorded");
                patientData.put("lastActivityTime", formattedTime);
                patientData.put("lastActivityDescription", latest.getTitle() != null ? latest.getTitle() : "");
                patientData.put("lastActivityType", latest.getActivityType() != null ? latest.getActivityType().name() : "");
            } else {
                patientData.put("status", "No activity recorded");
                patientData.put("lastActivity", "No activity yet");
                patientData.put("lastActivityTime", "");
                patientData.put("lastActivityDescription", "No activity yet");
                patientData.put("lastActivityType", "");
            }
            responseList.add(patientData);
        }

        return ResponseEntity.ok(responseList);
    }
}
