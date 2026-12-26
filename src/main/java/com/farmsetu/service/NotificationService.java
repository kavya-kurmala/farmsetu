package com.farmsetu.service;

import com.farmsetu.dto.CommonDtos.NotificationDto;
import com.farmsetu.entity.Notification;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.NotificationRepository;
import com.farmsetu.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;

    public NotificationService(NotificationRepository notifications, UserRepository users) {
        this.notifications = notifications;
        this.users = users;
    }

    /** Creates an in-app notification. Joins the caller's transaction when there is one. */
    @Transactional
    public void notify(Long userId, String message, String link) {
        Notification n = new Notification();
        n.setUser(users.getReferenceById(userId));
        n.setMessage(message.length() > 500 ? message.substring(0, 500) : message);
        n.setLink(link);
        notifications.save(n);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> latest(Long userId) {
        return notifications.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> new NotificationDto(n.getId(), n.getMessage(), n.getLink(), n.isReadFlag(), n.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notifications.countByUserIdAndReadFlagFalse(userId);
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        Notification n = notifications.findById(notificationId)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("Notification not found."));
        n.setReadFlag(true);
    }

    @Transactional
    public void markAllRead(Long userId) {
        for (Notification n : notifications.findByUserIdAndReadFlagFalse(userId)) {
            n.setReadFlag(true);
        }
    }
}
