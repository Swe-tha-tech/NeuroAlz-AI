package com.neuroalz.repository;

import com.neuroalz.entity.Notification;
import com.neuroalz.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientOrderByCreatedAtDesc(User recipient);
    List<Notification> findByRecipientAndReadFalseOrderByCreatedAtDesc(User recipient);
    long countByRecipientAndReadFalse(User recipient);
    Page<Notification> findByRecipientOrderByCreatedAtDesc(User recipient, Pageable pageable);
    
    // Duplicate check for idempotent notification creation
    Optional<Notification> findTopByRecipientAndRelatedEntityTypeAndRelatedEntityIdOrderByIdDesc(
        User recipient, String relatedEntityType, Long relatedEntityId
    );
}
