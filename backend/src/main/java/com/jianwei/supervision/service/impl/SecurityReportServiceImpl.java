package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianwei.supervision.config.GlmProperties;
import com.jianwei.supervision.dto.report.FleetReportGenerateRequest;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.FleetReport;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import com.jianwei.supervision.mapper.FleetReportMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import com.jianwei.supervision.service.SecurityReportService;
import com.jianwei.supervision.vo.report.FleetReportVO;
import com.jianwei.supervision.vo.report.SecurityReportOverviewVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SecurityReportServiceImpl implements SecurityReportService {
    private static final Logger log = LoggerFactory.getLogger(SecurityReportServiceImpl.class);
    private static final String DEFAULT_MODEL = "GLM-4.7-Flash";
    private static final String SYSTEM_PROMPT = "你是一名道路运输车队安全分析专家。请根据提供的统计范围内车队驾驶数据，撰写一份完整、权威、具备深度的车队安全分析研报。报告必须使用 Markdown 格式，且必须包含以下固定章节（请使用 # 和 ## 标题）：\n\n# 车队安全审计报告\n\n## 一、整体安全概览\n（概括当前统计范围内的总体评分、风险等级、覆盖驾驶员规模与总体态势）\n\n## 二、运行行为分析\n（分析会话规模、活跃时段、评分分布、风险集中时段与运行特征）\n\n## 三、风险监测与违规研判\n（分析车队内主要违规类型、危险等级分布及潜在事故后果）\n\n## 四、关键亮点与积极表现\n（总结车队层面的良好表现、稳定趋势与可复制经验）\n\n## 五、针对性整改与管理建议\n（给出车队管理、排班优化、培训干预、预警机制方面的具体建议）\n\n## 六、下一阶段关注重点\n（根据统计范围和风险趋势，给出后续重点关注方向）\n\n请直接输出 Markdown，不要包含 JSON 代码块。";

    private final DriverProfileMapper driverProfileMapper;
    private final DrivingSessionMapper drivingSessionMapper;
    private final SysUserMapper sysUserMapper;
    private final ViolationRecordMapper violationRecordMapper;
    private final FleetReportMapper fleetReportMapper;
    private final GlmProperties glmProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    public SecurityReportServiceImpl(DriverProfileMapper driverProfileMapper,
                                     DrivingSessionMapper drivingSessionMapper,
                                     SysUserMapper sysUserMapper,
                                     ViolationRecordMapper violationRecordMapper,
                                     FleetReportMapper fleetReportMapper,
                                     GlmProperties glmProperties,
                                     ObjectMapper objectMapper) {
        this.driverProfileMapper = driverProfileMapper;
        this.drivingSessionMapper = drivingSessionMapper;
        this.sysUserMapper = sysUserMapper;
        this.violationRecordMapper = violationRecordMapper;
        this.fleetReportMapper = fleetReportMapper;
        this.glmProperties = glmProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public SecurityReportOverviewVO overview(Long userId) {
        SecurityReportOverviewVO vo = new SecurityReportOverviewVO();
        List<ViolationRecord> records = violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>().eq(ViolationRecord::getDeleted, 0).orderByDesc(ViolationRecord::getStartTime));
        vo.setPublished(records.size());
        vo.setUnread(Math.min(12, records.size()));
        vo.setUnreadDrivers(records.stream().limit(10).map(record -> {
            DrivingSession session = record.getSessionId() == null ? null : drivingSessionMapper.selectById(record.getSessionId());
            DriverProfile profile = session == null ? null : driverProfileMapper.selectById(session.getDriverId());
            SysUser user = profile == null ? null : sysUserMapper.selectById(profile.getUserId());
            SecurityReportOverviewVO.DriverRiskItemVO item = new SecurityReportOverviewVO.DriverRiskItemVO();
            item.setId("DC-" + (8200 + record.getId()));
            item.setName(user == null ? "未知驾驶员" : user.getRealName());
            item.setTime(record.getStartTime() == null ? "-" : record.getStartTime().toLocalTime().toString());
            item.setRisk(record.getViolationDesc() == null ? "风险波动" : record.getViolationDesc());
            item.setAvatar(user == null ? "" : user.getAvatarUrl());
            return item;
        }).toList());
        return vo;
    }

    @Override
    public FleetReportVO latestFleetReport(Long userId, String rangeType) {
        FleetReport report = latestReportEntity(userId, rangeType);
        log.info("[FleetReport] latest request userId={}, rangeType={}, found={}, reportId={}, title={}, markdownLength={}",
                userId,
                rangeType,
                report != null,
                report == null ? null : report.getId(),
                report == null ? null : report.getReportTitle(),
                report == null || report.getReportMarkdown() == null ? 0 : report.getReportMarkdown().length());
        return report == null ? null : toVO(report);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FleetReportVO regenerateFleetReport(Long userId, FleetReportGenerateRequest request) {
        if (userId == null) throw new IllegalArgumentException("当前用户未登录");
        String modelName = StringUtils.hasText(request == null ? null : request.getModelName()) ? request.getModelName().trim() : DEFAULT_MODEL;
        String rangeType = StringUtils.hasText(request == null ? null : request.getRangeType()) ? request.getRangeType().trim() : "month";
        log.info("[FleetReport] regenerate start userId={}, rangeType={}, modelName={}", userId, rangeType, modelName);
        Map<String, Object> snapshot = buildSnapshot(userId, modelName, rangeType);
        log.info("[FleetReport] snapshot built userId={}, rangeType={}, totalDrivers={}, totalSessions={}, totalViolations={}, averageScore={}",
                userId, rangeType, snapshot.get("totalDrivers"), snapshot.get("totalSessions"), snapshot.get("totalViolations"), snapshot.get("averageScore"));
        Map<String, Object> result = callGlm(snapshot, userId, modelName, rangeType);
        FleetReport report = saveReport(userId, modelName, rangeType, snapshot, result);
        log.info("[FleetReport] regenerate saved userId={}, rangeType={}, reportId={}, title={}, markdownLength={}",
                userId, rangeType, report.getId(), report.getReportTitle(), report.getReportMarkdown() == null ? 0 : report.getReportMarkdown().length());
        return toVO(report);
    }

    private Map<String, Object> buildSnapshot(Long userId, String modelName, String rangeType) {
        List<DriverProfile> drivers = driverProfileMapper.selectList(new LambdaQueryWrapper<DriverProfile>().eq(DriverProfile::getDeleted, 0).eq(DriverProfile::getCreatedBy, userId));
        List<Long> driverIds = drivers.stream().map(DriverProfile::getId).toList();
        List<DrivingSession> sessions = driverIds.isEmpty() ? List.of() : drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>().eq(DrivingSession::getDeleted, 0).in(DrivingSession::getDriverId, driverIds));
        LocalDateTime rangeStart = resolveRangeStart(rangeType);
        sessions = sessions.stream().filter(session -> session.getStartTime() != null && !session.getStartTime().isBefore(rangeStart)).toList();
        List<Long> sessionIds = sessions.stream().map(DrivingSession::getId).toList();
        List<ViolationRecord> violations = sessionIds.isEmpty() ? List.of() : violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>().eq(ViolationRecord::getDeleted, 0).in(ViolationRecord::getSessionId, sessionIds).orderByDesc(ViolationRecord::getStartTime));
        double avgScore = sessions.stream().map(DrivingSession::getSessionScore).filter(v -> v != null).mapToDouble(BigDecimal::doubleValue).average().orElse(90.0);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("reportDate", LocalDate.now().toString());
        snapshot.put("rangeType", rangeType);
        snapshot.put("rangeLabel", resolveRangeLabel(rangeType));
        snapshot.put("adminUserId", userId);
        SysUser adminUser = sysUserMapper.selectById(userId);
        snapshot.put("adminUserName", adminUser == null ? "未知管理员" : adminUser.getRealName());
        snapshot.put("modelName", modelName);
        snapshot.put("totalDrivers", drivers.size());
        snapshot.put("totalSessions", sessions.size());
        snapshot.put("totalViolations", violations.size());
        snapshot.put("averageScore", BigDecimal.valueOf(avgScore).setScale(2, RoundingMode.HALF_UP));
        snapshot.put("latestViolationSamples", violations.stream().limit(5).map(v -> Map.of("type", v.getViolationType(), "desc", v.getViolationDesc() == null ? "" : v.getViolationDesc(), "dangerLevel", v.getDangerLevel(), "startTime", v.getStartTime() == null ? "" : v.getStartTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))).toList());
        return snapshot;
    }

    private Map<String, Object> callGlm(Map<String, Object> snapshot, Long userId, String modelName, String rangeType) {
        try {
            if (!glmProperties.isEnabled() || !StringUtils.hasText(glmProperties.getApiKey())) {
                log.warn("[FleetReport] glm disabled or api key missing, using mock result. userId={}, rangeType={}, modelName={}", userId, rangeType, modelName);
                return mockAi(snapshot, modelName);
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", modelName);
            payload.put("temperature", glmProperties.getTemperature());
            payload.put("max_tokens", glmProperties.getMaxTokens());
            payload.put("messages", List.of(Map.of("role", "system", "content", SYSTEM_PROMPT), Map.of("role", "user", "content", buildUserPrompt(snapshot, userId, modelName, rangeType))));
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(joinUrl(glmProperties.getBaseUrl(), glmProperties.getChatPath()))).timeout(Duration.ofSeconds(120)).header("Content-Type", "application/json").header("Authorization", "Bearer " + glmProperties.getApiKey()).POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload))).build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode root = objectMapper.readTree(response.body());
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            log.info("[FleetReport] glm response userId={}, rangeType={}, statusCode={}, contentLength={}", userId, rangeType, response.statusCode(), content == null ? 0 : content.length());
            if (!StringUtils.hasText(content)) {
                log.warn("[FleetReport] glm returned empty content, using mock result. userId={}, rangeType={}", userId, rangeType);
                return mockAi(snapshot, modelName);
            }
            return Map.of("fullReport", content);
        } catch (Exception ex) {
            log.error("[FleetReport] glm call failed, using mock result. userId={}, rangeType={}, error={}", userId, rangeType, ex.getMessage(), ex);
            return mockAi(snapshot, modelName);
        }
    }

    private String buildUserPrompt(Map<String, Object> snapshot, Long userId, String modelName, String rangeType) throws Exception {
        return "车队数据如下：\n统计范围：" + resolveRangeLabel(rangeType) + "\n报告日期：" + snapshot.get("reportDate") + "\n管理员姓名：" + snapshot.get("adminUserName") + "\n当前模型：" + modelName + "\n\n输入数据如下：\n" + objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(snapshot) + "\n\n请据此生成一份面向管理者的车队安全审计 Markdown 报告。";
    }

    private FleetReport saveReport(Long userId, String modelName, String rangeType, Map<String, Object> snapshot, Map<String, Object> result) {
        LocalDate today = LocalDate.now();
        FleetReport report = fleetReportMapper.selectOne(new LambdaQueryWrapper<FleetReport>().eq(FleetReport::getDeleted, 0).eq(FleetReport::getAdminUserId, userId).eq(FleetReport::getRangeType, rangeType).eq(FleetReport::getReportYear, today.getYear()).eq(FleetReport::getReportMonth, today.getMonthValue()).eq(FleetReport::getReportDay, today.getDayOfMonth()).last("limit 1"));
        boolean isNew = report == null;
        if (report == null) { report = new FleetReport(); report.setAdminUserId(userId); report.setDeleted(0); }
        report.setReportDate(today.atStartOfDay());
        report.setReportYear(today.getYear());
        report.setReportMonth(today.getMonthValue());
        report.setReportDay(today.getDayOfMonth());
        report.setRangeType(rangeType);
        report.setModelName(modelName);
        report.setReportTitle(today + " " + resolveRangeLabel(rangeType) + "车队安全审计报告");
        report.setRiskLevel(resolveFleetRiskLevel(intValue(snapshot.get("totalViolations"))));
        report.setReportScore(decimal(snapshot.get("averageScore")));
        report.setTotalDrivers(intValue(snapshot.get("totalDrivers")));
        report.setTotalViolations(intValue(snapshot.get("totalViolations")));
        report.setReportMarkdown(text(result.get("fullReport")));
        report.setPdfUrl(null);
        if (report.getId() == null) fleetReportMapper.insert(report); else fleetReportMapper.updateById(report);
        log.info("[FleetReport] saveReport {} userId={}, rangeType={}, reportId={}, totalDrivers={}, totalViolations={}, reportScore={}, markdownLength={}",
                isNew ? "inserted" : "updated",
                userId,
                rangeType,
                report.getId(),
                report.getTotalDrivers(),
                report.getTotalViolations(),
                report.getReportScore(),
                report.getReportMarkdown() == null ? 0 : report.getReportMarkdown().length());
        return report;
    }

    private FleetReport latestReportEntity(Long userId, String rangeType) {
        return fleetReportMapper.selectOne(new LambdaQueryWrapper<FleetReport>().eq(FleetReport::getDeleted, 0).eq(userId != null, FleetReport::getAdminUserId, userId).eq(StringUtils.hasText(rangeType), FleetReport::getRangeType, rangeType).orderByDesc(FleetReport::getReportYear).orderByDesc(FleetReport::getReportMonth).orderByDesc(FleetReport::getReportDay).orderByDesc(FleetReport::getId).last("limit 1"));
    }

    private FleetReportVO toVO(FleetReport report) {
        FleetReportVO vo = new FleetReportVO();
        vo.setId(report.getId());
        vo.setAdminUserId(report.getAdminUserId());
        vo.setReportDate(report.getReportDate() == null ? null : report.getReportDate().toLocalDate().toString());
        vo.setRangeType(report.getRangeType());
        vo.setModelName(report.getModelName());
        vo.setReportTitle(report.getReportTitle());
        vo.setRiskLevel(report.getRiskLevel());
        vo.setReportScore(report.getReportScore() == null ? null : report.getReportScore().toPlainString());
        vo.setTotalDrivers(report.getTotalDrivers());
        vo.setTotalViolations(report.getTotalViolations());
        vo.setReportMarkdown(report.getReportMarkdown());
        vo.setPdfUrl(report.getPdfUrl());
        return vo;
    }

    private Map<String, Object> mockAi(Map<String, Object> snapshot, String modelName) {
        int totalDrivers = intValue(snapshot.get("totalDrivers"));
        int totalViolations = intValue(snapshot.get("totalViolations"));
        BigDecimal score = decimal(snapshot.get("averageScore"));
        String rangeLabel = text(snapshot.get("rangeLabel"));
        return Map.of(
                "fullReport",
                "# 车队安全审计报告\n\n## 一、执行摘要\n统计范围：" + rangeLabel + "；当前模型：" + modelName + "。车队整体风险可控，但仍需关注疲劳驾驶与分心驾驶。\n\n> ✅ 优势亮点：\n> 覆盖驾驶员 " + totalDrivers + " 名，平均安全评分约为 " + score + "。\n\n> ⚠️ 待改进点：\n> 当前累计违规 " + totalViolations + " 条，重点风险集中在夜间疲劳与长途分心驾驶。\n\n## 二、整改建议\n1. 优化高风险时段排班。\n2. 开展驾驶行为专项复训。\n3. 提高实时预警处置闭环效率。"
        );
    }

    private LocalDateTime resolveRangeStart(String rangeType) {
        LocalDateTime now = LocalDateTime.now();
        return switch (rangeType) {
            case "day" -> now.minusDays(1);
            case "week" -> now.minusWeeks(1);
            case "year" -> now.minusYears(1);
            default -> now.minusMonths(1);
        };
    }

    private String resolveRangeLabel(String rangeType) {
        return switch (rangeType) {
            case "day" -> "今日";
            case "week" -> "本周";
            case "year" -> "年度";
            default -> "月度";
        };
    }

    private String resolveFleetRiskLevel(int totalViolations) {
        return totalViolations >= 10 ? "高风险" : totalViolations >= 3 ? "中风险" : "低风险";
    }

    private String text(Object value) { return value == null ? null : String.valueOf(value); }
    private int intValue(Object value) { return value instanceof Number n ? n.intValue() : value == null ? 0 : Integer.parseInt(String.valueOf(value)); }
    private BigDecimal decimal(Object value) { return value instanceof BigDecimal b ? b : new BigDecimal(String.valueOf(value == null ? 0 : value)); }
    private String joinUrl(String baseUrl, String path) { String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl; String suffix = path.startsWith("/") ? path : "/" + path; return base + suffix; }
}
