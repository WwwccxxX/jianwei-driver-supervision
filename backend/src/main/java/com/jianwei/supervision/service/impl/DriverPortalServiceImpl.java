package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.common.TripSafetyScoreCalculator;
import com.jianwei.supervision.config.UploadProperties;
import com.jianwei.supervision.dto.driver.DriverRealtimeVideoUploadRequest;
import com.jianwei.supervision.dto.driver.DriverSelfProfileUpdateRequest;
import com.jianwei.supervision.dto.violation.ViolationAppealRequest;
import com.jianwei.supervision.dto.violation.ViolationQueryRequest;
import com.jianwei.supervision.entity.DriverDocument;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.DriverSafetyProfile;
import com.jianwei.supervision.entity.DriverVehicleBind;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.MonthlyReport;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.entity.VehicleInfo;
import com.jianwei.supervision.entity.VideoSegment;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.mapper.DriverDocumentMapper;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.DriverSafetyProfileMapper;
import com.jianwei.supervision.mapper.DriverVehicleBindMapper;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import com.jianwei.supervision.mapper.MonthlyReportMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.mapper.VehicleInfoMapper;
import com.jianwei.supervision.mapper.VideoSegmentMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import com.jianwei.supervision.service.DriverPortalService;
import com.jianwei.supervision.service.TripViolationSummary;
import com.jianwei.supervision.service.DriverRealtimeService;
import com.jianwei.supervision.service.MonthlyReportService;
import com.jianwei.supervision.vo.driver.DriverProfileVO;
import com.jianwei.supervision.vo.report.MonthlyReportVO;
import com.jianwei.supervision.vo.violation.ViolationClipExportVO;
import com.jianwei.supervision.vo.violation.ViolationManageItemVO;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DriverPortalServiceImpl implements DriverPortalService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final DriverProfileMapper driverProfileMapper;
    private final DrivingSessionMapper drivingSessionMapper;
    private final TripViolationSummary tripSummary;
    private final ViolationManageServiceImpl violationManageServiceImpl;
    private final ViolationRecordMapper violationRecordMapper;
    private final MonthlyReportMapper monthlyReportMapper;
    private final MonthlyReportService monthlyReportService;
    private final SysUserMapper sysUserMapper;
    private final DriverVehicleBindMapper driverVehicleBindMapper;
    private final VehicleInfoMapper vehicleInfoMapper;
    private final DriverDocumentMapper driverDocumentMapper;
    private final DriverSafetyProfileMapper driverSafetyProfileMapper;
    private final VideoSegmentMapper videoSegmentMapper;
    private final DriverRealtimeService driverRealtimeService;
    private final UploadProperties uploadProperties;

    public DriverPortalServiceImpl(DriverProfileMapper driverProfileMapper, DrivingSessionMapper drivingSessionMapper, ViolationManageServiceImpl violationManageServiceImpl, ViolationRecordMapper violationRecordMapper, MonthlyReportMapper monthlyReportMapper, MonthlyReportService monthlyReportService, SysUserMapper sysUserMapper, DriverVehicleBindMapper driverVehicleBindMapper, VehicleInfoMapper vehicleInfoMapper, DriverDocumentMapper driverDocumentMapper, DriverSafetyProfileMapper driverSafetyProfileMapper, VideoSegmentMapper videoSegmentMapper, DriverRealtimeService driverRealtimeService, UploadProperties uploadProperties, TripViolationSummary tripSummary) {
        this.tripSummary = tripSummary;
        this.driverProfileMapper = driverProfileMapper;
        this.drivingSessionMapper = drivingSessionMapper;
        this.violationManageServiceImpl = violationManageServiceImpl;
        this.violationRecordMapper = violationRecordMapper;
        this.monthlyReportMapper = monthlyReportMapper;
        this.monthlyReportService = monthlyReportService;
        this.sysUserMapper = sysUserMapper;
        this.driverVehicleBindMapper = driverVehicleBindMapper;
        this.vehicleInfoMapper = vehicleInfoMapper;
        this.driverDocumentMapper = driverDocumentMapper;
        this.driverSafetyProfileMapper = driverSafetyProfileMapper;
        this.videoSegmentMapper = videoSegmentMapper;
        this.driverRealtimeService = driverRealtimeService;
        this.uploadProperties = uploadProperties;
    }

    @Override
    public PageResponse<ViolationManageItemVO> violations(Long userId, ViolationQueryRequest request) {
        DriverProfile profile = driverProfileMapper.selectOne(new LambdaQueryWrapper<DriverProfile>().eq(DriverProfile::getUserId, userId).eq(DriverProfile::getDeleted, 0).last("limit 1"));
        if (profile == null) return new PageResponse<>(List.of(), 0L, request.getPage(), request.getPageSize());
        List<Long> sessionIds = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                        .eq(DrivingSession::getDriverId, profile.getId())
                        .eq(DrivingSession::getDeleted, 0)
                        .orderByDesc(DrivingSession::getStartTime))
                .stream()
                .map(DrivingSession::getId)
                .toList();
        if (sessionIds.isEmpty()) {
            return new PageResponse<>(List.of(), 0L, request.getPage(), request.getPageSize());
        }
        List<ViolationManageItemVO> list = violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                        .in(ViolationRecord::getSessionId, sessionIds)
                        .eq(ViolationRecord::getDeleted, 0)
                        .orderByDesc(ViolationRecord::getStartTime))
                .stream().map(violationManageServiceImpl::toVO).toList();
        return new PageResponse<>(list, (long) list.size(), request.getPage(), request.getPageSize());
    }

    @Override
    public PageResponse<MonthlyReportVO> monthlyReports(Long userId, Long page, Long pageSize) {
        DriverProfile profile = driverProfileMapper.selectOne(new LambdaQueryWrapper<DriverProfile>().eq(DriverProfile::getUserId, userId).eq(DriverProfile::getDeleted, 0).last("limit 1"));
        if (profile == null) return new PageResponse<>(List.of(), 0L, page, pageSize);
        List<MonthlyReportVO> list = monthlyReportMapper.selectList(new LambdaQueryWrapper<MonthlyReport>()
                        .eq(MonthlyReport::getDriverId, profile.getId())
                        .eq(MonthlyReport::getDeleted, 0)
                        .orderByDesc(MonthlyReport::getReportMonth))
                .stream()
                .map(report -> {
                    MonthlyReportVO vo = new MonthlyReportVO();
                    vo.setId(report.getId());
                    vo.setDriverId(report.getDriverId());
                    vo.setReportMonth(report.getReportMonth());
                    vo.setReportTitle(report.getReportTitle());
                    vo.setAvgSessionScore(report.getAvgSessionScore() == null ? null : report.getAvgSessionScore().toPlainString());
                    vo.setTotalViolations(report.getTotalViolations());
                    vo.setReportMarkdown(report.getReportMarkdown());
                    vo.setPdfUrl(report.getPdfUrl());
                    vo.setReadStatus(report.getReadStatus());
                    vo.setReadTime(report.getReadTime() == null ? null : report.getReadTime().toString().replace('T', ' '));
                    return vo;
                })
                .toList();
        return new PageResponse<>(list, (long) list.size(), page, pageSize);
    }

    @Override
    public void markMonthlyReportRead(Long userId, Long reportId) {
        DriverProfile profile = driverProfileMapper.selectOne(new LambdaQueryWrapper<DriverProfile>()
                .eq(DriverProfile::getUserId, userId)
                .eq(DriverProfile::getDeleted, 0)
                .last("limit 1"));
        if (profile == null) {
            throw new IllegalArgumentException("驾驶员不存在");
        }
        MonthlyReport report = monthlyReportMapper.selectById(reportId);
        if (report == null || Integer.valueOf(1).equals(report.getDeleted()) || !profile.getId().equals(report.getDriverId())) {
            throw new IllegalArgumentException("月报不存在");
        }
        if (Integer.valueOf(1).equals(report.getReadStatus())) {
            return;
        }
        report.setReadStatus(1);
        report.setReadTime(LocalDateTime.now());
        monthlyReportMapper.updateById(report);
    }

    @Override
    public Map<String, Object> home(Long userId) {
        DriverProfile profile = getProfile(userId);
        SysUser user = sysUserMapper.selectById(userId);
        DrivingSession activeTrip = profile == null ? null : getActiveTrip(profile.getId());
        long todayDriveMinutes = profile == null ? 0 : countTodayDriveMinutes(profile.getId(), activeTrip);
        return Map.of(
                "driverName", user == null ? "驾驶员" : user.getRealName(),
                "vehiclePlate", getVehiclePlate(profile),
                "safetyScore", activeTrip == null ? 100.0 : tripScore(activeTrip.getId()),
                "todayDriveMinutes", todayDriveMinutes,
                "todayTripCount", countTodayTrips(profile),
                "currentTripStatus", activeTrip == null ? "待出车" : "进行中"
        );
    }

    @Override
    public Map<String, Object> trips(Long userId, String date, String risk) {
        DriverProfile profile = getProfile(userId);
        if (profile == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("activeTrip", null);
            result.put("history", List.of());
            return result;
        }
        DrivingSession activeTrip = getActiveTrip(profile.getId());
        List<Map<String, Object>> history = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>().eq(DrivingSession::getDriverId, profile.getId()).eq(DrivingSession::getDeleted, 0).isNotNull(DrivingSession::getEndTime).orderByDesc(DrivingSession::getStartTime)).stream().map(this::toTripHistory).filter(item -> matchTrip(item, date, risk)).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activeTrip", activeTrip == null ? null : Map.of("id", String.valueOf(activeTrip.getId()), "startTime", format(activeTrip.getStartTime())));
        result.put("history", history);
        return result;
    }

    @Override
    public Map<String, Object> startTrip(Long userId) {
        try {
            DriverProfile profile = getProfile(userId);
            if (profile == null) throw new IllegalArgumentException("驾驶员不存在");
            DrivingSession activeTrip = getActiveTrip(profile.getId());
            if (activeTrip != null) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("success", true);
                result.put("tripId", activeTrip.getId());
                result.put("startTime", format(activeTrip.getStartTime()));
                return result;
            }
            DrivingSession session = new DrivingSession();
            session.setDriverId(profile.getId());
            session.setVehicleId(getCurrentVehicleId(profile));
            session.setStreamOnlineStatus(1);
            session.setInferenceStatus(0);
            session.setLastStreamHeartbeatTime(LocalDateTime.now());
            session.setStartTime(LocalDateTime.now());
            session.setSessionScore(BigDecimal.valueOf(100.0));
            session.setViolationCount(0);
            session.setDeleted(0);
            drivingSessionMapper.insert(session);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("tripId", session.getId());
            result.put("startTime", format(session.getStartTime()));
            return result;
        } catch (NullPointerException ex) {
            throw new IllegalStateException("开始行程失败：NullPointerException", ex);
        }
    }

    @Override
    public Map<String, Object> endTrip(Long userId) {
        DriverProfile profile = getProfile(userId);
        if (profile == null) throw new IllegalArgumentException("驾驶员不存在");
        DrivingSession activeTrip = getActiveTrip(profile.getId());
        if (activeTrip == null) return Map.of("success", false, "message", "当前无进行中行程");
        tripSummary.close(activeTrip, LocalDateTime.now(), 0, false);
        return Map.of("success", true);
    }

    @Override
    public Map<String, Object> currentMonitor(Long userId) {
        DriverProfile profile = getProfile(userId);
        if (profile == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tripStatus", "idle");
            result.put("online", false);
            result.put("currentAlert", null);
            result.put("violations", List.of());
            return result;
        }
        DrivingSession activeTrip = getActiveTrip(profile.getId());
        if (activeTrip == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tripStatus", "idle");
            result.put("online", false);
            result.put("currentAlert", null);
            result.put("violations", List.of());
            return result;
        }
        List<Map<String, Object>> violations = violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>().eq(ViolationRecord::getSessionId, activeTrip.getId()).eq(ViolationRecord::getDeleted, 0).orderByDesc(ViolationRecord::getStartTime)).stream().limit(5).map(this::toMonitorViolation).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tripStatus", "running");
        result.put("online", true);
        result.put("tripId", String.valueOf(activeTrip.getId()));
        result.put("startedAt", format(activeTrip.getStartTime()));
        result.put("durationMinutes", Math.max(0, Duration.between(activeTrip.getStartTime(), LocalDateTime.now()).toMinutes()));
        result.put("safetyScore", tripScore(activeTrip.getId()));
        result.put("currentAlert", violations.isEmpty() ? null : violations.get(0));
        result.put("violations", violations);
        return result;
    }

    @Override
    public DriverProfileVO profile(Long userId) {
        DriverProfile profile = getProfile(userId);
        if (profile == null) throw new IllegalArgumentException("驾驶员不存在");
        SysUser user = sysUserMapper.selectById(userId);
        DriverProfileVO vo = new DriverProfileVO();
        String avatarUrl = user == null ? null : user.getAvatarUrl();
        if ((avatarUrl == null || avatarUrl.isBlank()) && profile.getPhotoUrl() != null && !profile.getPhotoUrl().isBlank()) {
            avatarUrl = profile.getPhotoUrl();
        }
        vo.setId(profile.getId());
        vo.setName(user == null ? "驾驶员" : user.getRealName());
        vo.setEmployeeId(profile.getEmployeeId());
        vo.setAvatar(avatarUrl);
        vo.setAvatarUrl(avatarUrl);
        vo.setPhone(user == null ? null : user.getPhone());
        vo.setEmail(user == null ? null : user.getEmail());
        vo.setIsOnline(user != null && Integer.valueOf(1).equals(user.getIsOnline()));
        vo.setEntryDate(profile.getHireDate() == null ? null : profile.getHireDate().toString());
        vo.setVehiclePlate(getVehiclePlate(profile));
        vo.setTags(buildProfileTags(profile, user != null && Integer.valueOf(1).equals(user.getIsOnline())));
        vo.setPassword("");
        vo.setLicenseType(profile.getLicenseType());
        vo.setLastLogin(user == null ? null : format(user.getLastLoginTime()));
        vo.setTotalTrips(countTotalTrips(profile));
        vo.setTotalViolations(countTotalViolations(profile));
        vo.setGender(profile.getGender() != null && profile.getGender() == 1 ? "男" : "女");
        vo.setAge(profile.getBirthDate() == null ? null : Math.max(0, java.time.Period.between(profile.getBirthDate(), java.time.LocalDate.now()).getYears()));
        vo.setAddress(profile.getAddress());
        vo.setSafetyProfileStatus(resolveSafetyProfileStatus(profile));
        vo.setViolations(List.of());
        vo.setDocs(driverDocumentMapper.selectList(new LambdaQueryWrapper<DriverDocument>().eq(DriverDocument::getDriverId, profile.getId()).eq(DriverDocument::getDeleted, 0).orderByAsc(DriverDocument::getId)).stream().map(item -> new com.jianwei.supervision.vo.driver.DriverDocumentVO(item.getDocName(), Integer.valueOf(1).equals(item.getUploadStatus()), item.getFileUrl())).toList());
        vo.setMonthlyReports(monthlyReportMapper.selectList(new LambdaQueryWrapper<MonthlyReport>().eq(MonthlyReport::getDriverId, profile.getId()).eq(MonthlyReport::getDeleted, 0).orderByDesc(MonthlyReport::getReportMonth)).stream().map(MonthlyReport::getReportMonth).toList());
        return vo;
    }

    @Override
    public void updateProfile(Long userId, DriverSelfProfileUpdateRequest request) {
        DriverProfile profile = getProfile(userId);
        if (profile == null) throw new IllegalArgumentException("驾驶员不存在");
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) throw new IllegalArgumentException("用户不存在");
        user.setRealName(request.getRealName());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        sysUserMapper.updateById(user);
        profile.setAddress(request.getAddress());
        driverProfileMapper.updateById(profile);
    }

    @Override
    public String uploadAvatar(Long userId, MultipartFile file) {
        DriverProfile profile = getProfile(userId);
        if (profile == null) throw new IllegalArgumentException("驾驶员不存在");
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) throw new IllegalArgumentException("用户不存在");
        validateAvatarFile(file);
        try {
            Path dir = Paths.get(System.getProperty("user.dir"), "runtime-data", "uploads", "avatars", String.valueOf(profile.getId()));
            Files.createDirectories(dir);
            String original = file.getOriginalFilename() == null ? "avatar.jpg" : file.getOriginalFilename();
            String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')) : ".jpg";
            String fileName = "avatar-" + System.currentTimeMillis() + ext;
            Path target = dir.resolve(fileName);
            file.transferTo(target);
            String avatarUrl = buildLanFileUrl("/uploads/avatars/" + profile.getId() + "/" + fileName);
            user.setAvatarUrl(avatarUrl);
            sysUserMapper.updateById(user);
            profile.setPhotoUrl(avatarUrl);
            driverProfileMapper.updateById(profile);
            return avatarUrl;
        } catch (IOException ex) {
            throw new IllegalStateException("头像上传失败");
        }
    }

    @Override
    public List<com.jianwei.supervision.vo.driver.DriverDocumentVO> uploadDocument(Long userId, String docName, MultipartFile file) {
        DriverProfile profile = getProfile(userId);
        if (profile == null) throw new IllegalArgumentException("驾驶员不存在");
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("上传文件不能为空");
        DriverDocument document = driverDocumentMapper.selectOne(new LambdaQueryWrapper<DriverDocument>()
                .eq(DriverDocument::getDriverId, profile.getId())
                .eq(DriverDocument::getDocName, docName)
                .eq(DriverDocument::getDeleted, 0)
                .last("limit 1"));
        if (document == null) throw new IllegalArgumentException("未找到对应档案项");
        try {
            Path dir = Paths.get(System.getProperty("user.dir"), "runtime-data", "driver-documents", String.valueOf(profile.getId()));
            Files.createDirectories(dir);
            String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
            String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')) : ".jpg";
            Path target = dir.resolve(document.getDocType() + "-" + System.currentTimeMillis() + ext);
            file.transferTo(target);
            document.setUploadStatus(1);
            document.setUploadTime(LocalDateTime.now());
            document.setFileUrl("runtime-data/driver-documents/" + profile.getId() + "/" + target.getFileName());
            driverDocumentMapper.updateById(document);
        } catch (IOException ex) {
            throw new IllegalStateException("资料上传失败");
        }
        return driverDocumentMapper.selectList(new LambdaQueryWrapper<DriverDocument>().eq(DriverDocument::getDriverId, profile.getId()).eq(DriverDocument::getDeleted, 0).orderByAsc(DriverDocument::getId)).stream().map(item -> new com.jianwei.supervision.vo.driver.DriverDocumentVO(item.getDocName(), Integer.valueOf(1).equals(item.getUploadStatus()), item.getFileUrl())).toList();
    }

    @Override
    public MonthlyReportVO monthlyReportDetail(Long userId, Long reportId) {
        return toMonthlyReportVO(getOwnedReport(userId, reportId));
    }

    @Override
    public void submitViolationAppeal(Long userId, Long violationId, ViolationAppealRequest request) {
        violationManageServiceImpl.submitAppeal(violationId, request, userId);
    }

    @Override
    public ViolationClipExportVO exportViolationClip(Long userId, Long violationId) {
        return violationManageServiceImpl.exportClip(violationId, userId);
    }

    @Override
    public com.jianwei.supervision.vo.violation.ViolationPlaybackVO violationPlayback(Long userId, Long violationId) {
        return violationManageServiceImpl.playback(violationId, userId);
    }

    private DriverProfile getProfile(Long userId) { return driverProfileMapper.selectOne(new LambdaQueryWrapper<DriverProfile>().eq(DriverProfile::getUserId, userId).eq(DriverProfile::getDeleted, 0).last("limit 1")); }
    private DrivingSession getActiveTrip(Long driverId) {
        DrivingSession session = drivingSessionMapper.selectOne(new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getDriverId, driverId)
                .eq(DrivingSession::getDeleted, 0)
                .isNull(DrivingSession::getEndTime)
                .orderByDesc(DrivingSession::getStartTime)
                .last("limit 1"));
        if (session == null) return null;
        if (isStaleOpenTrip(session)) {
            closeStaleTrip(session);
            return null;
        }
        return session;
    }
    private int countTodayTrips(DriverProfile profile) { if (profile == null) return 0; return Math.toIntExact(drivingSessionMapper.selectCount(new LambdaQueryWrapper<DrivingSession>().eq(DrivingSession::getDriverId, profile.getId()).eq(DrivingSession::getDeleted, 0).ge(DrivingSession::getStartTime, LocalDateTime.now().toLocalDate().atStartOfDay()))); }
    private int countTotalTrips(DriverProfile profile) { if (profile == null) return 0; return Math.toIntExact(drivingSessionMapper.selectCount(new LambdaQueryWrapper<DrivingSession>().eq(DrivingSession::getDriverId, profile.getId()).eq(DrivingSession::getDeleted, 0))); }
    private long countTodayDriveMinutes(Long driverId, DrivingSession activeTrip) {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        List<DrivingSession> todaySessions = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getDriverId, driverId)
                .eq(DrivingSession::getDeleted, 0)
                .ge(DrivingSession::getStartTime, startOfDay));
        long completedMinutes = todaySessions.stream()
                .filter(item -> item.getEndTime() != null)
                .mapToLong(item -> item.getDurationSeconds() == null ? Math.max(0, Duration.between(item.getStartTime(), item.getEndTime()).toMinutes()) : Math.max(0, item.getDurationSeconds() / 60L))
                .sum();
        long runningMinutes = activeTrip == null ? 0 : Math.max(0, Duration.between(activeTrip.getStartTime(), LocalDateTime.now()).toMinutes());
        return completedMinutes + runningMinutes;
    }
    private boolean isStaleOpenTrip(DrivingSession session) {
        if (session == null || session.getStartTime() == null) return false;
        LocalDateTime now = LocalDateTime.now();
        if (session.getStartTime().toLocalDate().isBefore(now.toLocalDate())) {
            return true;
        }
        LocalDateTime lastHeartbeat = session.getLastStreamHeartbeatTime();
        if (lastHeartbeat != null) {
            if (Duration.between(lastHeartbeat, now).toMinutes() >= 2) {
                return true;
            }
        } else if (Duration.between(session.getStartTime(), now).toMinutes() >= 2) {
            return true;
        }
        return Duration.between(session.getStartTime(), now).toHours() >= 12;
    }
    private void closeStaleTrip(DrivingSession session) {
        LocalDateTime fallbackEnd = session.getLastStreamHeartbeatTime() != null ? session.getLastStreamHeartbeatTime() : session.getStartTime().plusHours(1);
        if (fallbackEnd.isBefore(session.getStartTime())) {
            fallbackEnd = session.getStartTime().plusMinutes(1);
        }
        tripSummary.close(session, fallbackEnd, 2, true);
    }
    private int countTotalViolations(DriverProfile profile) { if (profile == null) return 0; List<Long> sessionIds = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>().eq(DrivingSession::getDriverId, profile.getId()).eq(DrivingSession::getDeleted, 0)).stream().map(DrivingSession::getId).toList(); if (sessionIds.isEmpty()) return 0; return Math.toIntExact(violationRecordMapper.selectCount(new LambdaQueryWrapper<ViolationRecord>().in(ViolationRecord::getSessionId, sessionIds).eq(ViolationRecord::getDeleted, 0))); }
    private List<String> buildProfileTags(DriverProfile profile, boolean online) { List<String> tags = new java.util.ArrayList<>(); if (profile != null && countTotalViolations(profile) == 0) tags.add("文明驾驶员"); if (online) tags.add("在线监控"); if (profile != null && getActiveTrip(profile.getId()) != null) tags.add("进行中行程"); if (tags.isEmpty()) tags.add("在岗驾驶员"); return tags; }
    private String resolveSafetyProfileStatus(DriverProfile profile) { if (profile == null) return "processing"; DriverSafetyProfile safetyProfile = driverSafetyProfileMapper.selectOne(new LambdaQueryWrapper<DriverSafetyProfile>().eq(DriverSafetyProfile::getDriverId, profile.getId()).eq(DriverSafetyProfile::getDeleted, 0).last("limit 1")); return safetyProfile != null && Integer.valueOf(1).equals(safetyProfile.getProfileStatus()) ? "ready" : "processing"; }
    private Long getCurrentVehicleId(DriverProfile profile) { if (profile == null) return null; DriverVehicleBind bind = driverVehicleBindMapper.selectOne(new LambdaQueryWrapper<DriverVehicleBind>().eq(DriverVehicleBind::getDriverId, profile.getId()).eq(DriverVehicleBind::getDeleted, 0).eq(DriverVehicleBind::getIsCurrent, 1).last("limit 1")); return bind == null ? null : bind.getVehicleId(); }
    private String getVehiclePlate(DriverProfile profile) { Long vehicleId = getCurrentVehicleId(profile); if (vehicleId == null) return "未绑定车辆"; VehicleInfo vehicleInfo = vehicleInfoMapper.selectById(vehicleId); return vehicleInfo == null ? "未绑定车辆" : vehicleInfo.getPlateNo(); }
    private double tripScore(Long sessionId) {
        List<ViolationRecord> violations = violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getSessionId, sessionId)
                .eq(ViolationRecord::getDeleted, 0)
                .orderByAsc(ViolationRecord::getStartTime));
        return TripSafetyScoreCalculator.calculateScore(violations);
    }
    private Long parseTripId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId不能为空");
        }
        if (sessionId.startsWith("TRIP-")) {
            return Long.parseLong(sessionId.replace("TRIP-", "")) - 100000;
        }
        if (sessionId.startsWith("db-session-")) {
            return Long.parseLong(sessionId.replace("db-session-", ""));
        }
        return Long.parseLong(sessionId);
    }
    private byte[] decodeBase64Payload(String videoBase64) {
        String payload = videoBase64;
        int commaIdx = payload.indexOf(',');
        if (commaIdx >= 0) {
            payload = payload.substring(commaIdx + 1);
        }
        return Base64.getDecoder().decode(payload);
    }
    private void upsertVideoSegment(DrivingSession session, String fileUrl, long fileSize) {
        VideoSegment segment = videoSegmentMapper.selectOne(new LambdaQueryWrapper<VideoSegment>()
                .eq(VideoSegment::getSessionId, session.getId())
                .eq(VideoSegment::getDeleted, 0)
                .orderByDesc(VideoSegment::getId)
                .last("limit 1"));
        LocalDateTime segmentEndTime = session.getEndTime() == null ? LocalDateTime.now() : session.getEndTime();
        int duration = session.getDurationSeconds() == null ? Math.max(1, (int) Duration.between(session.getStartTime(), segmentEndTime).getSeconds()) : session.getDurationSeconds();
        if (segment == null) {
            segment = new VideoSegment();
            segment.setSessionId(session.getId());
            segment.setDeleted(0);
        }
        segment.setSegmentStartTime(session.getStartTime());
        segment.setSegmentEndTime(segmentEndTime);
        segment.setDurationSeconds(duration);
        segment.setFileUrl(fileUrl);
        segment.setFileSize(fileSize);
        if (segment.getId() == null) {
            videoSegmentMapper.insert(segment);
        } else {
            videoSegmentMapper.updateById(segment);
        }
    }
    private String resolveVideoExtension(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) {
            return ".mp4";
        }
        String lower = mimeType.toLowerCase();
        if (lower.contains("webm")) return ".webm";
        if (lower.contains("ogg")) return ".ogg";
        return ".mp4";
    }
    private String buildPlaybackUrl(Long sessionId) {
        if (sessionId == null) {
            return null;
        }
        VideoSegment segment = resolveVideoSegment(sessionId);
        if (segment != null && segment.getFileUrl() != null && !segment.getFileUrl().isBlank()) {
            return segment.getFileUrl();
        }
        Path playbackFile = Paths.get(System.getProperty("user.dir"), "runtime-data", "playback", String.valueOf(sessionId), "record.mp4");
        if (!Files.exists(playbackFile)) {
            return null;
        }
        return buildLanFileUrl("/playback/" + sessionId + "/record.mp4");
    }

    private VideoSegment resolveVideoSegment(Long sessionId) {
        if (sessionId == null) {
            return null;
        }
        return videoSegmentMapper.selectOne(new LambdaQueryWrapper<VideoSegment>()
                .eq(VideoSegment::getSessionId, sessionId)
                .eq(VideoSegment::getDeleted, 0)
                .orderByDesc(VideoSegment::getId)
                .last("limit 1"));
    }
    private String buildLanFileUrl(String relativePath) {
        String configuredBaseUrl = uploadProperties.getPublicBaseUrl();
        if (configuredBaseUrl != null && !configuredBaseUrl.isBlank()) {
            return configuredBaseUrl.replaceAll("/+$", "") + relativePath;
        }
        // Let the browser use its own origin, including an HTTPS development proxy.
        return relativePath;
    }
    private void validateAvatarFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("头像文件不能为空");
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        if (!(contentType.contains("jpeg") || contentType.contains("jpg") || contentType.contains("png") || contentType.contains("webp"))) {
            throw new IllegalArgumentException("头像仅支持 jpg、png、webp 格式");
        }
        long maxBytes = Math.max(1L, uploadProperties.getMaxAvatarSizeMb()) * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException("头像大小不能超过" + uploadProperties.getMaxAvatarSizeMb() + "MB");
        }
    }
    private MonthlyReport getOwnedReport(Long userId, Long reportId) { DriverProfile profile = getProfile(userId); if (profile == null) throw new IllegalArgumentException("驾驶员不存在"); MonthlyReport report = monthlyReportMapper.selectById(reportId); if (report == null || Integer.valueOf(1).equals(report.getDeleted()) || !profile.getId().equals(report.getDriverId())) throw new IllegalArgumentException("月报不存在"); return report; }
    private MonthlyReportVO toMonthlyReportVO(MonthlyReport report) { MonthlyReportVO vo = new MonthlyReportVO(); vo.setId(report.getId()); vo.setDriverId(report.getDriverId()); vo.setReportMonth(report.getReportMonth()); vo.setReportTitle(report.getReportTitle()); vo.setAvgSessionScore(report.getAvgSessionScore() == null ? null : report.getAvgSessionScore().toPlainString()); vo.setTotalViolations(report.getTotalViolations()); vo.setReportMarkdown(report.getReportMarkdown()); vo.setPdfUrl(report.getPdfUrl()); vo.setReadStatus(report.getReadStatus()); vo.setReadTime(report.getReadTime() == null ? null : format(report.getReadTime())); return vo; }
    private Map<String, Object> toTripHistory(DrivingSession session) {
        long minutes = session.getDurationSeconds() == null ? 0 : Math.max(1, session.getDurationSeconds() / 60L);
        long violations = violationRecordMapper.selectCount(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getSessionId, session.getId())
                .eq(ViolationRecord::getDeleted, 0));
        DriverProfile profile = session.getDriverId() == null ? null : driverProfileMapper.selectById(session.getDriverId());
        SysUser user = profile == null || profile.getUserId() == null ? null : sysUserMapper.selectById(profile.getUserId());
        String driverName = user == null ? "驾驶员" : user.getRealName();
        String plate = session.getVehicleId() == null ? "未绑定车辆" : getVehiclePlate(profile);
        double score = tripScore(session.getId());
        List<ViolationRecord> violationRecords = violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getSessionId, session.getId())
                .eq(ViolationRecord::getDeleted, 0)
                .orderByDesc(ViolationRecord::getStartTime)
                .last("limit 10"));

        List<Map<String, Object>> logs = violationRecords.stream().map(record -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", "log-" + record.getId());
            item.put("time", format(record.getStartTime()));
            item.put("type", record.getDangerLevel() != null && record.getDangerLevel() >= 3 ? "danger" : "warn");
            item.put("msg", historyLabel(record.getViolationType(), record.getViolationDesc()) + " · " + (record.getViolationDesc() == null ? "" : record.getViolationDesc()));
            return item;
        }).toList();

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", String.valueOf(session.getId()));
        map.put("driverId", session.getDriverId());
        map.put("driverName", driverName);
        map.put("driver", driverName);
        map.put("plate", plate);
        map.put("vehiclePlate", plate);
        map.put("startTime", format(session.getStartTime()));
        map.put("endTime", format(session.getEndTime()));
        map.put("status", "已结束");
        map.put("durationText", minutes >= 60 ? (minutes / 60) + "小时" + (minutes % 60) + "分钟" : minutes + "分钟");
        map.put("duration", minutes >= 60 ? (minutes / 60) + "小时" + (minutes % 60) + "分钟" : minutes + "分钟");
        map.put("score", score);
        map.put("avgScore", score);
        map.put("violations", violations);
        map.put("violationCount", violations);
        map.put("riskLevel", score >= 90 ? "safe" : score >= 75 ? "moderate" : "serious");
        map.put("roomId", session.getRoomId());
        map.put("playbackUrl", buildPlaybackUrl(session.getId()));
        map.put("videoUrl", buildPlaybackUrl(session.getId()));
        map.put("videoStartTime", format(session.getStartTime()));
        map.put("videoEndTime", format(session.getEndTime()));
        map.put("videoDurationSeconds", session.getDurationSeconds());
        map.put("clipStartOffsetSeconds", 0);
        map.put("clipEndOffsetSeconds", session.getDurationSeconds());
        map.put("clipDurationSeconds", session.getDurationSeconds());
        map.put("tripScore", score);
        map.put("logs", logs);
        return map;
    }
    private String buildTripSummary(String startTime, String endTime, long minutes, double score, long violations) {
        String durationText = minutes >= 60 ? (minutes / 60) + "小时" + (minutes % 60) + "分钟" : minutes + "分钟";
        return "该行程于 " + startTime + " 发车，" + (endTime == null || endTime.isBlank() ? "尚未结束" : endTime + " 结束")
                + "，持续 " + durationText + "，安全评分 " + Math.round(score) + " 分，"
                + (violations > 0 ? "共 " + violations + " 次违规。" : "未识别到违规记录。");
    }

    private Map<String, Object> toMonitorViolation(ViolationRecord record) {
        String eventCode = extractEventCode(record.getViolationDesc());
        return Map.of(
                "id", String.valueOf(record.getId()),
                "type", mapType(record.getViolationType(), eventCode),
                "level", mapLevel(record.getDangerLevel()),
                "voiceText", buildMonitorVoiceText(record.getViolationType(), eventCode, record.getDangerLevel(), record.getViolationDesc()),
                "time", format(record.getStartTime()),
                "durationSeconds", record.getDurationSeconds() == null ? 0 : record.getDurationSeconds(),
                "confidence", record.getConfidence() == null ? 90 : record.getConfidence().multiply(BigDecimal.valueOf(100)).intValue(),
                "violationType", record.getViolationType(),
                "description", buildReadableDescription(record.getViolationDesc()),
                "eventCode", eventCode == null ? "" : eventCode
        );
    }
    private String historyLabel(Integer type, String description) {
        String eventCode = extractEventCode(description);
        if (eventCode != null) {
            String detailType = mapType(type, eventCode);
            if (detailType != null && !detailType.isBlank()) {
                return detailType;
            }
        }
        if (description != null && !description.isBlank()) {
            String[] parts = description.split("\\|");
            if (parts.length >= 2 && !parts[1].isBlank()) {
                return parts[1].trim();
            }
        }
        return mapType(type);
    }
    private String buildReadableDescription(String description) {
        if (description == null || description.isBlank()) {
            return "";
        }
        String remark = extractDescriptionPart(description, 2);
        if (remark != null && !remark.isBlank()) {
            return remark;
        }
        String label = extractDescriptionPart(description, 1);
        if (label != null && !label.isBlank()) {
            return label;
        }
        return description;
    }
    private String extractDescriptionPart(String description, int index) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String[] parts = description.split("\\|");
        if (index < 0 || index >= parts.length) {
            return null;
        }
        String value = parts[index] == null ? null : parts[index].trim();
        return value == null || value.isBlank() ? null : value;
    }
    private String extractEventCode(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String[] parts = description.split("\\|");
        if (parts.length > 0 && !parts[0].isBlank()) {
            return parts[0].trim();
        }
        return null;
    }
    private String mapType(Integer type) { return switch (type == null ? 0 : type) { case 1 -> "疲劳驾驶"; case 2 -> "酒驾"; case 3 -> "情绪异常"; case 4 -> "分心驾驶"; default -> "异常驾驶"; }; }
    private String mapType(Integer type, String eventCode) {
        if (eventCode == null || eventCode.isBlank()) {
            return mapType(type);
        }
        return switch (eventCode) {
            case "head_pose_sustained", "nodding", "eyes_closed", "perclos_high", "blink_frequent", "yawn_frequent" -> "疲劳驾驶";
            case "smoking", "phone_use", "drinking", "eating", "alcohol_drinking" -> "分心驾驶";
            case "angry_emotion", "negative_emotion", "excited_emotion" -> "情绪异常";
            default -> mapType(type);
        };
    }
    private String buildMonitorVoiceText(Integer violationType, String eventCode, Integer dangerLevel, String description) {
        String severity = dangerLevel != null && dangerLevel >= 3 ? "severe" : "mild";
        if (eventCode != null && !eventCode.isBlank()) {
            return switch (eventCode) {
                case "head_pose_sustained" -> "severe".equals(severity) ? "警告，您长时间头部姿态严重异常，请立即停车休息" : "警告，您长时间头部姿态异常，存在疲劳驾驶风险，请注意休息";
                case "nodding" -> "severe".equals(severity) ? "警告，您频繁点头瞌睡，处于疲劳状态，请立即停车" : "警告，您出现点头瞌睡迹象，请保持清醒";
                case "eyes_closed" -> "severe".equals(severity) ? "警告，您闭眼时间过长，处于严重疲劳状态，请立即停车休息" : "警告，您闭眼时间偏长，存在疲劳驾驶风险，请保持清醒";
                case "perclos_high" -> "severe".equals(severity) ? "警告，您闭眼比例严重超标，请立即停车休息" : "警告，您闭眼比例偏高，存在疲劳驾驶风险，请注意休息";
                case "blink_frequent" -> "severe".equals(severity) ? "警告，您频繁眨眼，处于疲劳状态，请立即停车休息" : "警告，您眨眼频率异常，存在疲劳驾驶风险，请保持清醒";
                case "yawn_frequent" -> "severe".equals(severity) ? "警告，您频繁打哈欠，处于严重疲劳状态，请就近停车休息" : "警告，您频繁打哈欠，存在疲劳驾驶风险，请注意提神";
                case "smoking" -> "severe".equals(severity) ? "警告，您开车抽烟，严重影响行车安全，请立即停止" : "警告，监测到您正在抽烟，请勿分心驾驶";
                case "phone_use" -> "severe".equals(severity) ? "警告，您开车使用手机，严重影响行车安全，请立即放下手机" : "警告，监测到您正在使用手机，请勿分心驾驶";
                case "drinking" -> "severe".equals(severity) ? "警告，您开车喝水，影响行车安全，请立即停止" : "警告，监测到您正在喝水，请勿分心驾驶";
                case "eating" -> "severe".equals(severity) ? "警告，您开车进食，影响行车安全，请立即停止" : "警告，监测到您正在进食，请勿分心驾驶";
                case "alcohol_drinking" -> "警告，疑似酒驾，属于严重违法行为，请立即靠边停车";
                case "angry_emotion" -> "severe".equals(severity) ? "警告，您情绪愤怒，存在路怒风险，请冷静，不要开斗气车" : "警告，监测到您情绪有些激动，请深呼吸，保持平稳心态";
                case "excited_emotion" -> "severe".equals(severity) ? "警告，您情绪过度兴奋，容易超速行驶，请减速慢行" : "警告，监测到您情绪较为兴奋，请稳定情绪，注意控制车速";
                case "negative_emotion" -> "severe".equals(severity) ? "警告，您情绪异常低落，注意力可能不集中，请停车调整心态" : "警告，监测到您情绪有些低落，请保持心情平稳，安全驾驶";
                default -> description == null || description.isBlank() ? mapType(violationType) : description;
            };
        }
        return description == null || description.isBlank() ? mapType(violationType) : description;
    }
    private String mapLevel(Integer level) { if (level == null || level <= 1) return "低风险"; if (level == 2) return "中风险"; return "高风险"; }
    private boolean matchTrip(Map<String, Object> item, String date, String risk) { boolean matchDate = date == null || date.isBlank() || String.valueOf(item.get("startTime")).startsWith(date); long count = Long.parseLong(String.valueOf(item.get("violations"))); boolean matchRisk = risk == null || risk.isBlank() || "all".equals(risk) || ("safe".equals(risk) ? count == 0 : count > 0); return matchDate && matchRisk; }
    private String format(LocalDateTime time) { return time == null ? "" : time.format(FMT); }

}
