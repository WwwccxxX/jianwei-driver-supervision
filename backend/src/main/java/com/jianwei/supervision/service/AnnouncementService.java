package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.announcement.AnnouncementSaveRequest;
import com.jianwei.supervision.vo.announcement.AnnouncementItemVO;
import com.jianwei.supervision.vo.announcement.AnnouncementListVO;

public interface AnnouncementService {
    AnnouncementListVO list(String keyword, String type, Boolean onlyUnread, Long userId, Long page, Long pageSize);
    AnnouncementItemVO detail(Long id, Long userId);
    void markRead(Long id, Long userId);
    void markAllRead(Long userId);
    Integer unreadCount(Long userId);
    Long create(AnnouncementSaveRequest request);
    void update(Long id, AnnouncementSaveRequest request);
    void delete(Long id);
}
