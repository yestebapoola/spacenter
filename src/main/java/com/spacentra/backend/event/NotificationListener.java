package com.spacentra.backend.event;

import com.spacentra.backend.entity.Notification;
import com.spacentra.backend.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final NotificationRepository notificationRepository;

    @EventListener
    public void handleNotificationEvent(NotificationEvent event) {
        log.info("Received notification event for user {}: {}", event.getUserId(), event.getType());
        
        Notification notification = Notification.builder()
                .userId(event.getUserId())
                .type(event.getType())
                .message(event.getMessage())
                .isRead(false)
                .createdAt(LocalDateTime.now())
                .build();
                
        notificationRepository.save(notification);
    }
}
