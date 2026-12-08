package com.neuroalz.controller;

import com.neuroalz.entity.User;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private com.neuroalz.service.ActivityLogService activityLogService;

    @GetMapping("/register")
    public String showRegistrationForm(Model model) {
        model.addAttribute("user", new User());
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(@ModelAttribute User user,
                               @RequestParam("confirmPassword") String confirmPassword,
                               Model model) {
        
        if (!user.getPassword().equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match.");
            return "register";
        }

        if (userService.emailExists(user.getEmail())) {
            model.addAttribute("error", "Email is already registered.");
            return "register";
        }

        userService.registerUser(user);
        return "redirect:/login?registered=true";
    }

    @GetMapping("/login")
    public String showLoginForm() {
        return "login";
    }

    @PostMapping("/login")
    public String loginUser(@RequestParam("email") String email,
                            @RequestParam("password") String password,
                            HttpSession session,
                            Model model) {
        
        User user = userService.authenticateUser(email, password);

        if (user != null) {
            session.setAttribute("userId", user.getId());
            session.setAttribute("role", user.getRole());
            session.setAttribute("fullName", user.getFullName());

            if ("PATIENT".equals(user.getRole())) {
                activityLogService.logActivity(user, com.neuroalz.entity.ActivityType.LOGIN, "Logged in", "Patient logged into NeuroAlz AI");
                return "redirect:/patient/dashboard";
            } else {
                return "redirect:/caregiver/dashboard";
            }
        }

        model.addAttribute("error", "Invalid email or password.");
        return "login";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        if (session != null) {
            Long userId = (Long) session.getAttribute("userId");
            String role = (String) session.getAttribute("role");
            
            if (userId != null && "PATIENT".equals(role)) {
                activityLogService.logActivityByPatientId(userId, com.neuroalz.entity.ActivityType.LOGOUT, "Logged out", "Patient logged out of NeuroAlz AI");
            }
            session.invalidate();
        }
        return "redirect:/";
    }
}
