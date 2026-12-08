package com.neuroalz.repository;

import com.neuroalz.entity.ConversationMemory;
import com.neuroalz.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationMemoryRepository extends JpaRepository<ConversationMemory, Long> {
    
    List<ConversationMemory> findByPatientIdAndFamilyMemberIdOrderByCreatedAtDesc(Long patientId, Long familyMemberId);

    Optional<ConversationMemory> findFirstByPatientIdAndFamilyMemberIdOrderByCreatedAtDesc(Long patientId, Long familyMemberId);

    List<ConversationMemory> findByPatientIdAndPersonIdOrderByCreatedAtDesc(Long patientId, Long personId);
    
    List<ConversationMemory> findByPatientIdAndPersonIdOrderByCreatedAtAsc(Long patientId, Long personId);

    List<ConversationMemory> findByPatientAndCreatedAtBetweenOrderByCreatedAtDesc(User patient, LocalDateTime start, LocalDateTime end);

    List<ConversationMemory> findByPatientOrderByCreatedAtDesc(User patient);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ConversationMemory c SET c.person = null WHERE c.person.id = :personId")
    void clearPersonReferences(@Param("personId") Long personId);
}
