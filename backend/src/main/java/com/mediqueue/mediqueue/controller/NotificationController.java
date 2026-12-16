package com.mediqueue.mediqueue.controller;

import org.springframework.data.domain.Page;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mediqueue.mediqueue.dto.MarkAllNotificationsReadResponse;
import com.mediqueue.mediqueue.dto.NotificationResponse;
import com.mediqueue.mediqueue.dto.UnreadCountResponse;
import com.mediqueue.mediqueue.security.ClientIpResolver;
import com.mediqueue.mediqueue.service.NotificationService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Notification inbox shared by every signed-in role. Rows are always resolved from the
 * authenticated user's email, so one account can never read or change another account's inbox.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public Page<NotificationResponse> list(@RequestParam(defaultValue = "all") String filter,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "10") int size,
                                           Authentication authentication) {
        return notificationService.listForUser(authentication.getName(), filter, page, size);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(Authentication authentication) {
        return notificationService.unreadCount(authentication.getName());
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable Long id,
                                         Authentication authentication,
                                         HttpServletRequest httpRequest) {
        return notificationService.markRead(authentication.getName(), id,
                ClientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/read-all")
    public MarkAllNotificationsReadResponse markAllRead(Authentication authentication,
                                                        HttpServletRequest httpRequest) {
        return notificationService.markAllRead(authentication.getName(),
                ClientIpResolver.resolve(httpRequest));
    }
}
