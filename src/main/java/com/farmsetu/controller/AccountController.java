package com.farmsetu.controller;

import com.farmsetu.dto.CommonDtos.*;
import com.farmsetu.security.CustomUserDetails;
import com.farmsetu.service.NotificationService;
import com.farmsetu.service.ProfileService;
import com.farmsetu.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Endpoints for any logged-in user: profile, addresses, notifications, reports. */
@RestController
@RequestMapping("/api")
public class AccountController {

    private final ProfileService profiles;
    private final NotificationService notifications;
    private final ReportService reportService;

    public AccountController(ProfileService profiles, NotificationService notifications, ReportService reportService) {
        this.profiles = profiles;
        this.notifications = notifications;
        this.reportService = reportService;
    }

    // ---- profile
    @GetMapping("/profile")
    public ProfileDto profile(@AuthenticationPrincipal CustomUserDetails me) {
        return profiles.get(me.getId());
    }

    @PutMapping("/profile")
    public ProfileDto updateProfile(@AuthenticationPrincipal CustomUserDetails me,
                                    @Valid @RequestBody ProfileUpdateRequest req) {
        return profiles.update(me.getId(), req);
    }

    @PutMapping("/profile/password")
    public MessageResponse changePassword(@AuthenticationPrincipal CustomUserDetails me,
                                          @Valid @RequestBody PasswordChangeRequest req) {
        profiles.changePassword(me.getId(), req);
        return new MessageResponse("Password changed.");
    }

    // ---- addresses
    @GetMapping("/addresses")
    public List<AddressDto> addresses(@AuthenticationPrincipal CustomUserDetails me) {
        return profiles.listAddresses(me.getId());
    }

    @PostMapping("/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    public AddressDto addAddress(@AuthenticationPrincipal CustomUserDetails me,
                                 @Valid @RequestBody AddressRequest req) {
        return profiles.addAddress(me.getId(), req);
    }

    @PutMapping("/addresses/{id}")
    public AddressDto updateAddress(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                                    @Valid @RequestBody AddressRequest req) {
        return profiles.updateAddress(me.getId(), id, req);
    }

    // ---- notifications
    @GetMapping("/notifications")
    public List<NotificationDto> notifications(@AuthenticationPrincipal CustomUserDetails me) {
        return notifications.latest(me.getId());
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Long> unread(@AuthenticationPrincipal CustomUserDetails me) {
        return Map.of("count", notifications.unreadCount(me.getId()));
    }

    @PostMapping("/notifications/{id}/read")
    public MessageResponse markRead(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id) {
        notifications.markRead(me.getId(), id);
        return new MessageResponse("OK");
    }

    @PostMapping("/notifications/read-all")
    public MessageResponse markAllRead(@AuthenticationPrincipal CustomUserDetails me) {
        notifications.markAllRead(me.getId());
        return new MessageResponse("OK");
    }

    // ---- reports (complaints about a product, user or review)
    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse report(@AuthenticationPrincipal CustomUserDetails me, @Valid @RequestBody ReportRequest req) {
        reportService.report(me.getId(), req);
        return new MessageResponse("Thank you. The administrator will review your report.");
    }
}
