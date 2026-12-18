package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.jianwei.supervision.dto.announcement.AnnouncementSaveRequest;
import com.jianwei.supervision.entity.*;
import com.jianwei.supervision.mapper.*;
import com.jianwei.supervision.service.AnnouncementService;
import com.jianwei.supervision.vo.announcement.AnnouncementItemVO;
import com.jianwei.supervision.vo.announcement.AnnouncementListVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AnnouncementServiceImpl implements AnnouncementService {
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final AnnouncementMapper announcementMapper;
    private final NotificationMapper notificationMapper;
    private final NotificationReadMapper notificationReadMapper;
    private final AnnouncementReadMapper announcementReadMapper;
    private final SysUserMapper sysUserMapper;
    private final DriverProfileMapper driverProfileMapper;

    public AnnouncementServiceImpl(AnnouncementMapper announcementMapper, NotificationMapper notificationMapper,
                                   NotificationReadMapper notificationReadMapper, AnnouncementReadMapper announcementReadMapper, SysUserMapper sysUserMapper,
                                   DriverProfileMapper driverProfileMapper) {
        this.announcementMapper = announcementMapper;
        this.notificationMapper = notificationMapper;
        this.notificationReadMapper = notificationReadMapper;
        this.announcementReadMapper = announcementReadMapper;
        this.sysUserMapper = sysUserMapper;
        this.driverProfileMapper = driverProfileMapper;
    }

    @Override
    public AnnouncementListVO listPublicAnnouncements(String keyword, String type, Long userId, Long page, Long pageSize) {
        SysUser user = requireUser(userId);
        Set<Long> readIds = loadAnnouncementReadIds(userId);
        LambdaQueryWrapper<Announcement> wrapper = new LambdaQueryWrapper<Announcement>()
                .eq(Announcement::getDeleted, 0)
                .eq(Announcement::getStatus, 1)
                .and(hasText(keyword), w -> w.like(Announcement::getTitle, keyword).or().like(Announcement::getContent, keyword))
                .eq(hasText(type), Announcement::getType, type)
                .orderByDesc(Announcement::getIsPinned)
                .orderByDesc(Announcement::getPublishTime)
                .orderByDesc(Announcement::getId);
        if (Integer.valueOf(2).equals(user.getRole())) {
            List<Long> superAdminIds = listSuperAdminIds();
            wrapper.and(w -> {
                if (!superAdminIds.isEmpty()) {
                    w.in(Announcement::getPublisherId, superAdminIds).or();
                }
                w.eq(Announcement::getPublisherId, userId);
            });
        } else if (Integer.valueOf(3).equals(user.getRole())) {
            DriverProfile profile = driverProfileMapper.selectOne(new LambdaQueryWrapper<DriverProfile>()
                    .eq(DriverProfile::getUserId, userId)
                    .eq(DriverProfile::getDeleted, 0)
                    .last("limit 1"));
            if (profile == null) {
                return paginate(List.of(), page, pageSize, 0);
            }
            List<Long> superAdminIds = listSuperAdminIds();
            wrapper.and(w -> {
                if (!superAdminIds.isEmpty()) {
                    w.in(Announcement::getPublisherId, superAdminIds).or();
                }
                w.eq(Announcement::getPublisherId, profile.getCreatedBy());
            });
        }
        List<AnnouncementItemVO> items = announcementMapper.selectList(wrapper)
                .stream().map(item -> toAnnouncementVO(item, readIds.contains(item.getId()))).toList();
        return paginate(items, page, pageSize, 0);
    }

    @Override
    public AnnouncementListVO listManageableAnnouncements(String keyword, String type, Integer status, Long userId, Long page, Long pageSize) {
        SysUser user = requireOperator(userId);
        LambdaQueryWrapper<Announcement> wrapper = new LambdaQueryWrapper<Announcement>()
                .eq(Announcement::getDeleted, 0)
                .eq(status != null, Announcement::getStatus, status)
                .and(hasText(keyword), w -> w.like(Announcement::getTitle, keyword).or().like(Announcement::getContent, keyword))
                .eq(hasText(type), Announcement::getType, type)
                .orderByDesc(Announcement::getIsPinned)
                .orderByDesc(Announcement::getPublishTime)
                .orderByDesc(Announcement::getId);
        if (Integer.valueOf(0).equals(status)) {
            wrapper.eq(Announcement::getPublisherId, userId);
        } else if (Integer.valueOf(2).equals(user.getRole())) {
            wrapper.eq(Announcement::getPublisherId, userId);
        }
        List<AnnouncementItemVO> items = announcementMapper.selectList(wrapper)
                .stream().map(item -> toAnnouncementVO(item, true)).toList();
        return paginate(items, page, pageSize, 0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAnnouncementRead(Long id, Long userId) {
        requireUser(userId);
        Announcement announcement = getAnnouncement(id);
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
                .eq(Announcement::getDeleted, 0)
                .set(Announcement::getReadCount, (announcement.getReadCount() == null ? 0 : announcement.getReadCount()) + 1));
    }

    @Override
    public AnnouncementListVO listNotifications(String keyword, String type, Boolean onlyUnread, Long userId, Long page, Long pageSize) {
        requireUser(userId);
        Set<Long> readIds = loadNotificationReadIds(userId);
        List<AnnouncementItemVO> items = notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getDeleted, 0).eq(Notification::getStatus, 1).eq(Notification::getTargetUserId, userId)
                .and(hasText(keyword), w -> w.like(Notification::getTitle, keyword).or().like(Notification::getContent, keyword))
                .eq(hasText(type), Notification::getType, type)
                .orderByDesc(Notification::getIsPinned).orderByDesc(Notification::getPublishTime).orderByDesc(Notification::getId))
                .stream().map(n -> toNotificationVO(n, readIds.contains(n.getId())))
                .filter(i -> !Boolean.TRUE.equals(onlyUnread) || !Boolean.TRUE.equals(i.getIsRead())).toList();
        return paginate(items, page, pageSize, unreadNotificationCount(userId));
    }

    @Override
    public AnnouncementItemVO notificationDetail(Long id, Long userId) {
        requireUser(userId);
        Notification n = getNotification(id);
        ensureNotificationOwner(n, userId);
        return toNotificationVO(n, loadNotificationReadIds(userId).contains(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markNotificationRead(Long id, Long userId) {
        requireUser(userId);
        Notification n = getNotification(id);
        ensureNotificationOwner(n, userId);
        long count = notificationReadMapper.selectCount(new LambdaQueryWrapper<NotificationRead>()
                .eq(NotificationRead::getNotificationId, id).eq(NotificationRead::getUserId, userId).eq(NotificationRead::getDeleted, 0));
        if (count > 0) return;
        NotificationRead read = new NotificationRead();
        read.setNotificationId(id); read.setUserId(userId); read.setReadTime(LocalDateTime.now()); read.setDeleted(0);
        notificationReadMapper.insert(read);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAllNotificationsRead(Long userId) {
        for (Notification n : notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getDeleted, 0).eq(Notification::getStatus, 1).eq(Notification::getTargetUserId, userId))) {
            markNotificationRead(n.getId(), userId);
        }
    }

    @Override
    public Integer unreadNotificationCount(Long userId) {
        requireUser(userId);
        List<Notification> list = notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getDeleted, 0).eq(Notification::getStatus, 1).eq(Notification::getTargetUserId, userId));
        Set<Long> readIds = loadNotificationReadIds(userId);
        return (int) list.stream().filter(n -> !readIds.contains(n.getId())).count();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAnnouncement(AnnouncementSaveRequest request, Long operatorId) {
        SysUser op = requireOperator(operatorId);
        Announcement a = new Announcement();
        Long publisherId = op.getId();
        SysUser publisher = requireUser(publisherId);
        a.setTitle(request.getTitle()); a.setContent(request.getContent()); a.setType(request.getType());
        a.setAuthorName(resolveAnnouncementAuthor(request, publisher)); a.setPublisherId(publisherId); a.setIsPinned(bool(request.getPinned()));
        a.setStatus(request.getStatus() == null ? 1 : request.getStatus()); a.setPublishTime(LocalDateTime.now());
        a.setReadCount(0); a.setDeleted(0); announcementMapper.insert(a); return a.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAnnouncement(Long id, AnnouncementSaveRequest request, Long operatorId) {
        SysUser op = requireOperator(operatorId); Announcement a = getAnnouncement(id); ensureAnnouncementManageable(a, op);
        Long publisherId = op.getId();
        SysUser publisher = requireUser(publisherId);
        a.setTitle(request.getTitle()); a.setContent(request.getContent()); a.setType(request.getType());
        a.setAuthorName(resolveAnnouncementAuthor(request, publisher)); a.setPublisherId(publisherId); a.setIsPinned(bool(request.getPinned()));
        a.setStatus(request.getStatus() == null ? 1 : request.getStatus()); announcementMapper.updateById(a);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAnnouncement(Long id, Long operatorId) {
        SysUser op = requireOperator(operatorId);
        Announcement a = getAnnouncement(id);
        ensureAnnouncementManageable(a, op);
        announcementMapper.update(null, new LambdaUpdateWrapper<Announcement>()
                .eq(Announcement::getId, a.getId())
                .eq(Announcement::getDeleted, 0)
                .set(Announcement::getDeleted, 1));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createNotification(AnnouncementSaveRequest request, Long operatorId) {
        SysUser op = requireOperator(operatorId);
        if (request.getTargetUserId() == null) throw new IllegalArgumentException("通知必须指定接收用户");
        Notification n = new Notification();
        n.setTitle(request.getTitle()); n.setContent(request.getContent()); n.setType(request.getType());
        n.setAuthorName(resolveAuthor(request, op)); n.setPublisherId(op.getId()); n.setTargetUserId(request.getTargetUserId());
        n.setIsPinned(bool(request.getPinned())); n.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        n.setPublishTime(LocalDateTime.now()); n.setDeleted(0); notificationMapper.insert(n); return n.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateNotification(Long id, AnnouncementSaveRequest request, Long operatorId) {
        requireOperator(operatorId); if (request.getTargetUserId() == null) throw new IllegalArgumentException("通知必须指定接收用户");
        Notification n = getNotification(id);
        n.setTitle(request.getTitle()); n.setContent(request.getContent()); n.setType(request.getType());
        n.setAuthorName(request.getAuthorName()); n.setTargetUserId(request.getTargetUserId());
        n.setIsPinned(bool(request.getPinned())); n.setStatus(request.getStatus() == null ? 1 : request.getStatus()); notificationMapper.updateById(n);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteNotification(Long id, Long operatorId) {
        requireOperator(operatorId); Notification n = getNotification(id); n.setDeleted(1); notificationMapper.updateById(n);
    }

    private AnnouncementListVO paginate(List<AnnouncementItemVO> items, Long page, Long pageSize, Integer unreadCount) {
        long p = Math.max(page == null ? 1 : page, 1), s = Math.max(pageSize == null ? 20 : pageSize, 1);
        int from = (int) Math.min((p - 1) * s, items.size()), to = (int) Math.min(from + s, items.size());
        AnnouncementListVO vo = new AnnouncementListVO(); vo.setList(items.subList(from, to)); vo.setUnreadCount(unreadCount); vo.setPage(p); vo.setPageSize(s); vo.setTotal((long) items.size()); return vo;
    }

    private Set<Long> loadNotificationReadIds(Long userId) {
        return notificationReadMapper.selectList(new LambdaQueryWrapper<NotificationRead>()
                .eq(NotificationRead::getUserId, userId).eq(NotificationRead::getDeleted, 0)).stream().map(NotificationRead::getNotificationId).collect(Collectors.toSet());
    }

    private Set<Long> loadAnnouncementReadIds(Long userId) {
        return announcementReadMapper.selectList(new LambdaQueryWrapper<AnnouncementRead>()
                .eq(AnnouncementRead::getUserId, userId)
                .eq(AnnouncementRead::getDeleted, 0)).stream().map(AnnouncementRead::getAnnouncementId).collect(Collectors.toSet());
    }

    private AnnouncementItemVO toAnnouncementVO(Announcement a, boolean isRead) {
        AnnouncementItemVO vo = new AnnouncementItemVO();
        vo.setId(a.getId()); vo.setTitle(a.getTitle()); vo.setContent(a.getContent()); vo.setType(a.getType()); vo.setAuthor(a.getAuthorName());
        vo.setDate(a.getPublishTime() == null ? null : a.getPublishTime().format(DTF)); vo.setIsPinned(Integer.valueOf(1).equals(a.getIsPinned())); vo.setReadCount(a.getReadCount()); vo.setIsRead(isRead); vo.setPublisherId(a.getPublisherId()); return vo;
    }

    private AnnouncementItemVO toNotificationVO(Notification n, boolean isRead) {
        AnnouncementItemVO vo = new AnnouncementItemVO();
        vo.setId(n.getId()); vo.setTitle(n.getTitle()); vo.setContent(n.getContent()); vo.setType(n.getType()); vo.setAuthor(n.getAuthorName());
        vo.setDate(n.getPublishTime() == null ? null : n.getPublishTime().format(DTF)); vo.setIsPinned(Integer.valueOf(1).equals(n.getIsPinned())); vo.setReadCount(0); vo.setIsRead(isRead); return vo;
    }

    private List<Long> listSuperAdminIds() {
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getRole, 1)
                        .eq(SysUser::getDeleted, 0))
                .stream()
                .map(SysUser::getId)
                .toList();
    }

    private String resolveAnnouncementAuthor(AnnouncementSaveRequest request, SysUser publisher) {
        return hasText(request.getAuthorName()) ? request.getAuthorName() : publisher.getRealName();
    }

    private String resolveAuthor(AnnouncementSaveRequest request, SysUser op) {
        return hasText(request.getAuthorName()) ? request.getAuthorName() : op.getRealName();
    }

    private void ensureAnnouncementManageable(Announcement announcement, SysUser operator) {
        if (Integer.valueOf(1).equals(operator.getRole())) {
            return;
        }
        if (!operator.getId().equals(announcement.getPublisherId())) {
            throw new IllegalStateException("仅可管理自己发布的公告");
        }
    }
    private boolean hasText(String s) { return s != null && !s.isBlank(); }
    private Integer bool(Boolean b) { return Boolean.TRUE.equals(b) ? 1 : 0; }
    private SysUser requireUser(Long id) { SysUser u = sysUserMapper.selectById(id); if (u == null || Integer.valueOf(1).equals(u.getDeleted())) throw new IllegalArgumentException("用户不存在"); return u; }
    private SysUser requireOperator(Long id) { SysUser u = requireUser(id); if (!Integer.valueOf(1).equals(u.getRole()) && !Integer.valueOf(2).equals(u.getRole())) throw new IllegalStateException("仅管理员可操作"); return u; }
    private Announcement getAnnouncement(Long id) { Announcement a = announcementMapper.selectById(id); if (a == null || Integer.valueOf(1).equals(a.getDeleted())) throw new IllegalArgumentException("公告不存在"); return a; }
    private Notification getNotification(Long id) { Notification n = notificationMapper.selectById(id); if (n == null || Integer.valueOf(1).equals(n.getDeleted())) throw new IllegalArgumentException("通知不存在"); return n; }
    private void ensureNotificationOwner(Notification n, Long userId) { if (!userId.equals(n.getTargetUserId())) throw new IllegalArgumentException("通知不存在"); }
}
