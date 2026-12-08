package com.neuroalz.controller;

import com.neuroalz.entity.FaceReference;
import com.neuroalz.entity.Person;
import com.neuroalz.entity.PersonStatus;
import com.neuroalz.entity.User;
import com.neuroalz.repository.FaceReferenceRepository;
import com.neuroalz.repository.PersonRepository;
import com.neuroalz.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/face-recognition")
public class FaceRecognitionApiController {

    @Autowired
    private UserService userService;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private FaceReferenceRepository faceReferenceRepository;

    @GetMapping("/people")
    public ResponseEntity<?> getVerifiedPeopleForRecognition(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        String role = (String) session.getAttribute("role");

        if (userId == null || !"PATIENT".equals(role)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Unauthorized: Only patients can access recognition data"));
        }

        Optional<User> patientOpt = userService.findById(userId);
        if (patientOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Patient not found"));
        }

        User patient = patientOpt.get();
        List<Person> verifiedPeople = personRepository.findByPatientInAndStatusOrderByCreatedAtDesc(List.of(patient), PersonStatus.VERIFIED);
        
        List<Map<String, Object>> responseList = new ArrayList<>();
        
        for (Person p : verifiedPeople) {
            Optional<FaceReference> refOpt = faceReferenceRepository.findByPersonId(p.getId());
            if (refOpt.isPresent() && refOpt.get().getReferenceImageFilename() != null) {
                FaceReference ref = refOpt.get();
                responseList.add(Map.of(
                        "id", p.getId(),
                        "name", p.getName(),
                        "relationship", p.getRelationship(),
                        "description", p.getDescription() != null ? p.getDescription() : "",
                        "referenceImageUrl", "/uploads/family-photos/" + ref.getReferenceImageFilename()
                ));
            }
        }

        return ResponseEntity.ok(responseList);
    }
}
