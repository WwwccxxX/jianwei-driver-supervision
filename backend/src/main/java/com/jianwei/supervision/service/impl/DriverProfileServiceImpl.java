package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.common.TripSafetyScoreCalculator;
import com.jianwei.supervision.dto.driver.DriverQueryRequest;
import com.jianwei.supervision.dto.driver.DriverSaveRequest;
import com.jianwei.supervision.entity.*;
import com.jianwei.supervision.mapper.*;
import com.jianwei.supervision.service.DriverProfileService;
import com.jianwei.supervision.vo.driver.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DriverProfileServiceImpl implements DriverProfileService {
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int WINDOW_DAYS = 30;
    private static final int RECENT_REPEAT_HOURS = 24;
    private static final double RECOVERY_BONUS_PER_SAFE_HOUR = 3.6;
    private static final double RECOVERY_BONUS_CAP = 12.0;
    private static final double RECOVERY_TRIGGER_HOURS = 0.25;
    private static final double POSITIVE_SESSION_THRESHOLD = 90.0;
    private static final double SAFE_DRIVE_PER_HOUR_BONUS = 0.8;
    private static final double SESSION_BONUS_CAP = 6.0;
    private static final double HIGH_SCORE_SESSION_BONUS = 1.5;
    private static final double ONLINE_STABILITY_BONUS = 0.8;
    private static final double LAMBDA = 0.08;
    private static final double MU = 0.22;
    private static final Map<Integer, Integer> BASE_DURATION_SECONDS = Map.of(1, 30, 2, 5, 3, 10, 4, 8);
    private static final Map<Integer, Double> BASE_PENALTY = Map.of(1, 10.0, 2, 10.0, 3, 5.0, 4, 5.0);
    private final DriverProfileMapper driverProfileMapper;
    private final SysUserMapper sysUserMapper;
    private final DriverVehicleBindMapper bindMapper;
    private final VehicleInfoMapper vehicleInfoMapper;
    private final ViolationRecordMapper violationRecordMapper;
    private final DrivingSessionMapper drivingSessionMapper;
    private final DriverDocumentMapper driverDocumentMapper;
    private final DriverSafetyProfileMapper safetyProfileMapper;
    private final MonthlyReportMapper monthlyReportMapper;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public DriverProfileServiceImpl(DriverProfileMapper driverProfileMapper, SysUserMapper sysUserMapper,
                                    DriverVehicleBindMapper bindMapper, VehicleInfoMapper vehicleInfoMapper,
                                    ViolationRecordMapper violationRecordMapper,
                                    DrivingSessionMapper drivingSessionMapper,
                                    DriverDocumentMapper driverDocumentMapper, DriverSafetyProfileMapper safetyProfileMapper,
                                    MonthlyReportMapper monthlyReportMapper, PasswordEncoder passwordEncoder,
                                    ObjectMapper objectMapper) {
        this.driverProfileMapper = driverProfileMapper; this.sysUserMapper = sysUserMapper; this.bindMapper = bindMapper;
        this.vehicleInfoMapper = vehicleInfoMapper;
        this.violationRecordMapper = violationRecordMapper; this.drivingSessionMapper = drivingSessionMapper; this.driverDocumentMapper = driverDocumentMapper;
        this.safetyProfileMapper = safetyProfileMapper; this.monthlyReportMapper = monthlyReportMapper;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
    }

    @Override
    public PageResponse<DriverProfileVO> page(DriverQueryRequest req, Long operatorId) {
        SysUser operator = requireAdminOperator(operatorId);
        LambdaQueryWrapper<DriverProfile> wrapper = new LambdaQueryWrapper<DriverProfile>()
                .eq(DriverProfile::getDeleted, 0)
                .eq(isAdmin(operator), DriverProfile::getCreatedBy, operator.getId())
                .eq(req.getLicenseType() != null && !req.getLicenseType().isBlank(), DriverProfile::getLicenseType, req.getLicenseType())
                .orderByDesc(DriverProfile::getId);
        Page<DriverProfile> p = driverProfileMapper.selectPage(new Page<>(req.getPage(), req.getPageSize()), wrapper);
        List<DriverProfileVO> list = p.getRecords().stream().map(this::toVO).filter(v -> match(v, req)).toList();
        return new PageResponse<>(list, p.getTotal(), req.getPage(), req.getPageSize());
    }

    @Override
    public DriverProfileVO detail(Long id, Long operatorId) {
        DriverProfileVO vo = toVO(get(id, operatorId));
        List<Long> sessionIds = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                        .eq(DrivingSession::getDriverId, id)
                        .eq(DrivingSession::getDeleted, 0)
                        .orderByDesc(DrivingSession::getStartTime)
                        .last("limit 20"))
                .stream()
                .map(DrivingSession::getId)
                .toList();
        vo.setViolations(sessionIds.isEmpty() ? List.of() : violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                        .in(ViolationRecord::getSessionId, sessionIds)
                        .eq(ViolationRecord::getDeleted, 0)
                        .orderByDesc(ViolationRecord::getStartTime)
                        .last("limit 20"))
                .stream()
                .map(this::toViolationVO)
                .toList());
        vo.setDocs(documents(id, operatorId));
        vo.setMonthlyReports(monthlyReports(id, operatorId));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(DriverSaveRequest req, Long operatorId) {
        SysUser operator = requireAdminOperator(operatorId);
        SysUser user = new SysUser();
        user.setUsername(req.getEmployeeId().toLowerCase()); 
        if (req.getPassword() == null || req.getPassword().isBlank()) throw new IllegalArgumentException("请为驾驶员设置初始密码");
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setRole(3); user.setRealName(req.getName()); user.setEmail(req.getEmail()); user.setPhone(req.getPhone()); user.setAvatarUrl(req.getAvatarUrl()); user.setStatus(1); user.setIsOnline(0); user.setDeleted(0);
        sysUserMapper.insert(user);
        DriverProfile d = new DriverProfile(); fill(d, req); d.setUserId(user.getId()); d.setCreatedBy(operator.getId()); d.setDeleted(0);
        driverProfileMapper.insert(d); initDocs(d.getId()); initProfile(d.getId()); return d.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DriverSaveRequest req, Long operatorId) {
        DriverProfile d = get(id, operatorId); fill(d, req); driverProfileMapper.updateById(d);
        SysUser u = sysUserMapper.selectById(d.getUserId()); if (u != null) { u.setRealName(req.getName()); u.setEmail(req.getEmail()); u.setPhone(req.getPhone()); u.setAvatarUrl(req.getAvatarUrl()); sysUserMapper.updateById(u); }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Boolean enabled, Long operatorId) {
        DriverProfile d = get(id, operatorId);
        SysUser u = sysUserMapper.selectById(d.getUserId());
        if (u == null || Integer.valueOf(1).equals(u.getDeleted())) throw new IllegalArgumentException("驾驶员账号不存在");
        u.setStatus(Boolean.TRUE.equals(enabled) ? 1 : 0);
        sysUserMapper.updateById(u);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long operatorId) {
        DriverProfile d = get(id, operatorId); d.setDeleted(1); driverProfileMapper.updateById(d);
        SysUser u = sysUserMapper.selectById(d.getUserId()); if (u != null) { u.setDeleted(1); sysUserMapper.updateById(u); }
    }

    @Override
    public List<DriverDocumentVO> documents(Long id, Long operatorId) {
        get(id, operatorId);
        return driverDocumentMapper.selectList(new LambdaQueryWrapper<DriverDocument>().eq(DriverDocument::getDriverId, id).eq(DriverDocument::getDeleted, 0).orderByAsc(DriverDocument::getId))
                .stream().map(d -> new DriverDocumentVO(d.getDocName(), Integer.valueOf(1).equals(d.getUploadStatus()), d.getFileUrl())).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> safetyProfile(Long id, Long operatorId) {
        get(id, operatorId);
        DriverSafetyProfile profile = ensureSafetyProfile(id);
        SafetyScoreSnapshot snapshot = calculateSafetyScore(id);
        profile.setProfileStatus(1);
        profile.setProfileScore(BigDecimal.valueOf(snapshot.score()).setScale(2, RoundingMode.HALF_UP));
        profile.setRiskTagsJson(toJson(snapshot.riskTags()));
        profile.setTrendJson(toJson(snapshot.scoreTrend()));
        profile.setSummary(snapshot.summary());
        profile.setLastCalculatedTime(LocalDateTime.now());
        safetyProfileMapper.updateById(profile);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "ready");
        result.put("score", snapshot.score());
        result.put("scoreGrade", snapshot.grade());
        result.put("windowDays", WINDOW_DAYS);
        result.put("summary", snapshot.summary());
        result.put("riskTags", snapshot.riskTags());
        result.put("scoreTrend", snapshot.scoreTrend());
        result.put("penaltyBreakdown", snapshot.penalties());
        result.put("bonusBreakdown", snapshot.bonuses());
        result.put("statistics", snapshot.statistics());
        result.put("model", snapshot.modelMeta());
        result.put("lastCalculatedTime", fmt(profile.getLastCalculatedTime()));
        return result;
    }

    @Override
    public List<String> monthlyReports(Long id, Long operatorId) {
        get(id, operatorId);
        return monthlyReportMapper.selectList(new LambdaQueryWrapper<MonthlyReport>().eq(MonthlyReport::getDriverId, id).eq(MonthlyReport::getDeleted, 0).orderByDesc(MonthlyReport::getReportMonth))
                .stream().map(MonthlyReport::getReportMonth).toList();
    }

    private SafetyScoreSnapshot calculateSafetyScore(Long driverId) {
        List<DrivingSession> sessions = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getDriverId, driverId)
                .eq(DrivingSession::getDeleted, 0)
                .orderByDesc(DrivingSession::getStartTime)
                .last("limit 1"));
        DrivingSession latestSession = sessions.isEmpty() ? null : sessions.get(0);
        List<ViolationRecord> violations = latestSession == null ? List.of() : violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getSessionId, latestSession.getId())
                .eq(ViolationRecord::getDeleted, 0)
                .orderByAsc(ViolationRecord::getStartTime));

        double finalScore = TripSafetyScoreCalculator.calculateScore(violations);
        Map<String, Object> breakdown = TripSafetyScoreCalculator.buildBreakdown(violations);
        List<String> riskTags = new ArrayList<>();
        if (violations.isEmpty()) {
            riskTags.add("本次行程零违规");
        } else {
            boolean hasFatigue = violations.stream().anyMatch(v -> Integer.valueOf(1).equals(v.getViolationType()));
            boolean hasEmotion = violations.stream().anyMatch(v -> Integer.valueOf(3).equals(v.getViolationType()));
            boolean hasDistraction = violations.stream().anyMatch(v -> Integer.valueOf(4).equals(v.getViolationType()));
            if (hasFatigue) riskTags.add("疲劳驾驶风险");
            if (hasEmotion) riskTags.add("情绪异常风险");
            if (hasDistraction) riskTags.add("分心驾驶风险");
            if (violations.stream().anyMatch(this::isSevere)) riskTags.add("高严重性违规");
        }

        List<Map<String, Object>> penalties = violations.stream().map(violation -> Map.of(
                "violationId", violation.getId(),
                "type", violationTypeLabel(violation.getViolationType(), null),
                "startTime", fmt(violation.getStartTime()),
                "durationSeconds", violation.getDurationSeconds() == null ? 0 : violation.getDurationSeconds(),
                "severity", risk(violation.getDangerLevel()),
                "penalty", breakdown.get("totalPenalty"),
                "description", violation.getViolationDesc() == null ? "" : violation.getViolationDesc()
        )).toList();

        return new SafetyScoreSnapshot(finalScore, scoreGrade(finalScore), buildSummary(finalScore, violations.size(), 0), riskTags, List.of(Map.of(
                "sessionId", latestSession == null ? null : latestSession.getId(),
                "score", finalScore,
                "violationCount", violations.size()
        )), penalties, List.of(), breakdown, Map.of(
                "formula", "score = clamp(100 - Σ(categoryPenalty × severityFactor), 0, 100)",
                "scope", "single_trip",
                "factors", List.of("违规大类", "违规严重性")
        ));
    }

    private BonusResult calculateBonus(List<ViolationRecord> violations, double totalPenalty) {
        if (totalPenalty <= 0) {
            return new BonusResult(0D, List.of(), 0D);
        }
        LocalDateTime latestViolationTime = violations.stream().map(ViolationRecord::getStartTime).filter(Objects::nonNull).max(LocalDateTime::compareTo).orElse(null);
        if (latestViolationTime == null) {
            return new BonusResult(0D, List.of(), 0D);
        }
        double safeHours = Math.max(0D, ChronoUnit.MINUTES.between(latestViolationTime, LocalDateTime.now()) / 60D);
        if (safeHours < RECOVERY_TRIGGER_HOURS) {
            return new BonusResult(0D, List.of(), safeHours);
        }
        double maxRecoverable = Math.max(0D, 100D - Math.max(0D, 100D - totalPenalty));
        double bonus = Math.min(RECOVERY_BONUS_CAP, safeHours * RECOVERY_BONUS_PER_SAFE_HOUR);
        bonus = round2(Math.min(bonus, maxRecoverable));
        if (bonus <= 0) {
            return new BonusResult(0D, List.of(), safeHours);
        }
        return new BonusResult(bonus, List.of(Map.of(
                "type", "安全恢复",
                "bonus", bonus,
                "safeHours", round2(safeHours),
                "reason", "距离最近一次违规已持续安全驾驶/无违规达到" + round2(safeHours) + "小时"
        )), safeHours);
    }

    private List<Map<String, Object>> buildTrend(List<DrivingSession> sessions, List<ViolationRecord> violations, LocalDateTime now) {
        Map<YearMonth, List<ViolationRecord>> violationByMonth = violations.stream().collect(Collectors.groupingBy(v -> YearMonth.from(v.getStartTime())));
        Map<YearMonth, List<DrivingSession>> sessionByMonth = sessions.stream().collect(Collectors.groupingBy(s -> YearMonth.from(s.getStartTime())));
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 2; i >= 0; i--) {
            YearMonth month = YearMonth.from(now.minusMonths(i));
            List<ViolationRecord> monthViolations = violationByMonth.getOrDefault(month, List.of());
            List<DrivingSession> monthSessions = sessionByMonth.getOrDefault(month, List.of());
            double monthPenalty = monthViolations.stream().mapToDouble(v -> BASE_PENALTY.getOrDefault(v.getViolationType(), dangerToPenalty(v.getDangerLevel()))).sum();
            double monthBonus = monthSessions.stream().mapToDouble(this::estimateTrendSessionBonus).sum();
            double score = round2(clamp(100 - monthPenalty + monthBonus, 0, 100));
            trend.add(Map.of("month", month.toString(), "score", score, "violationCount", monthViolations.size(), "bonus", round2(monthBonus), "sessionCount", monthSessions.size()));
        }
        return trend;
    }

    private Map<String, Object> buildStatistics(List<DrivingSession> sessions, List<ViolationRecord> violations, double totalPenalty, double totalBonus, Map<Integer, Long> typeCounts, double safeHours) {
        Map<String, Object> typeStats = new LinkedHashMap<>();
        typeCounts.forEach((type, count) -> typeStats.put(violationTypeLabel(type, null), count));
        return Map.of("violationCount", violations.size(), "sessionCount", sessions.size(), "safeHoursSinceLastViolation", round2(safeHours), "totalPenalty", round2(totalPenalty), "totalBonus", round2(totalBonus), "typeCount", typeStats);
    }

    private Map<String, Object> buildModelMeta() {
        return Map.of("formula", "S = clamp(100 - Σ[α(ti)·β(di)·γ(mi)·δ(ki)] + Rrecover, 0, 100)", "windowDays", WINDOW_DAYS, "repeatWindowHours", RECENT_REPEAT_HOURS, "lambda", LAMBDA, "mu", MU, "recoveryTriggerHours", RECOVERY_TRIGGER_HOURS, "recoveryBonusPerSafeHour", RECOVERY_BONUS_PER_SAFE_HOUR, "recoveryBonusCap", RECOVERY_BONUS_CAP, "basePenalty", Map.of("疲劳驾驶", 10, "酒驾", 10, "危险情绪", 5, "分心驾驶", 5), "bonusItems", List.of("距最近一次违规后的安全恢复分"));
    }

    private String buildSummary(double score, int violationCount, double safeHours) {
        if (violationCount == 0) return "近30天未发现违规行为，当前安全分保持满分，无需再叠加恢复分。";
        if (safeHours >= RECOVERY_TRIGGER_HOURS && score >= 85) return "距离最近一次违规已持续较长时间未再发生违规，系统已对低于100分的部分进行恢复加分，整体风险可控。";
        if (score >= 70) return "近30天存在累计罚分，当前恢复时长仍不足或恢复分有限，建议继续保持无违规驾驶。";
        return "近30天高风险行为累计较多，当前虽有恢复分但仍不足以覆盖历史罚分，建议立即开展复训与重点监管。";
    }

    private double emotionFactor(ViolationRecord violation) {
        if (violation.getViolationType() != null && violation.getViolationType() == 3) return isNegativeEmotion(violation.getViolationDesc()) ? 1.5D : 1.15D;
        return isNegativeEmotion(violation.getViolationDesc()) ? 1.2D : 1D;
    }

    private boolean isNegativeEmotion(String text) {
        if (text == null || text.isBlank()) return false;
        return text.contains("angry") || text.contains("sad") || text.contains("fear") || text.contains("disgust") || text.contains("愤怒") || text.contains("悲伤") || text.contains("恐惧") || text.contains("负面");
    }

    private boolean sessionHasViolation(Long sessionId, List<ViolationRecord> violations) { return violations.stream().anyMatch(v -> Objects.equals(v.getSessionId(), sessionId)); }
    private double estimateTrendSessionBonus(DrivingSession session) {
        double bonus = 0D;
        int durationSeconds = session.getDurationSeconds() == null ? 0 : session.getDurationSeconds();
        if (durationSeconds > 0) bonus += Math.min(SESSION_BONUS_CAP, (durationSeconds / 3600D) * SAFE_DRIVE_PER_HOUR_BONUS);
        if (session.getSessionScore() != null && session.getSessionScore().doubleValue() >= POSITIVE_SESSION_THRESHOLD) bonus += HIGH_SCORE_SESSION_BONUS;
        if (Integer.valueOf(1).equals(session.getStreamOnlineStatus()) && durationSeconds >= 1800) bonus += ONLINE_STABILITY_BONUS;
        return round2(bonus);
    }
    private boolean isSevere(ViolationRecord violation) { return violation.getDangerLevel() != null && violation.getDangerLevel() >= 3 || violation.getViolationType() != null && violation.getViolationType() == 2; }
    private double dangerToPenalty(Integer dangerLevel) { if (dangerLevel == null) return 2D; return switch (dangerLevel) { case 3 -> 10D; case 2 -> 5D; case 1 -> 2D; default -> 2D; }; }
    private String scoreGrade(double score) { if (score >= 90) return "优秀"; if (score >= 80) return "良好"; if (score >= 70) return "关注"; return "预警"; }
    private double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }
    private double round2(double value) { return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue(); }
    private DriverSafetyProfile ensureSafetyProfile(Long driverId) { DriverSafetyProfile profile = safetyProfileMapper.selectOne(new LambdaQueryWrapper<DriverSafetyProfile>().eq(DriverSafetyProfile::getDriverId, driverId).eq(DriverSafetyProfile::getDeleted, 0).last("limit 1")); if (profile != null) return profile; DriverSafetyProfile created = new DriverSafetyProfile(); created.setDriverId(driverId); created.setProfileStatus(0); created.setDeleted(0); safetyProfileMapper.insert(created); return created; }

    private DriverProfile get(Long id, Long operatorId) {
        DriverProfile d = driverProfileMapper.selectById(id);
        if (d == null || Integer.valueOf(1).equals(d.getDeleted())) throw new IllegalArgumentException("驾驶员不存在");
        SysUser operator = requireAdminOperator(operatorId);
        if (isAdmin(operator) && !Objects.equals(d.getCreatedBy(), operator.getId())) {
            throw new IllegalArgumentException("无权查看该驾驶员档案");
        }
        return d;
    }

    private DriverProfileVO toVO(DriverProfile d) {
        SysUser u = sysUserMapper.selectById(d.getUserId());
        DriverProfileVO vo = new DriverProfileVO();
        boolean online = u != null && Integer.valueOf(1).equals(u.getIsOnline());
        boolean enabled = u != null && Integer.valueOf(1).equals(u.getStatus()) && !Integer.valueOf(1).equals(u.getDeleted());
        vo.setId(d.getId()); vo.setName(u == null ? "" : u.getRealName()); vo.setEmployeeId(d.getEmployeeId()); vo.setAvatar(u == null ? null : u.getAvatarUrl()); vo.setPhone(u == null ? null : u.getPhone()); vo.setEmail(u == null ? null : u.getEmail());
        vo.setEntryDate(fmt(d.getHireDate())); vo.setIsOnline(online); vo.setEnabled(enabled);
        vo.setVehiclePlate(plate(d.getId())); vo.setTags(tags(d.getId(), online)); vo.setPassword(""); vo.setLicenseType(d.getLicenseType()); vo.setLastLogin(u == null ? null : fmt(u.getLastLoginTime())); vo.setTotalTrips(totalTrips(d.getId())); vo.setTotalViolations(totalViolations(d.getId()));
        vo.setGender(gender(d.getGender())); vo.setAge(d.getBirthDate() == null ? null : Period.between(d.getBirthDate(), LocalDate.now()).getYears()); vo.setAddress(d.getAddress()); vo.setSafetyProfileStatus(profileStatus(d.getId()));
        vo.setViolations(new ArrayList<>()); vo.setDocs(new ArrayList<>()); vo.setMonthlyReports(new ArrayList<>()); return vo;
    }

    private DriverViolationVO toViolationVO(ViolationRecord record) {
        return new DriverViolationVO("VIO_" + record.getId(), fmt(record.getStartTime()), violationTypeLabel(record.getViolationType(), record.getViolationDesc()), risk(record.getDangerLevel()));
    }

    private void fill(DriverProfile d, DriverSaveRequest r) {
        if (d.getCreatedBy() == null) {
            d.setCreatedBy(r.getCreatedBy());
        }
        d.setEmployeeId(r.getEmployeeId()); d.setIdCardNo(r.getIdCardNo()); d.setLicenseNo(r.getLicenseNo()); d.setLicenseType(r.getLicenseType()); d.setGender(r.getGender()); d.setBirthDate(parse(r.getBirthDate()));
        d.setAddress(r.getAddress()); d.setHireDate(parse(r.getHireDate())); d.setPhotoUrl(r.getPhotoUrl());
    }

    private void initDocs(Long id) {
        List<String[]> defs = List.of(new String[]{"id_card_front","身份证正面"}, new String[]{"id_card_back","身份证反面"}, new String[]{"license_main","驾驶员正页"}, new String[]{"license_sub","驾驶员副页"}, new String[]{"health_cert","健康证明"}, new String[]{"contract","岗位合约"});
        for (String[] def : defs) { DriverDocument d = new DriverDocument(); d.setDriverId(id); d.setDocType(def[0]); d.setDocName(def[1]); d.setUploadStatus(0); d.setDeleted(0); driverDocumentMapper.insert(d); }
    }

    private void initProfile(Long id) { DriverSafetyProfile p = new DriverSafetyProfile(); p.setDriverId(id); p.setProfileStatus(0); p.setDeleted(0); safetyProfileMapper.insert(p); }
    private SysUser requireOperator(Long operatorId) { SysUser operator = sysUserMapper.selectById(operatorId); if (operator == null || Integer.valueOf(1).equals(operator.getDeleted())) throw new IllegalArgumentException("当前用户不存在"); return operator; }
    private SysUser requireAdminOperator(Long operatorId) { SysUser operator = requireOperator(operatorId); if (!Integer.valueOf(1).equals(operator.getRole()) && !Integer.valueOf(2).equals(operator.getRole())) throw new IllegalStateException("仅管理员可操作驾驶员档案"); return operator; }
    private boolean isAdmin(SysUser operator) { return Integer.valueOf(2).equals(operator.getRole()); }
    private boolean match(DriverProfileVO v, DriverQueryRequest r) { if (r.getKeyword() == null || r.getKeyword().isBlank()) return true; String k = r.getKeyword().toLowerCase(); return hit(v.getName(), k) || hit(v.getEmployeeId(), k) || hit(v.getVehiclePlate(), k) || hit(v.getPhone(), k); }
    private boolean hit(String s, String k) { return s != null && s.toLowerCase().contains(k); }
    private String plate(Long id) { DriverVehicleBind b = bindMapper.selectOne(new LambdaQueryWrapper<DriverVehicleBind>().eq(DriverVehicleBind::getDriverId, id).eq(DriverVehicleBind::getDeleted, 0).eq(DriverVehicleBind::getIsCurrent, 1).last("limit 1")); if (b == null) return ""; VehicleInfo v = vehicleInfoMapper.selectById(b.getVehicleId()); return v == null ? "" : v.getPlateNo(); }
    private List<String> tags(Long driverId, boolean online) { List<String> t = new ArrayList<>(); if (totalViolations(driverId) == 0) t.add("文明驾驶员"); if (online) t.add("在线监控"); if (t.isEmpty()) t.add("在档驾驶员"); return t; }
    private int totalTrips(Long driverId) { return Math.toIntExact(drivingSessionMapper.selectCount(new LambdaQueryWrapper<DrivingSession>().eq(DrivingSession::getDriverId, driverId).eq(DrivingSession::getDeleted, 0))); }
    private int totalViolations(Long driverId) {
        List<Long> sessionIds = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                        .eq(DrivingSession::getDriverId, driverId)
                        .eq(DrivingSession::getDeleted, 0))
                .stream()
                .map(DrivingSession::getId)
                .toList();
        if (sessionIds.isEmpty()) {
            return 0;
        }
        return Math.toIntExact(violationRecordMapper.selectCount(new LambdaQueryWrapper<ViolationRecord>()
                .in(ViolationRecord::getSessionId, sessionIds)
                .eq(ViolationRecord::getDeleted, 0)));
    }
    private String profileStatus(Long id) { DriverSafetyProfile p = safetyProfileMapper.selectOne(new LambdaQueryWrapper<DriverSafetyProfile>().eq(DriverSafetyProfile::getDriverId, id).eq(DriverSafetyProfile::getDeleted, 0).last("limit 1")); return p != null && Integer.valueOf(1).equals(p.getProfileStatus()) ? "ready" : "processing"; }
    private String gender(Integer g) { if (Integer.valueOf(1).equals(g)) return "男"; if (Integer.valueOf(2).equals(g)) return "女"; return "未知"; }
    private String risk(Integer d) { if (d == null) return "低风险"; if (d >= 3) return "高风险"; return d == 2 ? "中风险" : "低风险"; }
    private String violationTypeLabel(Integer type, String desc) { String base = switch (type == null ? 0 : type) { case 1 -> "疲劳驾驶"; case 3 -> "情绪异常"; case 4 -> "分心驾驶"; default -> "未知违规"; }; return desc == null || desc.isBlank() ? base : base + " · " + desc; }
    private String fmt(LocalDate d) { return d == null ? null : DF.format(d); }
    private String fmt(LocalDateTime d) { return d == null ? null : DTF.format(d); }
    private LocalDate parse(String s) { return s == null || s.isBlank() ? null : LocalDate.parse(s, DF); }
    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("安全画像序列化失败", e);
        }
    }

    private record SafetyScoreSnapshot(double score, String grade, String summary, List<String> riskTags,
                                       List<Map<String, Object>> scoreTrend, List<Map<String, Object>> penalties,
                                       List<Map<String, Object>> bonuses, Map<String, Object> statistics,
                                       Map<String, Object> modelMeta) {}

    private record BonusResult(double totalBonus, List<Map<String, Object>> details, double safeHours) {}
}
