package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.jianwei.supervision.common.TrtcUserSigGenerator;
import com.jianwei.supervision.config.TrtcProperties;
import com.jianwei.supervision.dto.driver.DriverRealtimeHeartbeatRequest;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.DriverVehicleBind;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.entity.VehicleInfo;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.DriverVehicleBindMapper;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.mapper.VehicleInfoMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import com.jianwei.supervision.service.DriverRealtimeService;
import com.jianwei.supervision.service.TripViolationSummary;
import com.jianwei.supervision.vo.driver.DriverRealtimeDetailVO;
import com.jianwei.supervision.vo.driver.DriverRealtimeEventVO;
import com.jianwei.supervision.vo.driver.DriverRealtimeSessionVO;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DriverRealtimeServiceImpl implements DriverRealtimeService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Map<Long, SessionHolder> sessions = new ConcurrentHashMap<>();
    private final DriverProfileMapper driverProfileMapper;
    private final SysUserMapper sysUserMapper;
    private final DriverVehicleBindMapper driverVehicleBindMapper;
    private final VehicleInfoMapper vehicleInfoMapper;
    private final ViolationRecordMapper violationRecordMapper;
    private final DrivingSessionMapper drivingSessionMapper;
    private final TrtcProperties trtcProperties;
    private final TripViolationSummary tripSummary;

    public DriverRealtimeServiceImpl(DriverProfileMapper driverProfileMapper,
                                     SysUserMapper sysUserMapper,
                                     DriverVehicleBindMapper driverVehicleBindMapper,
                                     VehicleInfoMapper vehicleInfoMapper,
                                     ViolationRecordMapper violationRecordMapper,
                                     DrivingSessionMapper drivingSessionMapper,
                                     TrtcProperties trtcProperties,
                                     TripViolationSummary tripSummary) {
        this.tripSummary = tripSummary;
        this.driverProfileMapper = driverProfileMapper;
        this.sysUserMapper = sysUserMapper;
        this.driverVehicleBindMapper = driverVehicleBindMapper;
        this.vehicleInfoMapper = vehicleInfoMapper;
        this.violationRecordMapper = violationRecordMapper;
        this.drivingSessionMapper = drivingSessionMapper;
        this.trtcProperties = trtcProperties;
    }

    @Override
    public DriverRealtimeSessionVO startDriverSession(Long userId) {
        try {
            DriverProfile profile = getProfile(userId);
            if (profile == null) {
                throw new IllegalArgumentException("驾驶员不存在");
            }

            SessionHolder existing = sessions.get(userId);
            if (existing != null && "running".equals(existing.status)) {
                if (existing.drivingSessionId == null) {
                    existing.drivingSessionId = resolveCurrentDrivingSessionId(profile.getId());
                }
                syncSessionStatus(existing.drivingSessionId, 1, 0, LocalDateTime.now());
                return driverJoinSession(existing);
            }

            SessionHolder holder = new SessionHolder();
            holder.sessionId = UUID.randomUUID().toString();
            holder.roomId = Math.abs((long) holder.sessionId.hashCode()) + 10000;
            holder.userId = "driver_" + userId;
            holder.sdkAppId = trtcProperties.getSdkAppId() == null ? 0L : trtcProperties.getSdkAppId();
            holder.driverId = profile.getId();
            holder.driverUserId = userId;
            holder.drivingSessionId = resolveCurrentDrivingSessionId(profile.getId());
            holder.driverName = getDriverName(userId);
            holder.vehiclePlate = getVehiclePlate(profile.getId());
            holder.status = "running";
            holder.startTime = LocalDateTime.now();
            holder.lastHeartbeatTime = holder.startTime;
            holder.note = "实时监控已建立，等待 H5 端采集与识别";

            sessions.put(userId, holder);
            syncSessionStatus(holder.drivingSessionId, 1, 0, holder.startTime);
            syncDrivingSessionRoom(holder.drivingSessionId, holder.roomId);
            return driverJoinSession(holder);
        } catch (NullPointerException ex) {
            throw new IllegalStateException("创建实时会话失败：NullPointerException", ex);
        }
    }

    @Override
    public DriverRealtimeSessionVO currentDriverSession(Long userId) {
        SessionHolder holder = sessions.get(userId);
        return holder == null ? null : driverJoinSession(holder);
    }

    @Override
    public DriverRealtimeSessionVO heartbeat(Long userId, DriverRealtimeHeartbeatRequest request) {
        SessionHolder holder = sessions.get(userId);
        if (holder == null) {
            throw new IllegalArgumentException("实时监控会话不存在");
        }
        if (request.getSessionId() != null && !request.getSessionId().equals(holder.sessionId)) {
            throw new IllegalArgumentException("会话已失效");
        }

        LocalDateTime now = LocalDateTime.now();
        holder.lastHeartbeatTime = now;
        holder.status = Boolean.FALSE.equals(request.getPushing()) ? "connecting" : "running";
        holder.note = Boolean.FALSE.equals(request.getPushing()) ? "H5 页面已进入监控页，等待采集帧" : "H5 端正在实时采集与上报";

        syncSessionStatus(
                holder.drivingSessionId,
                Boolean.FALSE.equals(request.getPushing()) ? 2 : 1,
                null,
                now
        );

        return toVO(holder, "anchor");
    }

    @Override
    public void stopDriverSession(Long userId, String sessionId) {
        SessionHolder holder = sessions.get(userId);
        if (holder == null) {
            return;
        }
        if (sessionId != null && !sessionId.isBlank() && !sessionId.equals(holder.sessionId)) {
            throw new IllegalArgumentException("会话已失效");
        }

        syncSessionStatus(holder.drivingSessionId, 0, 0, LocalDateTime.now());
        sessions.remove(userId);
    }

    @Override
    public List<DriverRealtimeSessionVO> activeSessions(Long viewerUserId) {
        syncSessionsFromDatabase();
        return sessions.values().stream()
                .filter(item -> canViewDriver(item.driverId, viewerUserId))
                .sorted(Comparator.comparing((SessionHolder item) -> item.startTime).reversed())
                .map(item -> toVO(item, "anchor"))
                .toList();
    }

    @Override
    public DriverRealtimeSessionVO viewerSession(Long driverId, Long viewerUserId) {
        syncSessionsFromDatabase();
        SessionHolder holder = sessions.values().stream()
                .filter(item -> item.driverId.equals(driverId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("当前驾驶员没有进行中的实时监控"));
        if (!canViewDriver(driverId, viewerUserId)) {
            throw new IllegalArgumentException("无权查看该驾驶员实时视频");
        }

        DriverRealtimeSessionVO vo = toVO(holder, "viewer");
        vo.setUserId("viewer_" + viewerUserId + "_" + holder.roomId);
        vo.setUserSig(safeBuildUserSig(vo.getUserId()));
        vo.setNote("PC 端可加入同一房间观看 H5 端实时画面");
        return vo;
    }

    @Override
    public DriverRealtimeDetailVO realtimeDetail(Long driverId, Long viewerUserId) {
        syncSessionsFromDatabase();
        SessionHolder holder = sessions.values().stream()
                .filter(item -> item.driverId.equals(driverId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("当前驾驶员没有进行中的实时监控"));
        if (!canViewDriver(driverId, viewerUserId)) {
            throw new IllegalArgumentException("无权查看该驾驶员实时回放");
        }

        DriverRealtimeDetailVO detail = new DriverRealtimeDetailVO();
        detail.setSession(viewerSession(driverId, viewerUserId));

        List<DriverRealtimeEventVO> events = holder.drivingSessionId == null
                ? List.of()
                : violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                        .eq(ViolationRecord::getSessionId, holder.drivingSessionId)
                        .eq(ViolationRecord::getDeleted, 0)
                        .orderByDesc(ViolationRecord::getStartTime)
                        .last("limit 10"))
                .stream()
                .map(this::toEventVO)
                .toList();

        detail.setRecentEvents(events);
        DriverRealtimeEventVO latest = events.isEmpty() ? null : events.get(0);
        detail.setCurrentAlertType(latest == null ? null : latest.getLabel());
        detail.setCurrentAlertText(latest == null ? null : latest.getDescription());
        detail.setCurrentStatus(resolveRealtimeStatus(holder, latest));
        detail.setSafetyScore(resolveRealtimeSafetyScore(holder.drivingSessionId, events));
        return detail;
    }

    @Override
    public void syncRealtimeSessionBinding(String sessionId, Long drivingSessionId, Long userId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        SessionHolder holder = sessions.get(userId);
        if (holder == null || !sessionId.equals(holder.sessionId)) {
            return;
        }
        holder.drivingSessionId = drivingSessionId;
    }

    @Override
    public Long resolveDrivingSessionId(String sessionId, Long userId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        if (sessionId.startsWith("db-session-")) {
            return Long.parseLong(sessionId.replace("db-session-", ""));
        }
        if (userId != null) {
            SessionHolder holder = sessions.get(userId);
            if (holder != null && sessionId.equals(holder.sessionId)) {
                return holder.drivingSessionId;
            }
        }
        return sessions.values().stream()
                .filter(holder -> sessionId.equals(holder.sessionId))
                .map(holder -> holder.drivingSessionId)
                .findFirst()
                .orElse(null);
    }

    private void syncSessionsFromDatabase() {
        LocalDateTime now = LocalDateTime.now();
        sessions.entrySet().removeIf(entry -> isSessionExpired(entry.getValue(), now));

        List<DrivingSession> activeDbSessions = drivingSessionMapper.selectList(
                new LambdaQueryWrapper<DrivingSession>()
                        .eq(DrivingSession::getDeleted, 0)
                        .isNull(DrivingSession::getEndTime)
                        .in(DrivingSession::getStreamOnlineStatus, List.of(1, 2))
                        .orderByDesc(DrivingSession::getStartTime)
        );

        for (DrivingSession dbSession : activeDbSessions) {
            if (isDrivingSessionExpired(dbSession, now)) {
                closeExpiredDrivingSession(dbSession, now);
                continue;
            }
            Long driverId = dbSession.getDriverId();
            if (driverId == null) {
                continue;
            }
            DriverProfile profile = driverProfileMapper.selectById(driverId);
            if (profile == null || Integer.valueOf(1).equals(profile.getDeleted()) || profile.getUserId() == null) {
                continue;
            }
            SessionHolder holder = sessions.computeIfAbsent(profile.getUserId(), key -> buildSessionHolderFromDb(profile, dbSession));
            holder.driverId = driverId;
            holder.driverUserId = profile.getUserId();
            holder.drivingSessionId = dbSession.getId();
            holder.driverName = getDriverName(profile.getUserId());
            holder.vehiclePlate = getVehiclePlate(driverId);
            holder.status = Integer.valueOf(1).equals(dbSession.getStreamOnlineStatus()) ? "running" : "connecting";
            holder.startTime = dbSession.getStartTime() == null ? LocalDateTime.now() : dbSession.getStartTime();
            holder.lastHeartbeatTime = dbSession.getLastStreamHeartbeatTime();
            holder.note = Integer.valueOf(1).equals(dbSession.getStreamOnlineStatus()) ? "H5 端正在实时采集与上报" : "H5 页面已进入监控页，等待采集帧";
            if (holder.userId == null || holder.userId.isBlank()) {
                holder.userId = "driver_" + profile.getUserId();
            }
            if (holder.roomId == null) {
                holder.roomId = Math.abs((long) ("session-" + dbSession.getId()).hashCode()) + 10000;
            }
            if (holder.sdkAppId == null) {
                holder.sdkAppId = trtcProperties.getSdkAppId();
            }
        }
    }

    private SessionHolder buildSessionHolderFromDb(DriverProfile profile, DrivingSession dbSession) {
        SessionHolder holder = new SessionHolder();
        holder.sessionId = "db-session-" + dbSession.getId();
        holder.roomId = Math.abs((long) (holder.sessionId).hashCode()) + 10000;
        holder.userId = "driver_" + profile.getUserId();
        holder.sdkAppId = trtcProperties.getSdkAppId() == null ? 0L : trtcProperties.getSdkAppId();
        holder.driverId = profile.getId();
        holder.driverUserId = profile.getUserId();
        holder.drivingSessionId = dbSession.getId();
        holder.driverName = getDriverName(profile.getUserId());
        holder.vehiclePlate = getVehiclePlate(profile.getId());
        holder.status = Integer.valueOf(1).equals(dbSession.getStreamOnlineStatus()) ? "running" : "connecting";
        holder.startTime = dbSession.getStartTime() == null ? LocalDateTime.now() : dbSession.getStartTime();
        holder.lastHeartbeatTime = dbSession.getLastStreamHeartbeatTime();
        holder.note = "根据数据库中的进行中行程恢复实时监控会话";
        return holder;
    }

    private void syncSessionStatus(Long sessionId,
                                   Integer streamStatus,
                                   Integer inferenceStatus,
                                   LocalDateTime heartbeatTime) {
        if (sessionId == null) {
            return;
        }
        // 心跳只改状态列，避免写回并发上报前读到的旧分数。
        drivingSessionMapper.update(null, new LambdaUpdateWrapper<DrivingSession>()
                .eq(DrivingSession::getId, sessionId)
                .eq(DrivingSession::getDeleted, 0)
                .isNull(DrivingSession::getEndTime)
                .set(streamStatus != null, DrivingSession::getStreamOnlineStatus, streamStatus)
                .set(inferenceStatus != null, DrivingSession::getInferenceStatus, inferenceStatus)
                .set(heartbeatTime != null, DrivingSession::getLastStreamHeartbeatTime, heartbeatTime));
    }

    private void syncDrivingSessionRoom(Long sessionId, Long roomId) {
        if (sessionId == null || roomId == null) {
            return;
        }
        drivingSessionMapper.update(null, new LambdaUpdateWrapper<DrivingSession>()
                .eq(DrivingSession::getId, sessionId)
                .eq(DrivingSession::getDeleted, 0)
                .isNull(DrivingSession::getEndTime)
                .set(DrivingSession::getRoomId, roomId));
    }

    private boolean canViewDriver(Long driverId, Long viewerUserId) {
        if (driverId == null || viewerUserId == null) {
            return false;
        }
        SysUser viewer = sysUserMapper.selectById(viewerUserId);
        if (viewer == null || Integer.valueOf(1).equals(viewer.getDeleted())) {
            return false;
        }
        if (Integer.valueOf(1).equals(viewer.getRole())) {
            return true;
        }
        DriverProfile profile = driverProfileMapper.selectById(driverId);
        if (profile == null || Integer.valueOf(1).equals(profile.getDeleted())) {
            return false;
        }
        if (Integer.valueOf(2).equals(viewer.getRole())) {
            return viewerUserId.equals(profile.getCreatedBy());
        }
        return viewerUserId.equals(profile.getUserId());
    }

    private boolean isSessionExpired(SessionHolder holder, LocalDateTime now) {
        if (holder == null) {
            return true;
        }
        if (holder.lastHeartbeatTime != null) {
            return Duration.between(holder.lastHeartbeatTime, now).toMinutes() >= 2;
        }
        return holder.startTime != null && Duration.between(holder.startTime, now).toMinutes() >= 2;
    }

    private boolean isDrivingSessionExpired(DrivingSession session, LocalDateTime now) {
        if (session == null) {
            return false;
        }
        if (session.getStartTime() != null && session.getStartTime().toLocalDate().isBefore(now.toLocalDate())) {
            return true;
        }
        LocalDateTime lastHeartbeat = session.getLastStreamHeartbeatTime();
        if (lastHeartbeat != null) {
            return Duration.between(lastHeartbeat, now).toMinutes() >= 2;
        }
        return session.getStartTime() != null && Duration.between(session.getStartTime(), now).toMinutes() >= 2;
    }

    private void closeExpiredDrivingSession(DrivingSession session, LocalDateTime now) {
        LocalDateTime fallbackEnd = session.getLastStreamHeartbeatTime() != null ? session.getLastStreamHeartbeatTime() : now;
        if (session.getStartTime() != null && fallbackEnd.isBefore(session.getStartTime())) {
            fallbackEnd = session.getStartTime().plusMinutes(1);
        }
        tripSummary.close(session, fallbackEnd, 0, true);
    }

    private DriverProfile getProfile(Long userId) {
        return driverProfileMapper.selectOne(
                new LambdaQueryWrapper<DriverProfile>()
                        .eq(DriverProfile::getUserId, userId)
                        .eq(DriverProfile::getDeleted, 0)
                        .last("limit 1")
        );
    }

    private String getDriverName(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        return user == null ? "驾驶员" : user.getRealName();
    }

    private String getVehiclePlate(Long driverId) {
        DriverVehicleBind bind = driverVehicleBindMapper.selectOne(
                new LambdaQueryWrapper<DriverVehicleBind>()
                        .eq(DriverVehicleBind::getDriverId, driverId)
                        .eq(DriverVehicleBind::getDeleted, 0)
                        .eq(DriverVehicleBind::getIsCurrent, 1)
                        .last("limit 1")
        );
        if (bind == null) {
            return "未绑定车辆";
        }
        VehicleInfo vehicleInfo = vehicleInfoMapper.selectById(bind.getVehicleId());
        return vehicleInfo == null ? "未绑定车辆" : vehicleInfo.getPlateNo();
    }

    private Long resolveCurrentDrivingSessionId(Long driverId) {
        DrivingSession session = drivingSessionMapper.selectOne(
                new LambdaQueryWrapper<DrivingSession>()
                        .eq(DrivingSession::getDriverId, driverId)
                        .eq(DrivingSession::getDeleted, 0)
                        .isNull(DrivingSession::getEndTime)
                        .orderByDesc(DrivingSession::getStartTime)
                        .last("limit 1")
        );
        return session == null ? null : session.getId();
    }

    private Integer asPercent(java.math.BigDecimal confidence) {
        return confidence == null ? 90 : confidence.multiply(java.math.BigDecimal.valueOf(100)).intValue();
    }

    private String resolveRealtimeStatus(SessionHolder holder, DriverRealtimeEventVO latest) {
        if (latest != null) {
            return "检测到实时告警 · " + latest.getTime();
        }
        if ("connecting".equals(holder.status)) {
            return "实时会话已建立，等待 H5 采集帧";
        }
        return "安全驾驶中";
    }

    private Integer resolveRealtimeSafetyScore(Long sessionId, List<DriverRealtimeEventVO> events) {
        if (sessionId == null) {
            return 100;
        }
        DrivingSession session = drivingSessionMapper.selectById(sessionId);
        if (session != null && session.getSessionScore() != null) {
            return Math.max(0, Math.min(100, session.getSessionScore().intValue()));
        }
        return Math.max(60, 100 - events.size() * 3);
    }

    private DriverRealtimeEventVO toEventVO(ViolationRecord record) {
        DriverRealtimeEventVO vo = new DriverRealtimeEventVO();
        vo.setViolationId(record.getId());

        String[] parts = record.getViolationDesc() == null ? new String[0] : record.getViolationDesc().split("\\|");
        vo.setEventCode(parts.length > 0 ? parts[0] : null);
        vo.setLabel(parts.length > 1 ? parts[1] : (record.getViolationDesc() == null ? "异常驾驶行为" : record.getViolationDesc()));
        vo.setDescription(record.getViolationDesc());
        vo.setConfidence(asPercent(record.getConfidence()));
        vo.setDurationSeconds(record.getDurationSeconds());
        vo.setLevel(record.getDangerLevel() == null || record.getDangerLevel() <= 1 ? "low"
                : record.getDangerLevel() == 2 ? "medium"
                : record.getDangerLevel() == 3 ? "high" : "critical");
        vo.setTime(record.getStartTime() == null ? "-" : record.getStartTime().format(FMT));
        return vo;
    }

    // 仅为当前驾驶员开始或恢复监控签发凭据。列表与心跳只返回会话状态。
    private DriverRealtimeSessionVO driverJoinSession(SessionHolder holder) {
        DriverRealtimeSessionVO vo = toVO(holder, "anchor");
        vo.setUserSig(safeBuildUserSig(holder.userId));
        return vo;
    }

    private DriverRealtimeSessionVO toVO(SessionHolder holder, String role) {
        String startTime = holder.startTime == null ? LocalDateTime.now().format(FMT) : holder.startTime.format(FMT);
        ViolationRecord latestViolation = resolveLatestViolation(holder.drivingSessionId);
        String currentViolation = latestViolation == null ? null : toEventVO(latestViolation).getLabel();
        String currentViolationLevel = latestViolation == null ? null : mapDangerLevel(latestViolation.getDangerLevel());
        return new DriverRealtimeSessionVO(
                holder.sessionId == null ? String.valueOf(System.currentTimeMillis()) : holder.sessionId,
                holder.roomId == null ? Math.abs((long) startTime.hashCode()) : holder.roomId,
                holder.userId == null ? "driver_unknown" : holder.userId,
                "",
                holder.sdkAppId == null ? 0L : holder.sdkAppId,
                role,
                holder.status == null ? "connecting" : holder.status,
                startTime,
                holder.driverId,
                holder.driverUserId,
                resolveRealtimeSessionScore(holder.drivingSessionId),
                holder.driverName == null ? "驾驶员" : holder.driverName,
                holder.vehiclePlate == null ? "未绑定车辆" : holder.vehiclePlate,
                holder.note == null ? "实时监控会话已建立" : holder.note,
                currentViolation,
                currentViolationLevel
        );
    }

    private ViolationRecord resolveLatestViolation(Long sessionId) {
        if (sessionId == null) {
            return null;
        }
        return violationRecordMapper.selectOne(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getSessionId, sessionId)
                .eq(ViolationRecord::getDeleted, 0)
                .orderByDesc(ViolationRecord::getStartTime)
                .last("limit 1"));
    }

    private String mapDangerLevel(Integer dangerLevel) {
        if (dangerLevel == null || dangerLevel <= 0) {
            return "normal";
        }
        return switch (dangerLevel) {
            case 1 -> "mild";
            case 2 -> "moderate";
            case 3 -> "severe";
            default -> "critical";
        };
    }

    private Integer resolveRealtimeSessionScore(Long sessionId) {
        if (sessionId == null) {
            return 100;
        }
        DrivingSession session = drivingSessionMapper.selectById(sessionId);
        if (session == null || session.getSessionScore() == null) {
            return 100;
        }
        return Math.max(0, Math.min(100, session.getSessionScore().intValue()));
    }

    private String buildUserSig(String userId) {
        return TrtcUserSigGenerator.generate(userId, trtcProperties);
    }

    private String safeBuildUserSig(String userId) {
        try {
            return buildUserSig(userId);
        } catch (Exception ex) {
            return "";
        }
    }

    private static class SessionHolder {
        private String sessionId;
        private Long roomId;
        private String userId;
        private Long sdkAppId;
        private Long driverId;
        private Long driverUserId;
        private Long drivingSessionId;
        private String driverName;
        private String vehiclePlate;
        private String status;
        private LocalDateTime startTime;
        private LocalDateTime lastHeartbeatTime;
        private String note;
    }
}
