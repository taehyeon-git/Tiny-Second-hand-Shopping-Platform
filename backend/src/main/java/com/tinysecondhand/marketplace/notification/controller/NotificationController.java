package com.tinysecondhand.marketplace.notification.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.notification.dto.NotificationDtos;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public Page<NotificationDtos.NotificationResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return notifications.list(CurrentUser.require().id(), page, size);
    }

    @GetMapping("/unread-count")
    public NotificationDtos.UnreadCount unread() {
        return new NotificationDtos.UnreadCount(notifications.unread(CurrentUser.require().id()));
    }

    @PatchMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@PathVariable Long id) {
        notifications.read(CurrentUser.require().id(), id);
    }

    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll() {
        notifications.readAll(CurrentUser.require().id());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        notifications.delete(CurrentUser.require().id(), id);
    }

    @GetMapping("/preferences")
    public NotificationDtos.Preferences preferences() {
        return notifications.preferences(CurrentUser.require().id());
    }

    @PutMapping("/preferences")
    public NotificationDtos.Preferences preferences(@RequestBody NotificationDtos.Preferences request) {
        return notifications.updatePreferences(CurrentUser.require().id(), request);
    }
}
