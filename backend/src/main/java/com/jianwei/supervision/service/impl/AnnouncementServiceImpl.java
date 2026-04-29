package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jianwei.supervision.dto.announcement.AnnouncementSaveRequest;
import com.jianwei.supervision.entity.Announcement;
import com.jianwei.supervision.entity.AnnouncementRead;
import com.jianwei.supervision.mapper.AnnouncementMapper;
import com.jianwei.supervision.mapper.AnnouncementReadMapper;
import com.jianwei.supervision.service.AnnouncementService;
import com.jianwei.supervision.vo.announcement.AnnouncementItemVO;
import com.jianwei.supervision.vo.announcement.AnnouncementListVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AnnouncementServiceImpl implements AnnouncementService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AnnouncementMapper announcementMapper;
    private final AnnouncementReadMapper announcementReadMapper;

    public AnnouncementServiceImpl(AnnouncementMapper announcementMapper, AnnouncementReadMapper announcementReadMapper) {
        this.announcementMapper = announcementMapper;
        this.announcementReadMapper = announcementReadMapper;
    }

    @Override
    public AnnouncementListVO list(String keyword, String type, Boolean onlyUnread, Long userId, Long page, Long pageSize) {
        Page<Announcement> pager = new Page<>(page, pageSize);
        LambdaQueryWrapper<Announcement> wrapper = new LambdaQueryWrapper<Announcement>()
                .eq(Announcement::getDeleted, 0)
                .eq(Announcement::getStatus, 1)
                .and(keyword != null && !keyword.isBlank(), w -> w.like(Announcement::getTitle, keyword).or().like(Announcement::getContent, keyword))
                .eq(type != null && !type.isBlank(), Announcement::getType, type)
                .orderByDesc(Announcement::getIsPinned)
                .orderByDesc(Announcement::getPublishTime)
                .orderByDesc(Announcement::getId);

        List<Long> readIds = announcementReadMapper.selectList(new LambdaQueryWrapper<AnnouncementRead>()
                        .eq(AnnouncementRead::getUserId, userId)
                        .eq(AnnouncementRead::getDeleted, 0))
                .stream()
                .map(AnnouncementRead::getAnnouncementId)
                .toList();
        Set<Long> readIdSet = Set.copyOf(readIds);

        Page<Announcement> result = announcementMapper.selectPage(pager, wrapper);
        List<AnnouncementItemVO> items = result.getRecords().stream()
                .map(item -> toItemVO(item, readIdSet.contains(item.getId())))
                .filter(item -> !Boolean.TRUE.equals(onlyUnread) || !Boolean.TRUE.equals(item.getIsRead()))
                .collect(Collectors.toList());

        AnnouncementListVO vo = new AnnouncementListVO();
        vo.setList(items);
        vo.setUnreadCount(unreadCount(userId));
        vo.setPage(page);
        vo.setPageSize(pageSize);
        vo.setTotal(result.getTotal());
        return vo;
    }

    @Override
    public AnnouncementItemVO detail(Long id, Long userId) {
        Announcement announcement = getAnnouncement(id);
        boolean isRead = announcementReadMapper.selectCount(new LambdaQueryWrapper<AnnouncementRead>()
                .eq(AnnouncementRead::getAnnouncementId, id)
                .eq(AnnouncementRead::getUserId, userId)
                .eq(AnnouncementRead::getDeleted, 0)) > 0;
        return toItemVO(announcement, isRead);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long id, Long userId) {
        long count = announcementReadMapper.selectCount(new LambdaQueryWrapper<AnnouncementRead>()
                .eq(AnnouncementRead::getAnnouncementId, id)
                .eq(AnnouncementRead::getUserId, userId)
                .eq(AnnouncementRead::getDeleted, 0));
        if (count > 0) {
            return;
        }
        AnnouncementRead read = new AnnouncementRead();
        read.setAnnouncementId(id);
        read.setUserId(userId);
        read.setReadTime(LocalDateTime.now());
        read.setDeleted(0);
        announcementReadMapper.insert(read);
        announcementMapper.update(null, new LambdaUpdateWrapper<Announcement>()
                .eq(Announcement::getId, id)
                .setSql("read_count = read_count + 1"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAllRead(Long userId) {
        List<Announcement> list = announcementMapper.selectList(new LambdaQueryWrapper<Announcement>()
                .eq(Announcement::getDeleted, 0)
                .eq(Announcement::getStatus, 1));
        for (Announcement announcement : list) {
            markRead(announcement.getId(), userId);
        }
    }

    @Override
    public Integer unreadCount(Long userId) {
        long total = announcementMapper.selectCount(new LambdaQueryWrapper<Announcement>()
                .eq(Announcement::getDeleted, 0)
                .eq(Announcement::getStatus, 1));
        long read = announcementReadMapper.selectCount(new LambdaQueryWrapper<AnnouncementRead>()
                .eq(AnnouncementRead::getUserId, userId)
                .eq(AnnouncementRead::getDeleted, 0));
        return Math.max((int) (total - read), 0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(AnnouncementSaveRequest request) {
        Announcement announcement = new Announcement();
        fillEntity(announcement, request);
        announcement.setReadCount(0);
        announcement.setDeleted(0);
        announcement.setPublishTime(LocalDateTime.now());
        announcementMapper.insert(announcement);
        return announcement.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, AnnouncementSaveRequest request) {
        Announcement announcement = getAnnouncement(id);
        fillEntity(announcement, request);
        announcementMapper.updateById(announcement);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Announcement announcement = getAnnouncement(id);
        announcement.setDeleted(1);
        announcementMapper.updateById(announcement);
    }

    private Announcement getAnnouncement(Long id) {
        Announcement announcement = announcementMapper.selectById(id);
        if (announcement == null || Integer.valueOf(1).equals(announcement.getDeleted())) {
            throw new IllegalArgumentException("消息不存在");
        }
        return announcement;
    }

    private void fillEntity(Announcement announcement, AnnouncementSaveRequest request) {
        announcement.setTitle(request.getTitle());
        announcement.setContent(request.getContent());
        announcement.setType(request.getType());
        announcement.setAuthorName(request.getAuthorName());
        announcement.setPublisherId(request.getPublisherId());
        announcement.setTargetRole(request.getTargetRole());
        announcement.setTargetUserId(request.getTargetUserId());
        announcement.setIsPinned(Boolean.TRUE.equals(request.getPinned()) ? 1 : 0);
        announcement.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        if (announcement.getPublishTime() == null) {
            announcement.setPublishTime(LocalDateTime.now());
        }
    }

    private AnnouncementItemVO toItemVO(Announcement announcement, boolean isRead) {
        AnnouncementItemVO vo = new AnnouncementItemVO();
        vo.setId(announcement.getId());
        vo.setTitle(announcement.getTitle());
        vo.setContent(announcement.getContent());
        vo.setType(announcement.getType());
        vo.setAuthor(announcement.getAuthorName());
        vo.setDate(announcement.getPublishTime() == null ? null : announcement.getPublishTime().format(DATE_TIME_FORMATTER));
        vo.setIsPinned(Integer.valueOf(1).equals(announcement.getIsPinned()));
        vo.setReadCount(announcement.getReadCount());
        vo.setIsRead(isRead);
        return vo;
    }
}
