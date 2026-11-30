package com.its.backend.service;

import com.its.backend.dto.NotificationDto;
import com.its.backend.enums.NotificationType;
import com.its.backend.enums.Role;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Notification;
import com.its.backend.model.User;
import com.its.backend.repository.NotificationRepository;
import com.its.backend.repository.UserRepository;
import com.its.backend.security.AuthUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.UUID;

/**
 * In-app notifications (saved in the database, shown by the bell icon) plus an optional e-mail copy.
 * The e-mail is sent only AFTER the surrounding transaction commits, so nobody is e-mailed about
 * something that was rolled back.
 */
@Service
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final String frontendUrl;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository,
                               EmailService emailService,
                               @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.frontendUrl = frontendUrl;
    }

    // ---------- creating (called by other services inside their own transaction) ----------

    @Transactional
    public void notify(User user, NotificationType type, String title, String message, String link) {
        notificationRepository.save(Notification.builder()
                .user(user).type(type).title(title).message(message).link(link).read(false).build());

        String to = user.getEmail();
        String body = message + (link == null ? "" : "\n\nOpen Incubify: " + frontendUrl + link);
        runAfterCommit(() -> emailService.send(to, "[Incubify] " + title, body));
    }

    @Transactional
    public void notifyAdmins(NotificationType type, String title, String message, String link) {
        for (User admin : userRepository.findByRole(Role.ADMIN)) {
            notify(admin, type, title, message, link);
        }
    }

    // ---------- reading (the bell icon) ----------

    public List<NotificationDto> getMyNotifications(AuthUser me) {
        return notificationRepository.findTop50ByUser_IdOrderByCreatedAtDesc(me.id()).stream()
                .map(NotificationDto::from).toList();
    }

    public long getUnreadCount(AuthUser me) {
        return notificationRepository.countByUser_IdAndReadFalse(me.id());
    }

    @Transactional
    public NotificationDto markRead(UUID id, AuthUser me) {
        Notification n = notificationRepository.findByIdAndUser_Id(id, me.id())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        n.setRead(true);
        return NotificationDto.from(notificationRepository.save(n));
    }

    @Transactional
    public int markAllRead(AuthUser me) {
        return notificationRepository.markAllRead(me.id());
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
