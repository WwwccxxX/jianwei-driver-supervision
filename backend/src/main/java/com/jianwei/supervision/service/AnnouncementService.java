package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.announcement.AnnouncementSaveRequest;
import com.jianwei.supervision.vo.announcement.AnnouncementItemVO;
import com.jianwei.supervision.vo.announcement.AnnouncementListVO;

public interface AnnouncementService {
    AnnouncementListVO listPublicAnnouncements(String keyword, String type, Long userId, Long page, Long pageSize);
    AnnouncementListVO listManageableAnnouncements(String keyword, String type, Integer status, Long userId, Long page, Long pageSize);
    void markAnnouncementRead(Long id, Long userId);
    AnnouncementListVO listNotifications(String keyword, String type, Boolean onlyUnread, Long userId, Long page, Long pageSize);
    AnnouncementItemVO notificationDetail(Long id, Long userId);
    void markNotificationRead(Long id, Long userId);
    void markAllNotificationsRead(Long userId);
    Integer unreadNotificationCount(Long userId);
    Long createAnnouncement(AnnouncementSaveRequest request, Long operatorId);
    void updateAnnouncement(Long id, AnnouncementSaveRequest request, Long operatorId);
    void deleteAnnouncement(Long id, Long operatorId);
    Long createNotification(AnnouncementSaveRequest request, Long operatorId);
    void updateNotification(Long id, AnnouncementSaveRequest request, Long operatorId);
    void deleteNotification(Long id, Long operatorId);
}
