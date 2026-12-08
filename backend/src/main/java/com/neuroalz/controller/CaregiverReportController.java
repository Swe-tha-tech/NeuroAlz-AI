package com.neuroalz.controller;

import com.neuroalz.dto.PatientReportDto;
import com.neuroalz.entity.User;
import com.neuroalz.service.PatientCaregiverService;
import com.neuroalz.service.ReportService;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
public class CaregiverReportController {

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @Autowired
    private ReportService reportService;

    @GetMapping("/caregiver/reports")
    public String showReportsPage(
            @RequestParam(required = false) Long patientId,
            @RequestParam(defaultValue = "7") int days,
            HttpSession session,
            Model model) {

        Long caregiverId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (caregiverId == null) {
            return "redirect:/login";
        }

        if (!"CAREGIVER".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Patients cannot access caregiver reports");
        }

        Optional<User> caregiverOpt = userService.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return "redirect:/login";
        }
        User caregiver = caregiverOpt.get();

        int validatedDays = (days == 30) ? 30 : 7;
        List<User> patients = patientCaregiverService.getPatientsForCaregiver(caregiver);

        model.addAttribute("fullName", session.getAttribute("fullName"));
        model.addAttribute("patients", patients);
        model.addAttribute("days", validatedDays);

        if (patients.isEmpty()) {
            model.addAttribute("hasLinkedPatients", false);
            model.addAttribute("selectedPatientId", null);
            model.addAttribute("report", null);
            return "caregiver/reports";
        }

        model.addAttribute("hasLinkedPatients", true);
        Long targetPatientId = patientId != null ? patientId : patients.get(0).getId();

        boolean isLinked = patients.stream().anyMatch(p -> p.getId().equals(targetPatientId));
        if (!isLinked) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Patient is not linked to this caregiver");
        }

        model.addAttribute("selectedPatientId", targetPatientId);

        try {
            PatientReportDto report = reportService.generateReport(caregiver, targetPatientId, validatedDays);
            model.addAttribute("report", report);
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        } catch (SecurityException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
        }

        return "caregiver/reports";
    }

    @GetMapping("/api/caregiver/reports")
    @ResponseBody
    public ResponseEntity<?> getReportData(
            @RequestParam Long patientId,
            @RequestParam(defaultValue = "7") int days,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpSession session) {

        Long caregiverId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (caregiverId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }

        if (!"CAREGIVER".equals(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Access denied: Patients cannot access caregiver reports"));
        }

        if (patientId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Patient ID is required"));
        }

        Optional<User> caregiverOpt = userService.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Caregiver not found"));
        }
        User caregiver = caregiverOpt.get();

        try {
            PatientReportDto report;
            if (from != null && to != null) {
                report = reportService.generateReport(caregiver, patientId, from, to, 0);
            } else {
                report = reportService.generateReport(caregiver, patientId, days);
            }
            return ResponseEntity.ok(report);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }
}
