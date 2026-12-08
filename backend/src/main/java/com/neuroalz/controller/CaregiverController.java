package com.neuroalz.controller;

import com.neuroalz.entity.User;
import com.neuroalz.service.PatientCaregiverService;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

@Controller
@RequestMapping("/caregiver")
public class CaregiverController {

    @Autowired
    private UserService userService;

    @Autowired
    private PatientCaregiverService patientCaregiverService;

    @GetMapping("/link-patient")
    public String showLinkPatientForm() {
        return "caregiver/link-patient";
    }

    @PostMapping("/link-patient")
    public String linkPatient(@RequestParam(value = "patientCode", required = false) String patientCode,
                              HttpSession session,
                              Model model) {
        
        Long caregiverId = session != null ? (Long) session.getAttribute("userId") : null;
        if (caregiverId == null) {
            return "redirect:/login";
        }

        Optional<User> caregiverOpt = userService.findById(caregiverId);
        if (caregiverOpt.isEmpty()) {
            return "redirect:/login";
        }
        
        String cleanPatientCode = patientCode != null ? patientCode.trim() : "";
        Optional<User> patientOpt = userService.findByPatientCode(cleanPatientCode);

        if (patientOpt.isEmpty()) {
            model.addAttribute("error", "Patient not found.");
            return "caregiver/link-patient";
        }

        User patient = patientOpt.get();
        if (!"PATIENT".equals(patient.getRole())) {
            model.addAttribute("error", "Invalid patient code.");
            return "caregiver/link-patient";
        }

        boolean linked = patientCaregiverService.linkPatientToCaregiver(patient, caregiverOpt.get());
        if (linked) {
            model.addAttribute("success", "Patient linked successfully.");
        } else {
            model.addAttribute("error", "Failed to link. Patient may already be linked.");
        }

        return "caregiver/link-patient";
    }
}
