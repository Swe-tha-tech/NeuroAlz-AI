package com.neuroalz.service;

import com.neuroalz.entity.ConversationMemory;
import com.neuroalz.repository.ConversationMemoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ConversationMemoryService {

    @Autowired
    private ConversationMemoryRepository conversationMemoryRepository;

    public ConversationMemory saveConversationMemory(ConversationMemory conversationMemory) {
        return conversationMemoryRepository.save(conversationMemory);
    }

    public List<ConversationMemory> getConversationMemories(Long patientId, Long familyMemberId) {
        return conversationMemoryRepository.findByPatientIdAndFamilyMemberIdOrderByCreatedAtDesc(patientId, familyMemberId);
    }

    public Optional<ConversationMemory> getLatestConversationMemory(Long patientId, Long familyMemberId) {
        return conversationMemoryRepository.findFirstByPatientIdAndFamilyMemberIdOrderByCreatedAtDesc(patientId, familyMemberId);
    }

    public List<ConversationMemory> getConversationMemoriesForPerson(Long patientId, Long personId) {
        return conversationMemoryRepository.findByPatientIdAndPersonIdOrderByCreatedAtDesc(patientId, personId);
    }

    public List<ConversationMemory> getConversationMemoriesForPersonAsc(Long patientId, Long personId) {
        return conversationMemoryRepository.findByPatientIdAndPersonIdOrderByCreatedAtAsc(patientId, personId);
    }

    public Optional<ConversationMemory> getConversationMemoryById(Long id) {
        return conversationMemoryRepository.findById(id);
    }
}
