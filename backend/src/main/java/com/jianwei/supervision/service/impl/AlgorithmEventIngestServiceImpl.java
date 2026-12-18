package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.common.AlgorithmEventMapping;
import com.jianwei.supervision.common.ConfidenceScale;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.ai.AlgorithmEventIngestRequest;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.Notification;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.NotificationMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import com.jianwei.supervision.service.AlgorithmEventIngestService;
import com.jianwei.supervision.service.DriverRealtimeService;
import com.jianwei.supervision.service.SmsSender;
import com.jianwei.supervision.service.TripViolationSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AlgorithmEventIngestServiceImpl implements AlgorithmEventIngestService {
    private static final DateTimeFormatter API_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final ViolationRecordMapper violationRecordMapper;
    private final TripViolationSummary tripSummary;
    private final DriverRealtimeService driverRealtimeService;
    private final NotificationMapper notificationMapper;
    private final DriverProfileMapper driverProfileMapper;
    private final SysUserMapper sysUserMapper;
    private final SmsSender smsSender;

    public AlgorithmEventIngestServiceImpl(ViolationRecordMapper violationRecordMapper,
                                           TripViolationSummary tripSummary,
                                           DriverRealtimeService driverRealtimeService,
                                           NotificationMapper notificationMapper,
                                           DriverProfileMapper driverProfileMapper,
                                           SysUserMapper sysUserMapper,
                                           SmsSender smsSender) {
        this.violationRecordMapper = violationRecordMapper;
        this.tripSummary = tripSummary;
        this.driverRealtimeService = driverRealtimeService;
        this.notificationMapper = notificationMapper;
        this.driverProfileMapper = driverProfileMapper;
        this.sysUserMapper = sysUserMapper;
        this.smsSender = smsSender;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> ingest(AlgorithmEventIngestRequest request) {
        AlgorithmEventMapping.EventMeta meta = resolveMeta(request);
        if (meta == null) {
            throw new IllegalArgumentException("无法识别的算法事件类型: " + request.getEventCode());
        }

        LocalDateTime startTime = parseStartTime(request);
        int duration = request.getDurationSeconds() == null || request.getDurationSeconds() <= 0 ? 3 : request.getDurationSeconds();
        LocalDateTime endTime = parseEndTime(request, startTime, duration);

        DrivingSession session = tripSummary.lockSession(parseSessionId(request.getSessionId()));
        SysUser operator = UserContextHolder.get();
        DriverProfile driver = driverProfileMapper.selectById(session.getDriverId());
        if (operator == null || !operator.isEnabledUser() || !Integer.valueOf(3).equals(operator.getRole())
                || driver == null || !Integer.valueOf(0).equals(driver.getDeleted())
                || !operator.getId().equals(driver.getUserId())) {
            throw new IllegalArgumentException("无权上报该行程的事件");
        }
        if (session.getEndTime() != null) throw new IllegalStateException("行程已结束");
        ViolationRecord record = new ViolationRecord();
        record.setSessionId(session.getId());
        record.setViolationType(meta.violationType());
        record.setViolationDesc(buildDescription(meta, request));
        record.setDangerLevel(request.getDangerLevel() == null ? meta.defaultDangerLevel() : request.getDangerLevel());
        record.setConfidence(ConfidenceScale.forStorage(request.getConfidence()));
        record.setStartTime(startTime);
        record.setEndTime(endTime);
        record.setDurationSeconds(duration);
        record.setDeleted(0);
        violationRecordMapper.insert(record);

        session.setInferenceStatus(1);
        session.setStreamOnlineStatus(1);
        session.setLastStreamHeartbeatTime(LocalDateTime.now());
        tripSummary.refresh(session);
        notifyDriverLowScoreRisk(session, meta, record);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("violationId", record.getId());
        result.put("sessionId", request.getSessionId());
        result.put("businessCategory", meta.businessCategory());
        result.put("eventCode", meta.code());
        result.put("label", meta.label());
        result.put("violationType", meta.violationType());
        result.put("dangerLevel", record.getDangerLevel());
        result.put("description", record.getViolationDesc());
        return result;
    }

    private void notifyDriverLowScoreRisk(DrivingSession session, AlgorithmEventMapping.EventMeta meta, ViolationRecord latestRecord) {
        if (session == null || session.getDriverId() == null || session.getSessionScore() == null) {
            return;
        }
        if (session.getSessionScore().intValue() >= 60 || latestRecord == null || latestRecord.getId() == null) {
            return;
        }
        DriverProfile profile = driverProfileMapper.selectById(session.getDriverId());
        if (profile == null || profile.getUserId() == null) {
            return;
        }
        String marker = "LOW_SCORE_SMS|session=" + session.getId() + "|violation=" + latestRecord.getId() + "|";
        Long existing = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getTargetUserId, profile.getUserId())
                .eq(Notification::getDeleted, 0)
                .like(Notification::getContent, marker));
        if (existing != null && existing > 0) {
            return;
        }
        Notification notification = new Notification();
        notification.setTitle("安全分过低，请立即整改驾驶行为");
        notification.setContent(marker + "当前安全分已低于60分，且检测到新的违规行为：" + meta.label() + "。请立即靠边休整并规范驾驶。");
        notification.setType("alert");
        notification.setAuthorName("实时风控引擎");
        notification.setTargetUserId(profile.getUserId());
        notification.setIsPinned(1);
        notification.setStatus(1);
        notification.setPublishTime(LocalDateTime.now());
        notification.setDeleted(0);
        notificationMapper.insert(notification);

        SysUser driverUser = sysUserMapper.selectById(profile.getUserId());
        if (driverUser == null) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                smsSender.sendRiskAlert(driverUser.getPhone(), driverUser.getRealName(), meta.label(), session.getSessionScore().intValue());
            }
        });
    }

    private AlgorithmEventMapping.EventMeta resolveMeta(AlgorithmEventIngestRequest request) {
        AlgorithmEventMapping.EventMeta meta = AlgorithmEventMapping.byCode(request.getEventCode());
        if (meta != null) return meta;
        meta = AlgorithmEventMapping.byRawDetection(request.getRawDetection());
        if (meta != null) return meta;
        return AlgorithmEventMapping.byEmotionLabel(request.getEmotionLabel());
    }

    private String buildDescription(AlgorithmEventMapping.EventMeta meta, AlgorithmEventIngestRequest request) {
        if (request.getRemark() != null && !request.getRemark().isBlank()) {
            return meta.code() + "|" + meta.label() + "|" + request.getRemark().trim();
        }
        return meta.code() + "|" + meta.label();
    }

    private LocalDateTime parseStartTime(AlgorithmEventIngestRequest request) {
        if (request.getStartTime() != null && !request.getStartTime().isBlank()) {
            return LocalDateTime.parse(request.getStartTime(), API_TIME);
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(request.getTimestamp()), ZoneId.systemDefault());
    }

    private LocalDateTime parseEndTime(AlgorithmEventIngestRequest request, LocalDateTime startTime, int duration) {
        if (request.getEndTime() != null && !request.getEndTime().isBlank()) {
            return LocalDateTime.parse(request.getEndTime(), API_TIME);
        }
        return startTime.plusSeconds(duration);
    }

    private Long parseSessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId不能为空");
        }
        Long resolved = driverRealtimeService.resolveDrivingSessionId(sessionId, null);
        if (resolved != null) {
            return resolved;
        }
        if (sessionId.startsWith("TRIP-")) {
            return Long.parseLong(sessionId.replace("TRIP-", "")) - 100000;
        }
        if (sessionId.startsWith("db-session-")) {
            return Long.parseLong(sessionId.replace("db-session-", ""));
        }
        return Long.parseLong(sessionId);
    }
}
