package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.common.AlgorithmEventMapping;
import com.jianwei.supervision.common.ConfidenceScale;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.violation.ViolationAppealRequest;
import com.jianwei.supervision.dto.violation.ViolationAppealReviewRequest;
import com.jianwei.supervision.dto.violation.ViolationCreateRequest;
import com.jianwei.supervision.dto.violation.ViolationQueryRequest;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.entity.ViolationAppeal;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.entity.VideoSegment;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.mapper.VehicleInfoMapper;
import com.jianwei.supervision.mapper.ViolationAppealMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import com.jianwei.supervision.mapper.VideoSegmentMapper;
import com.jianwei.supervision.service.ViolationManageService;
import com.jianwei.supervision.service.TripViolationSummary;
import com.jianwei.supervision.service.VodRecordingService;
import com.jianwei.supervision.vo.violation.ViolationManageItemVO;
import com.jianwei.supervision.vo.violation.ViolationClipExportVO;
import com.jianwei.supervision.vo.violation.ViolationPlaybackVO;
import com.jianwei.supervision.vo.violation.ViolationStatsVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ViolationManageServiceImpl implements ViolationManageService {
    private static final DateTimeFormatter API_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter VIEW_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ViolationRecordMapper violationRecordMapper;
    private final ViolationAppealMapper violationAppealMapper;
    private final DriverProfileMapper driverProfileMapper;
    private final DrivingSessionMapper drivingSessionMapper;
    private final SysUserMapper sysUserMapper;
    private final VehicleInfoMapper vehicleInfoMapper;
    private final VideoSegmentMapper videoSegmentMapper;
    private final VodRecordingService vodRecordingService;
    private final TripViolationSummary tripSummary;

    public ViolationManageServiceImpl(ViolationRecordMapper violationRecordMapper, ViolationAppealMapper violationAppealMapper,
                                      DriverProfileMapper driverProfileMapper, DrivingSessionMapper drivingSessionMapper,
                                      SysUserMapper sysUserMapper, VehicleInfoMapper vehicleInfoMapper,
                                      VideoSegmentMapper videoSegmentMapper,
                                      VodRecordingService vodRecordingService, TripViolationSummary tripSummary) {
        this.tripSummary = tripSummary;
        this.violationRecordMapper = violationRecordMapper;
        this.violationAppealMapper = violationAppealMapper;
        this.driverProfileMapper = driverProfileMapper;
        this.drivingSessionMapper = drivingSessionMapper;
        this.sysUserMapper = sysUserMapper;
        this.vehicleInfoMapper = vehicleInfoMapper;
        this.videoSegmentMapper = videoSegmentMapper;
        this.vodRecordingService = vodRecordingService;
    }

    @Override
    public PageResponse<ViolationManageItemVO> page(ViolationQueryRequest request, Long operatorId) {
        Set<Long> allowedSessionIds = allowedSessionIds(operatorId);
        if (allowedSessionIds.isEmpty()) {
            return new PageResponse<>(List.of(), 0L, request.getPage(), request.getPageSize());
        }
        List<ViolationManageItemVO> all = violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                        .in(ViolationRecord::getSessionId, allowedSessionIds)
                        .eq(ViolationRecord::getDeleted, 0)
                        .orderByDesc(ViolationRecord::getStartTime))
                .stream().map(this::toVO).filter(item -> match(item, request)).toList();
        int from = (int) Math.min((request.getPage() - 1) * request.getPageSize(), all.size());
        int to = (int) Math.min(from + request.getPageSize(), all.size());
        return new PageResponse<>(all.subList(from, to), (long) all.size(), request.getPage(), request.getPageSize());
    }

    @Override
    public ViolationStatsVO stats(Long operatorId) {
        Set<Long> allowedSessionIds = allowedSessionIds(operatorId);
        List<ViolationManageItemVO> all = allowedSessionIds.isEmpty() ? List.of() : violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                        .in(ViolationRecord::getSessionId, allowedSessionIds)
                        .eq(ViolationRecord::getDeleted, 0))
                .stream().map(this::toVO).toList();
        ViolationStatsVO vo = new ViolationStatsVO();
        vo.setDay(all.size());
        vo.setMonth(all.size());
        vo.setYear(all.size());
        vo.setPending((int) all.stream().filter(item -> "pending_cancellation".equals(item.getStatus())).count());
        vo.setRanking(all.stream().collect(Collectors.groupingBy(ViolationManageItemVO::getDriver, Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())).limit(5).map(entry -> {
                    ViolationStatsVO.ViolationRankingItemVO item = new ViolationStatsVO.ViolationRankingItemVO();
                    item.setName(entry.getKey());
                    item.setCount(entry.getValue().intValue());
                    return item;
                }).toList());
        return vo;
    }

    @Override
    public ViolationPlaybackVO playback(Long id, Long operatorId) {
        ViolationRecord record = getRecord(id, operatorId);
        DrivingSession session = record.getSessionId() == null ? null : drivingSessionMapper.selectById(record.getSessionId());
        if (session == null) {
            throw new IllegalArgumentException("违规所属行程不存在");
        }
        ViolationPlaybackVO playback = resolvePlayback(session, record);
        if (playback == null) throw new IllegalArgumentException("该违规暂无可用回放视频");
        return playback;
    }

    @Override
    public ViolationClipExportVO exportClip(Long id, Long operatorId) {
        ViolationPlaybackVO playback = playback(id, operatorId);
        ViolationClipExportVO vo = new ViolationClipExportVO();
        vo.setViolationId(playback.getViolationId());
        vo.setFileName("violation-" + playback.getViolationId() + ".mp4");
        vo.setClipDurationSeconds(playback.getClipDurationSeconds() == null ? 0 : playback.getClipDurationSeconds());
        vo.setClipUrl(playback.getVideoUrl());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(ViolationCreateRequest request, Long operatorId) {
        Long sessionId = Long.parseLong(request.getTripId().replace("TRIP-", "")) - 100000;
        DrivingSession session = tripSummary.lockSession(sessionId);
        requireAccess(session, operatorId, true);
        LocalDateTime start = LocalDateTime.parse(request.getStartTime(), API_TIME);
        int duration = request.getDurationSeconds() == null ? 10 : request.getDurationSeconds();
        if (request.getEndTime() != null && !request.getEndTime().isBlank()) {
            duration = (int) Math.max(1, Duration.between(start, LocalDateTime.parse(request.getEndTime(), API_TIME)).getSeconds());
        }
        ViolationRecord record = new ViolationRecord();
        record.setSessionId(session.getId());
        record.setViolationType(request.getViolationType());
        record.setViolationDesc(request.getViolationDesc());
        record.setDangerLevel(request.getDangerLevel());
        record.setConfidence(ConfidenceScale.forStorage(request.getConfidence()));
        record.setStartTime(start);
        record.setEndTime(start.plusSeconds(duration));
        record.setDurationSeconds(duration);
        record.setDeleted(0);
        violationRecordMapper.insert(record);
        tripSummary.refresh(session);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long operatorId) {
        LockedViolation target = lockViolation(id, operatorId, true);
        if (pendingAppeal(id, true) != null) {
            throw new IllegalStateException("请先处理该违规的待审申诉");
        }
        cancelViolation(target);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitAppeal(Long id, ViolationAppealRequest request, Long operatorId) {
        LockedViolation target = lockViolation(id, operatorId, false);
        if (pendingAppeal(id, true) != null) {
            throw new IllegalStateException("该违规已有待审核申诉");
        }
        ViolationAppeal appeal = new ViolationAppeal();
        appeal.setViolationId(id);
        appeal.setDriverId(target.session().getDriverId());
        appeal.setAppealReason(request.getReason());
        appeal.setAppealStatus(0);
        appeal.setDeleted(0);
        violationAppealMapper.insert(appeal);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewAppeal(Long appealId, ViolationAppealReviewRequest request, Long operatorId) {
        Integer status = request.getStatus();
        if (!Integer.valueOf(1).equals(status) && !Integer.valueOf(2).equals(status)) {
            throw new IllegalArgumentException("审核结果应为通过或驳回");
        }
        ViolationAppeal initial = violationAppealMapper.selectById(appealId);
        if (initial == null) throw new IllegalArgumentException("申诉记录不存在");
        LockedViolation target = lockViolation(initial.getViolationId(), operatorId, true);
        ViolationAppeal appeal = pendingAppeal(initial.getViolationId(), true);
        if (appeal == null || !appealId.equals(appeal.getId())
                || !target.session().getDriverId().equals(appeal.getDriverId())) {
            throw new IllegalStateException("申诉已处理或与当前行程不匹配");
        }
        appeal.setAppealStatus(status);
        appeal.setReviewBy(operatorId);
        appeal.setReviewTime(LocalDateTime.now());
        appeal.setReviewNote(request.getReason());
        violationAppealMapper.updateById(appeal);
        if (status == 1) cancelViolation(target);
    }

    private void cancelViolation(LockedViolation target) {
        target.record().setDeleted(1);
        violationRecordMapper.updateById(target.record());
        tripSummary.refresh(target.session());
    }

    private ViolationAppeal pendingAppeal(Long violationId, boolean lock) {
        return violationAppealMapper.selectOne(new LambdaQueryWrapper<ViolationAppeal>()
                .eq(ViolationAppeal::getViolationId, violationId)
                .eq(ViolationAppeal::getDeleted, 0)
                .eq(ViolationAppeal::getAppealStatus, 0)
                .orderByDesc(ViolationAppeal::getId)
                .last(lock ? "LIMIT 1 FOR UPDATE" : "LIMIT 1"));
    }

    ViolationManageItemVO toVO(ViolationRecord record) {
        DrivingSession session = record.getSessionId() == null ? null : drivingSessionMapper.selectById(record.getSessionId());
        DriverProfile profile = session == null ? null : driverProfileMapper.selectById(session.getDriverId());
        SysUser user = profile == null ? null : sysUserMapper.selectById(profile.getUserId());
        ViolationAppeal latestAppeal = pendingAppeal(record.getId(), false);
        ViolationManageItemVO vo = new ViolationManageItemVO();
        vo.setId("VIO-" + record.getId());
        vo.setDriver(user == null ? "未知驾驶员" : user.getRealName());
        var vehicle = session == null || session.getVehicleId() == null ? null : vehicleInfoMapper.selectById(session.getVehicleId());
        vo.setPlate(vehicle == null || vehicle.getPlateNo() == null || vehicle.getPlateNo().isBlank()
                ? "未绑定车辆" : vehicle.getPlateNo());
        vo.setType(label(record.getViolationType(), record.getViolationDesc()));
        vo.setLevel(level(record.getDangerLevel()));
        vo.setTime(record.getStartTime() == null ? "-" : record.getStartTime().format(VIEW_TIME));
        vo.setDuration((record.getDurationSeconds() == null ? 0 : record.getDurationSeconds()) + "s");
        vo.setStatus(latestAppeal != null ? "pending_cancellation" : "active");
        vo.setAppealId(latestAppeal == null ? null : latestAppeal.getId());
        vo.setThumbnail(buildThumbnail(record, session));
        vo.setConfidence(record.getConfidence() == null ? 90 : record.getConfidence().multiply(BigDecimal.valueOf(100)).intValue());
        vo.setTripId(record.getSessionId() == null ? "TRIP-UNKNOWN" : "TRIP-" + (100000 + record.getSessionId()));
        vo.setLocation("未记录位置");
        vo.setDescription(buildDisplayDescription(record.getViolationDesc()));
        vo.setAppealReason(latestAppeal == null ? null : latestAppeal.getAppealReason());
        vo.setAppealSubmitTime(latestAppeal == null || latestAppeal.getCreateTime() == null ? null : latestAppeal.getCreateTime().format(VIEW_TIME));
        attachVideoSegmentFields(vo, session, record);
        return vo;
    }

    private String buildDisplayDescription(String desc) {
        String remark = extractDescriptionPart(desc, 2);
        if (remark != null && !remark.isBlank()) {
            return remark;
        }
        String label = extractDescriptionPart(desc, 1);
        if (label != null && !label.isBlank()) {
            return label;
        }
        return desc;
    }

    private String buildThumbnail(ViolationRecord record, DrivingSession session) {
        return generateFallbackCover(record, session);
    }

    private void attachVideoSegmentFields(ViolationManageItemVO vo, DrivingSession session, ViolationRecord record) {
        if (session == null || record == null) return;
        ViolationPlaybackVO playback = resolvePlayback(session, record);
        if (playback == null) return;
        vo.setVideoUrl(playback.getVideoUrl());
        vo.setVideoStartTime(playback.getVideoStartTime());
        vo.setVideoEndTime(playback.getVideoEndTime());
        vo.setClipStartOffsetSeconds(playback.getClipStartOffsetSeconds());
        vo.setClipEndOffsetSeconds(playback.getClipEndOffsetSeconds());
    }

    private ViolationPlaybackVO resolvePlayback(DrivingSession session, ViolationRecord record) {
        LocalDateTime videoStart = session.getStartTime();
        LocalDateTime videoEnd = session.getEndTime();
        Integer duration = session.getDurationSeconds();
        String videoUrl = session.getPlaybackUrl();
        if ((videoUrl == null || videoUrl.isBlank()) && session.getVodFileId() != null && session.getVodFileId().startsWith("http")) {
            videoUrl = session.getVodFileId();
        }
        if (videoUrl == null || videoUrl.isBlank()) {
            Map<String, Object> vod = vodRecordingService.resolveRecording(session.getId(), session.getRoomId(),
                    session.getVodFileId(), formatTime(videoStart), formatTime(videoEnd));
            if (vod != null && !"vod-first-video-fallback".equals(vod.get("source"))) {
                videoUrl = (String) vod.get("videoUrl");
            }
        }
        if (videoUrl == null || videoUrl.isBlank()) {
            VideoSegment segment = resolveVideoSegment(session.getId(), record.getStartTime());
            if (segment == null) return null;
            videoUrl = segment.getFileUrl();
            videoStart = segment.getSegmentStartTime();
            videoEnd = segment.getSegmentEndTime();
            duration = segment.getDurationSeconds();
        }

        Integer startOffset = calculateOffsetSeconds(videoStart, record.getStartTime());
        LocalDateTime eventEnd = record.getEndTime();
        if (eventEnd == null && record.getStartTime() != null && record.getDurationSeconds() != null) {
            eventEnd = record.getStartTime().plusSeconds(record.getDurationSeconds());
        }
        if (eventEnd != null && videoEnd != null && eventEnd.isAfter(videoEnd)) {
            eventEnd = videoEnd;
        }
        Integer endOffset = calculateOffsetSeconds(videoStart, eventEnd);
        if (duration == null) duration = calculateOffsetSeconds(videoStart, videoEnd);
        if (endOffset != null && duration != null && duration > 0) endOffset = Math.min(duration, endOffset);

        ViolationPlaybackVO vo = new ViolationPlaybackVO();
        vo.setViolationId(record.getId());
        vo.setSessionId(session.getId());
        vo.setTripId("TRIP-" + (100000 + session.getId()));
        vo.setVideoUrl(videoUrl);
        vo.setVideoStartTime(formatTime(videoStart));
        vo.setVideoEndTime(formatTime(videoEnd));
        vo.setVideoDurationSeconds(duration);
        vo.setViolationStartTime(formatTime(record.getStartTime()));
        vo.setViolationEndTime(formatTime(record.getEndTime()));
        vo.setClipStartOffsetSeconds(startOffset);
        vo.setClipEndOffsetSeconds(endOffset);
        vo.setClipDurationSeconds(startOffset == null || endOffset == null ? null : Math.max(0, endOffset - startOffset));
        return vo;
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(VIEW_TIME);
    }

    private Integer calculateOffsetSeconds(LocalDateTime baseTime, LocalDateTime targetTime) {
        if (baseTime == null || targetTime == null) return null;
        return Math.max(0, (int) Duration.between(baseTime, targetTime).getSeconds());
    }

    private VideoSegment resolveVideoSegment(Long sessionId, LocalDateTime eventStart) {
        if (sessionId == null || eventStart == null) return null;
        // 相邻片段在交界时刻归入后一段，避免反复定位到上一段末尾。
        return videoSegmentMapper.selectList(new LambdaQueryWrapper<VideoSegment>()
                        .eq(VideoSegment::getSessionId, sessionId)
                        .eq(VideoSegment::getDeleted, 0))
                .stream()
                .filter(s -> s.getFileUrl() != null && !s.getFileUrl().isBlank())
                .filter(s -> s.getSegmentStartTime() != null && s.getSegmentEndTime() != null)
                .filter(s -> !eventStart.isBefore(s.getSegmentStartTime()) && eventStart.isBefore(s.getSegmentEndTime()))
                .filter(s -> s.getDurationSeconds() == null || Duration.between(s.getSegmentStartTime(), eventStart).getSeconds() < s.getDurationSeconds())
                .max(Comparator.comparing(VideoSegment::getSegmentStartTime).thenComparing(VideoSegment::getId))
                .orElse(null);
    }

    @SuppressWarnings("unused")
    private String buildThumbnailByFirstFrame(ViolationRecord record, DrivingSession session) {
        return generateFallbackCover(record, session);
    }

    private String generateFallbackCover(ViolationRecord record, DrivingSession session) {
        try {
            File dir = new File(System.getProperty("user.dir"), "runtime-data/evidence/violations");
            if (!dir.exists()) dir.mkdirs();
            String fileName = "vio-" + record.getId() + ".png";
            File output = new File(dir, fileName);
            if (!output.exists()) {
                BufferedImage image = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = image.createGraphics();
                g.setPaint(new GradientPaint(0, 0, new Color(15, 23, 42), 1280, 720, new Color(29, 78, 216)));
                g.fillRect(0, 0, 1280, 720);
                g.setColor(Color.WHITE);
                g.setFont(new Font("SansSerif", Font.BOLD, 44));
                g.drawString("违规取证封面", 60, 90);
                g.setFont(new Font("SansSerif", Font.PLAIN, 28));
                g.drawString("行程号: TRIP-" + (100000 + session.getId()), 60, 180);
                g.drawString("违规类型: " + label(record.getViolationType(), record.getViolationDesc()), 60, 300);
                g.drawString("违规时间: " + record.getStartTime().format(VIEW_TIME), 60, 360);
                g.drawString("时长: " + record.getDurationSeconds() + "s", 60, 420);
                g.dispose();
                ImageIO.write(image, "png", output);
            }
            return "/evidence/violations/" + fileName;
        } catch (IOException ex) {
            return "https://picsum.photos/seed/vio" + record.getId() + "/640/360";
        }
    }

    private record LockedViolation(DrivingSession session, ViolationRecord record) {}

    private LockedViolation lockViolation(Long id, Long operatorId, boolean adminOnly) {
        ViolationRecord initial = violationRecordMapper.selectById(id);
        if (initial == null) throw new IllegalArgumentException("违规记录不存在");
        DrivingSession session = tripSummary.lockSession(initial.getSessionId());
        requireAccess(session, operatorId, adminOnly);
        ViolationRecord current = violationRecordMapper.selectOne(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getId, id)
                .eq(ViolationRecord::getSessionId, session.getId())
                .eq(ViolationRecord::getDeleted, 0)
                .last("FOR UPDATE"));
        if (current == null) throw new IllegalArgumentException("违规记录不存在或已撤销");
        return new LockedViolation(session, current);
    }

    private void requireAccess(DrivingSession session, Long operatorId, boolean adminOnly) {
        SysUser operator = operatorId == null ? null : sysUserMapper.selectById(operatorId);
        if (operator == null || !operator.isEnabledUser()) throw new IllegalArgumentException("当前账号不可用");
        if (Integer.valueOf(1).equals(operator.getRole())) return;
        DriverProfile driver = driverProfileMapper.selectById(session.getDriverId());
        if (driver != null && Integer.valueOf(0).equals(driver.getDeleted())) {
            if (Integer.valueOf(2).equals(operator.getRole()) && operatorId.equals(driver.getCreatedBy())) return;
            if (!adminOnly && Integer.valueOf(3).equals(operator.getRole()) && operatorId.equals(driver.getUserId())) return;
        }
        throw new IllegalArgumentException("无权操作该行程违规");
    }

    private ViolationRecord getRecord(Long id, Long operatorId) {
        ViolationRecord record = violationRecordMapper.selectById(id);
        if (record == null || Integer.valueOf(1).equals(record.getDeleted())) throw new IllegalArgumentException("违规记录不存在");
        if (!allowedSessionIds(operatorId).contains(record.getSessionId())) throw new IllegalArgumentException("无权操作该违规记录");
        return record;
    }

    private Set<Long> allowedSessionIds(Long operatorId) {
        SysUser operator = operatorId == null ? null : sysUserMapper.selectById(operatorId);
        if (operator == null || !operator.isEnabledUser()) {
            return Set.of();
        }
        LambdaQueryWrapper<DrivingSession> wrapper = new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getDeleted, 0);
        if (!Integer.valueOf(1).equals(operator.getRole())) {
            boolean manager = Integer.valueOf(2).equals(operator.getRole());
            if (!manager && !Integer.valueOf(3).equals(operator.getRole())) return Set.of();
            List<Long> driverIds = driverProfileMapper.selectList(new LambdaQueryWrapper<DriverProfile>()
                            .eq(manager, DriverProfile::getCreatedBy, operatorId)
                            .eq(!manager, DriverProfile::getUserId, operatorId)
                            .eq(DriverProfile::getDeleted, 0))
                    .stream()
                    .map(DriverProfile::getId)
                    .toList();
            if (driverIds.isEmpty()) {
                return Set.of();
            }
            wrapper.in(DrivingSession::getDriverId, driverIds);
        }
        return new HashSet<>(drivingSessionMapper.selectList(wrapper)
                .stream()
                .map(DrivingSession::getId)
                .toList());
    }

    private boolean match(ViolationManageItemVO item, ViolationQueryRequest request) {
        boolean keyword = request.getKeyword() == null || request.getKeyword().isBlank() || item.getDriver().contains(request.getKeyword()) || item.getPlate().contains(request.getKeyword()) || item.getId().contains(request.getKeyword()) || item.getTripId().contains(request.getKeyword());
        boolean type = request.getType() == null || request.getType().isBlank() || "all".equals(request.getType()) || request.getType().equals(item.getType());
        boolean level = request.getLevel() == null || request.getLevel().isBlank() || "all".equals(request.getLevel()) || request.getLevel().equals(item.getLevel());
        boolean date = request.getDate() == null || request.getDate().isBlank() || item.getTime().startsWith(request.getDate());
        boolean scope = request.getScope() == null || request.getScope().isBlank()
                || ("pending".equals(request.getScope()) && "pending_cancellation".equals(item.getStatus()))
                || ("active".equals(request.getScope()) && !"pending_cancellation".equals(item.getStatus()));
        return keyword && type && level && date && scope;
    }

    private String level(Integer d) { if (d == null || d <= 1) return "low"; if (d == 2) return "medium"; if (d == 3) return "high"; return "critical"; }
    private String label(Integer type, String desc) {
        String eventCode = extractDescriptionPart(desc, 0);
        String eventLabel = extractDescriptionPart(desc, 1);
        if (eventCode != null) {
            AlgorithmEventMapping.EventMeta meta = AlgorithmEventMapping.byCode(eventCode);
            if (meta != null) {
                return meta.label();
            }
        }
        if (eventLabel != null && !eventLabel.isBlank()) {
            return eventLabel;
        }
        return switch (type == null ? 0 : type) {
            case 1 -> "疲劳驾驶";
            case 2 -> "酒驾";
            case 3 -> "危险情绪";
            case 4 -> "分心驾驶";
            default -> "异常驾驶行为";
        };
    }

    private String extractDescriptionPart(String desc, int index) {
        if (desc == null || desc.isBlank()) {
            return null;
        }
        String[] parts = desc.split("\\|");
        if (index < 0 || index >= parts.length) {
            return null;
        }
        String value = parts[index] == null ? null : parts[index].trim();
        return value == null || value.isBlank() ? null : value;
    }
}
