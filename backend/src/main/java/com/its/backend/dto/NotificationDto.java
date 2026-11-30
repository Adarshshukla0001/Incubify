package com.its.backend.dto;

import com.its.backend.enums.NotificationType;
import com.its.backend.model.Notification;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationDto(UUID id, NotificationType type, String title, String message, String link,
                              boolean read, LocalDateTime createdAt) {

    public static NotificationDto from(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink(),
                n.isRead(), n.getCreatedAt());
    }
}
