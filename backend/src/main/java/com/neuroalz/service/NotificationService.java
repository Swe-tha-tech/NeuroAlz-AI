package com.neuroalz.service;

import com.neuroalz.dto.NotificationResponse;
import com.neuroalz.entity.Notification;
import com.neuroalz.entity.NotificationType;
import com.neuroalz.entity.User;
import com.neuroalz.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    @Autowired
    private NotificationRepository notificationRepository;

    @Transactional
    public void createNotification(User recipient, NotificationType type, String title, String message, String relatedEntityType, Long relatedEntityId) {
        // Simple duplicate protection for stable entity-based notifications
        if (relatedEntityType != null && relatedEntityId != null) {
            Optional<Notification> existing = notificationRepository.findTopByRecipientAndRelatedEntityTypeAndRelatedEntityIdOrderByIdDesc(
                    recipient, relatedEntityType, relatedEntityId);
            
            // For SAFETY_ALERT we might get multiple alerts with different states but wait,
            // The instructions say: "Do NOT create it repeatedly every scheduler minute."
            // "Where a source event has a stable ID, use: relatedEntityType + relatedEntityId + recipient to prevent duplicate notifications when appropriate."
            if (existing.isPresent() && existing.get().getType() == type) {
                return; // Already notified for this exact state transition
            }
        }

        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRelatedEntityType(relatedEntityType);
        notification.setRelatedEntityId(relatedEntityId);
        notification.setRead(false);
        
        notificationRepository.save(notification);
    }

    @Transactional
    public void createNotification(User recipient, NotificationType type, String title, String message) {
        createNotification(recipient, type, title, message, null, null);
    }

    public List<NotificationResponse> getUserNotifications(User recipient, int limit) {
        int actualLimit = Math.min(limit, 50);
        Page<Notification> page = notificationRepository.findByRecipientOrderByCreatedAtDesc(recipient, PageRequest.of(0, actualLimit));
        return page.getContent().stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public long getUnreadCount(User recipient) {
        return notificationRepository.countByRecipientAndReadFalse(recipient);
    }

    @Transactional
    public void markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found"));
        
        if (!notification.getRecipient().getId().equals(userId)) {
            throw new IllegalArgumentException("Unauthorized to modify this notification");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);
        }
    }

    @Transactional
    public void markAllAsRead(User recipient) {
        List<Notification> unread = notificationRepository.findByRecipientAndReadFalseOrderByCreatedAtDesc(recipient);
        for (Notification n : unread) {
            n.setRead(true);
            n.setReadAt(LocalDateTime.now());
        }
        notificationRepository.saveAll(unread);
    }

    private NotificationResponse mapToResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType().name(),
                n.getTitle(),
                n.getMessage(),
                n.getRelatedEntityType(),
                n.getRelatedEntityId(),
                n.isRead(),
                n.getCreatedAt(),
                n.getReadAt()
        );
    }
}
