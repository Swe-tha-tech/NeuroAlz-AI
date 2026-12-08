package com.neuroalz.service;

import com.neuroalz.entity.FamilyMember;
import com.neuroalz.repository.FamilyMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class FamilyMemberService {

    @Autowired
    private FamilyMemberRepository familyMemberRepository;

    public FamilyMember saveFamilyMember(FamilyMember familyMember) {
        return familyMemberRepository.save(familyMember);
    }

    public List<FamilyMember> getFamilyMembersByPatientId(Long patientId) {
        return familyMemberRepository.findByPatientId(patientId);
    }

    public Optional<FamilyMember> getFamilyMemberById(Long id) {
        return familyMemberRepository.findById(id);
    }

    public void deleteFamilyMember(Long id) {
        familyMemberRepository.deleteById(id);
    }
}
