package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.announcement.AnnouncementSaveRequest;
import com.jianwei.supervision.service.AnnouncementService;
import com.jianwei.supervision.vo.announcement.AnnouncementItemVO;
import com.jianwei.supervision.vo.announcement.AnnouncementListVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping("/announcements")
    public ApiResponse<AnnouncementListVO> listAnnouncements(@RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) String type,
                                                             @RequestParam(defaultValue = "1") Long page,
                                                             @RequestParam(defaultValue = "20") Long pageSize) {
        return ApiResponse.success(announcementService.listPublicAnnouncements(keyword, type, UserContextHolder.getUserId(), page, pageSize));
    }

    @GetMapping("/admin/announcements")
    public ApiResponse<AnnouncementListVO> listManageableAnnouncements(@RequestParam(required = false) String keyword,
                                                                       @RequestParam(required = false) String type,
                                                                       @RequestParam(required = false) Integer status,
                                                                       @RequestParam(defaultValue = "1") Long page,
                                                                       @RequestParam(defaultValue = "20") Long pageSize) {
        return ApiResponse.success(announcementService.listManageableAnnouncements(keyword, type, status, UserContextHolder.getUserId(), page, pageSize));
    }

    @PostMapping("/admin/announcements")
    public ApiResponse<Object> createAnnouncement(@Valid @RequestBody AnnouncementSaveRequest request) {
        return ApiResponse.success(java.util.Map.of("id", announcementService.createAnnouncement(request, UserContextHolder.getUserId())));
    }

    @PutMapping("/admin/announcements/{id}")
    public ApiResponse<Object> updateAnnouncement(@PathVariable Long id, @Valid @RequestBody AnnouncementSaveRequest request) {
        announcementService.updateAnnouncement(id, request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @DeleteMapping("/admin/announcements/{id}")
    public ApiResponse<Object> deleteAnnouncement(@PathVariable Long id) {
        announcementService.deleteAnnouncement(id, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @PostMapping("/announcements/{id}/read")
    public ApiResponse<Object> markAnnouncementRead(@PathVariable Long id) {
        announcementService.markAnnouncementRead(id, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @GetMapping("/notifications")
    public ApiResponse<AnnouncementListVO> listNotifications(@RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) String type,
                                                             @RequestParam(required = false) Boolean onlyUnread,
                                                             @RequestParam(defaultValue = "1") Long page,
                                                             @RequestParam(defaultValue = "20") Long pageSize) {
        return ApiResponse.success(announcementService.listNotifications(keyword, type, onlyUnread, UserContextHolder.getUserId(), page, pageSize));
    }

    @GetMapping("/notifications/{id}")
    public ApiResponse<AnnouncementItemVO> notificationDetail(@PathVariable Long id) {
        return ApiResponse.success(announcementService.notificationDetail(id, UserContextHolder.getUserId()));
    }

    @PostMapping("/notifications/{id}/read")
    public ApiResponse<Object> markRead(@PathVariable Long id) {
        announcementService.markNotificationRead(id, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @PostMapping("/notifications/read-all")
    public ApiResponse<Object> markAllRead() {
        announcementService.markAllNotificationsRead(UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @GetMapping("/notifications/unread-count")
    public ApiResponse<Object> unreadCount() {
        return ApiResponse.success(java.util.Map.of("unreadCount", announcementService.unreadNotificationCount(UserContextHolder.getUserId())));
    }

    @PostMapping("/admin/notifications")
    public ApiResponse<Object> createNotification(@Valid @RequestBody AnnouncementSaveRequest request) {
        return ApiResponse.success(java.util.Map.of("id", announcementService.createNotification(request, UserContextHolder.getUserId())));
    }

    @PutMapping("/admin/notifications/{id}")
    public ApiResponse<Object> updateNotification(@PathVariable Long id, @Valid @RequestBody AnnouncementSaveRequest request) {
        announcementService.updateNotification(id, request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @DeleteMapping("/admin/notifications/{id}")
    public ApiResponse<Object> deleteNotification(@PathVariable Long id) {
        announcementService.deleteNotification(id, UserContextHolder.getUserId());
        return ApiResponse.success();
    }
}
