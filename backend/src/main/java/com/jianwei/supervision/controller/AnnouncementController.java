package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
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

    @GetMapping("/notifications")
    public ApiResponse<AnnouncementListVO> list(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String type,
                                                @RequestParam(required = false) Boolean onlyUnread,
                                                @RequestParam(defaultValue = "1") Long userId,
                                                @RequestParam(defaultValue = "1") Long page,
                                                @RequestParam(defaultValue = "20") Long pageSize) {
        return ApiResponse.success(announcementService.list(keyword, type, onlyUnread, userId, page, pageSize));
    }

    @GetMapping("/notifications/{id}")
    public ApiResponse<AnnouncementItemVO> detail(@PathVariable Long id,
                                                  @RequestParam(defaultValue = "1") Long userId) {
        return ApiResponse.success(announcementService.detail(id, userId));
    }

    @PostMapping("/notifications/{id}/read")
    public ApiResponse<Object> markRead(@PathVariable Long id,
                                        @RequestParam(defaultValue = "1") Long userId) {
        announcementService.markRead(id, userId);
        return ApiResponse.success();
    }

    @PostMapping("/notifications/read-all")
    public ApiResponse<Object> markAllRead(@RequestParam(defaultValue = "1") Long userId) {
        announcementService.markAllRead(userId);
        return ApiResponse.success();
    }

    @GetMapping("/notifications/unread-count")
    public ApiResponse<Object> unreadCount(@RequestParam(defaultValue = "1") Long userId) {
        return ApiResponse.success(java.util.Map.of("unreadCount", announcementService.unreadCount(userId)));
    }

    @PostMapping("/admin/notifications")
    public ApiResponse<Object> create(@Valid @RequestBody AnnouncementSaveRequest request) {
        return ApiResponse.success(java.util.Map.of("id", announcementService.create(request)));
    }

    @PutMapping("/admin/notifications/{id}")
    public ApiResponse<Object> update(@PathVariable Long id, @Valid @RequestBody AnnouncementSaveRequest request) {
        announcementService.update(id, request);
        return ApiResponse.success();
    }

    @DeleteMapping("/admin/notifications/{id}")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        announcementService.delete(id);
        return ApiResponse.success();
    }
}
