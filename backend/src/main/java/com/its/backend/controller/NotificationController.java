package com.its.backend.controller;

import com.its.backend.dto.NotificationDto;
import com.its.backend.security.AuthUser;
import com.its.backend.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Every logged-in user only ever sees their own notifications. */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public List<NotificationDto> getMine(@AuthenticationPrincipal AuthUser me) {
        return notificationService.getMyNotifications(me);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal AuthUser me) {
        return Map.of("count", notificationService.getUnreadCount(me));
    }

    @PutMapping("/{id}/read")
    public NotificationDto markRead(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        return notificationService.markRead(id, me);
    }

    @PutMapping("/read-all")
    public Map<String, Integer> markAllRead(@AuthenticationPrincipal AuthUser me) {
        return Map.of("updated", notificationService.markAllRead(me));
    }
}
