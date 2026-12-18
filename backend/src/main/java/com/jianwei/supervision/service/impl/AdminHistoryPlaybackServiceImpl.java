package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.mapper.VehicleInfoMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import com.jianwei.supervision.service.AdminHistoryPlaybackService;
import com.jianwei.supervision.service.VodRecordingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminHistoryPlaybackServiceImpl implements AdminHistoryPlaybackService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DrivingSessionMapper drivingSessionMapper;
    private final DriverProfileMapper driverProfileMapper;
    private final SysUserMapper sysUserMapper;
    private final VehicleInfoMapper vehicleInfoMapper;
    private final ViolationRecordMapper violationRecordMapper;
    private final VodRecordingService vodRecordingService;

    @Override
    public List<Map<String, Object>> list(Long operatorId, String date, String risk) {
        Set<Long> allowedSessionIds = allowedSessionIds(operatorId);
        if (allowedSessionIds.isEmpty()) {
            return List.of();
        }
        return drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                        .in(DrivingSession::getId, allowedSessionIds)
                        .eq(DrivingSession::getDeleted, 0)
                        .isNotNull(DrivingSession::getEndTime)
                        .orderByDesc(DrivingSession::getStartTime))
                .stream()
                .map(this::toHistoryItem)
                .filter(item -> match(item, date, risk))
                .toList();
    }

    @Override
    public Map<String, Object> detail(Long sessionId, Long operatorId) {
        if (!allowedSessionIds(operatorId).contains(sessionId)) {
            throw new IllegalArgumentException("无权查看该历史回放");
        }
        DrivingSession session = drivingSessionMapper.selectById(sessionId);
        if (session == null || Integer.valueOf(1).equals(session.getDeleted())) {
            throw new IllegalArgumentException("历史行程不存在");
        }
        return toHistoryItem(session);
    }

    private Map<String, Object> toHistoryItem(DrivingSession session) {
        long violationCount = violationRecordMapper.selectCount(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getSessionId, session.getId())
                .eq(ViolationRecord::getDeleted, 0));
        DriverProfile profile = session.getDriverId() == null ? null : driverProfileMapper.selectById(session.getDriverId());
        SysUser user = profile == null || profile.getUserId() == null ? null : sysUserMapper.selectById(profile.getUserId());
        String plate = resolvePlateNo(session);
        String driverName = user == null ? "驾驶员" : user.getRealName();
        List<Map<String, Object>> logs = violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                        .eq(ViolationRecord::getSessionId, session.getId())
                        .eq(ViolationRecord::getDeleted, 0)
                        .orderByDesc(ViolationRecord::getStartTime))
                .stream()
                .map(record -> {
                    Map<String, Object> log = new LinkedHashMap<>();
                    log.put("id", "log-" + record.getId());
                    log.put("violationId", record.getId());
                    log.put("time", format(record.getStartTime()));
                    log.put("type", record.getDangerLevel() != null && record.getDangerLevel() >= 3 ? "danger" : "warn");
                    log.put("msg", buildReadableDescription(record.getViolationDesc()));
                    log.put("startOffsetSeconds", calculateOffsetSeconds(session.getStartTime(), record.getStartTime()));
                    log.put("endOffsetSeconds", calculateOffsetSeconds(session.getStartTime(), record.getEndTime()));
                    return log;
                })
                .toList();

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", String.valueOf(session.getId()));
        item.put("tripId", "TRIP-" + (100000 + session.getId()));
        item.put("driverId", session.getDriverId());
        item.put("driver", driverName);
        item.put("driverName", driverName);
        item.put("plate", plate);
        item.put("vehiclePlate", plate);
        item.put("startTime", format(session.getStartTime()));
        item.put("endTime", format(session.getEndTime()));
        item.put("durationSeconds", session.getDurationSeconds());
        item.put("duration", formatDuration(session.getDurationSeconds()));
        item.put("durationText", formatDuration(session.getDurationSeconds()));
        item.put("avgScore", session.getSessionScore());
        item.put("score", session.getSessionScore());
        item.put("violations", violationCount);
        item.put("violationCount", violationCount);
        Map<String, Object> vod = vodRecordingService.resolveRecording(session.getId(), session.getRoomId(), session.getVodFileId(), format(session.getStartTime()), format(session.getEndTime()));
        String resolvedVideoUrl = session.getPlaybackUrl();
        if ((resolvedVideoUrl == null || resolvedVideoUrl.isBlank()) && session.getVodFileId() != null && session.getVodFileId().startsWith("http")) {
            resolvedVideoUrl = session.getVodFileId();
        }
        if (resolvedVideoUrl == null || resolvedVideoUrl.isBlank()) {
            resolvedVideoUrl = String.valueOf(vod.get("videoUrl"));
            if ("null".equals(resolvedVideoUrl)) {
                resolvedVideoUrl = null;
            }
        }
        item.put("videoUrl", resolvedVideoUrl);
        item.put("playbackUrl", resolvedVideoUrl);
        item.put("vodFileId", vod.get("fileId"));
        item.put("vodMatched", vod.get("matched"));
        item.put("vodSource", vod.get("source"));
        item.put("videoStartTime", format(session.getStartTime()));
        item.put("videoEndTime", format(session.getEndTime()));
        item.put("videoDurationSeconds", session.getDurationSeconds());
        item.put("route", plate.equals("未绑定车辆") ? "系统已记录本次行程轨迹" : "车辆 " + plate + " 行驶轨迹已归档");
        item.put("riskLevel", resolveRiskLevel(session.getSessionScore()));
        item.put("summary", buildSummary(session, violationCount));
        item.put("logs", logs);
        return item;
    }

    private Set<Long> allowedSessionIds(Long operatorId) {
        SysUser operator = sysUserMapper.selectById(operatorId);
        if (operator == null || Integer.valueOf(1).equals(operator.getDeleted())) {
            return Set.of();
        }
        LambdaQueryWrapper<DrivingSession> wrapper = new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getDeleted, 0);
        if (Integer.valueOf(2).equals(operator.getRole())) {
            List<Long> driverIds = driverProfileMapper.selectList(new LambdaQueryWrapper<DriverProfile>()
                            .eq(DriverProfile::getCreatedBy, operatorId)
                            .eq(DriverProfile::getDeleted, 0))
                    .stream()
                    .map(DriverProfile::getId)
                    .toList();
            if (driverIds.isEmpty()) {
                return Set.of();
            }
            wrapper.in(DrivingSession::getDriverId, driverIds);
        }
        return new HashSet<>(drivingSessionMapper.selectList(wrapper).stream().map(DrivingSession::getId).toList());
    }

    private String resolvePlateNo(DrivingSession session) {
        if (session.getVehicleId() == null) {
            return "未绑定车辆";
        }
        var vehicle = vehicleInfoMapper.selectById(session.getVehicleId());
        return vehicle == null || vehicle.getPlateNo() == null || vehicle.getPlateNo().isBlank() ? "未绑定车辆" : vehicle.getPlateNo();
    }

    private boolean match(Map<String, Object> item, String date, String risk) {
        boolean matchDate = date == null || date.isBlank() || String.valueOf(item.get("startTime")).startsWith(date);
        long count = Long.parseLong(String.valueOf(item.get("violations")));
        boolean matchRisk = risk == null || risk.isBlank() || "all".equals(risk) || ("safe".equals(risk) ? count == 0 : count > 0);
        return matchDate && matchRisk;
    }

    private String format(LocalDateTime time) {
        return time == null ? null : time.format(FMT);
    }

    private Integer calculateOffsetSeconds(LocalDateTime baseTime, LocalDateTime targetTime) {
        if (baseTime == null || targetTime == null) {
            return null;
        }
        return Math.max(0, (int) Duration.between(baseTime, targetTime).getSeconds());
    }

    private String buildReadableDescription(String description) {
        if (description == null || description.isBlank()) {
            return "异常驾驶行为";
        }
        String[] parts = description.split("\\|");
        if (parts.length >= 3 && !parts[2].isBlank()) {
            return parts[2].trim();
        }
        if (parts.length >= 2 && !parts[1].isBlank()) {
            return parts[1].trim();
        }
        return description;
    }

    private String resolveRiskLevel(java.math.BigDecimal score) {
        double value = score == null ? 100D : score.doubleValue();
        if (value >= 90) return "safe";
        if (value >= 75) return "moderate";
        return "serious";
    }

    private String formatDuration(Integer durationSeconds) {
        int total = durationSeconds == null ? 0 : Math.max(0, durationSeconds);
        int hours = total / 3600;
        int minutes = (total % 3600) / 60;
        int seconds = total % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }

    private String buildSummary(DrivingSession session, long violations) {
        return "该行程于 " + format(session.getStartTime()) + " 发车，" + format(session.getEndTime()) + " 结束，持续 " + formatDuration(session.getDurationSeconds())
                + "，安全评分 " + (session.getSessionScore() == null ? 100 : session.getSessionScore().intValue()) + " 分，"
                + (violations > 0 ? "共 " + violations + " 次违规。" : "未识别到违规记录。");
    }
}
