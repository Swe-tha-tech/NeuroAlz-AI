package com.neuroalz.service;

import com.neuroalz.entity.User;
import com.neuroalz.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Random;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public User registerUser(User user) {
        // Hash password
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        if ("PATIENT".equals(user.getRole())) {
            // Generate unique patient code
            user.setPatientCode(generateUniquePatientCode());
        }

        return userRepository.save(user);
    }

    public User authenticateUser(String email, String rawPassword) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (passwordEncoder.matches(rawPassword, user.getPassword())) {
                return user;
            }
        }
        return null;
    }

    public boolean emailExists(String email) {
        return userRepository.findByEmail(email).isPresent();
    }

    public Optional<User> findByPatientCode(String patientCode) {
        return userRepository.findByPatientCode(patientCode);
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    private String generateUniquePatientCode() {
        String code;
        Random random = new Random();
        do {
            int num = 1000 + random.nextInt(9000); // 4-digit number
            code = "PAT" + num;
        } while (userRepository.findByPatientCode(code).isPresent());
        return code;
    }
}
