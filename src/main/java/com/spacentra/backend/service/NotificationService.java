package com.spacentra.backend.service;

import com.spacentra.backend.entity.Notification;
import com.spacentra.backend.event.NotificationEvent;
import com.spacentra.backend.repository.NotificationRepository;
import com.spacentra.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {
    
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    
    @EventListener
    public void handleNotificationEvent(NotificationEvent event) {
        log.info("Received notification event for user {}: {}", event.getUserId(), event.getMessage());
        
        // 1. Save to database for in-app display
        Notification notification = Notification.builder()
                .userId(event.getUserId())
                .type(event.getType())
                .message(event.getMessage())
                .build();
        notificationRepository.save(notification);
        
        // 2. Send Email
        userRepository.findById(event.getUserId()).ifPresent(user -> {
            String subject = "Spacentra Update: " + event.getType().name().replace("_", " ");
            emailService.sendEmail(user.getEmail(), subject, event.getMessage());
        });
    }

    public List<Notification> getNotificationsForUser(String userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
    
    public void markAsRead(String id) {
        notificationRepository.findById(id).ifPresent(notification -> {
            notification.setRead(true);
            notificationRepository.save(notification);
        });
    }
}
