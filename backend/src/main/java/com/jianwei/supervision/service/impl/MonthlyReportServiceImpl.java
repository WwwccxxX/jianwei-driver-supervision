package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianwei.supervision.config.GlmProperties;
import com.jianwei.supervision.config.DashScopeProperties;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.report.MonthlyReportSaveRequest;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.MonthlyReport;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import com.jianwei.supervision.mapper.MonthlyReportMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import com.jianwei.supervision.service.MonthlyReportService;
import com.jianwei.supervision.vo.report.MonthlyReportVO;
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
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MonthlyReportServiceImpl implements MonthlyReportService {
    private static final Logger log = LoggerFactory.getLogger(MonthlyReportServiceImpl.class);
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String DEFAULT_MODEL = "GLM-4.7-Flash";
    private static final String FULL_REPORT_SYSTEM_PROMPT = "你是一名道路运输驾驶员安全分析专家。请根据提供的月度驾驶数据，撰写一份完整、权威、具备深度的月度安全分析研报。报告必须使用 Markdown 格式，且必须包含以下固定章节（请使用 # 和 ## 标题）：\n\n# 驾驶安全月度研判报告\n\n## 一、本月安全概览\n（简要总结本月整体表现、综合得分及风险等级）\n\n## 二、核心行为分析\n（深入分析驾驶时长、频次、时段分布等特征）\n\n## 三、风险监测与违规研判\n（详细罗列并分析本月发生的违规行为及其潜在危害）\n\n## 四、关键亮点与正面表现\n（挖掘驾驶员在复杂环境下表现优秀的点）\n\n## 五、针对性整改与训练建议\n（提供具体的、可操作的改进方案）\n\n## 六、下月关注重点与预警\n（基于历史趋势预测下月可能的风险点）\n\n请直接输出 Markdown，不要包含 JSON 代码块。";
    private final MonthlyReportMapper monthlyReportMapper;
    private final DrivingSessionMapper drivingSessionMapper;
    private final DriverProfileMapper driverProfileMapper;
    private final SysUserMapper sysUserMapper;
    private final ViolationRecordMapper violationRecordMapper;
    private final GlmProperties glmProperties;
    private final DashScopeProperties dashScopeProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    public MonthlyReportServiceImpl(MonthlyReportMapper monthlyReportMapper,
                                    DrivingSessionMapper drivingSessionMapper,
                                    DriverProfileMapper driverProfileMapper,
                                    SysUserMapper sysUserMapper,
                                    ViolationRecordMapper violationRecordMapper,
                                    GlmProperties glmProperties,
                                    DashScopeProperties dashScopeProperties,
                                    ObjectMapper objectMapper) {
        this.monthlyReportMapper = monthlyReportMapper;
        this.drivingSessionMapper = drivingSessionMapper;
        this.driverProfileMapper = driverProfileMapper;
        this.sysUserMapper = sysUserMapper;
        this.violationRecordMapper = violationRecordMapper;
        this.glmProperties = glmProperties;
        this.dashScopeProperties = dashScopeProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public PageResponse<MonthlyReportVO> page(Long driverId, Long page, Long pageSize, Long currentUserId) {
        List<Long> driverIds = ownedDriverIds(currentUserId);
        if (driverIds.isEmpty()) {
            return new PageResponse<MonthlyReportVO>(List.of(), 0L, page, pageSize);
        }
        if (driverId != null && !driverIds.contains(driverId)) {
            return new PageResponse<MonthlyReportVO>(List.of(), 0L, page, pageSize);
        }
        Page<MonthlyReport> p = monthlyReportMapper.selectPage(new Page<>(page, pageSize), new LambdaQueryWrapper<MonthlyReport>()
                .eq(MonthlyReport::getDeleted, 0)
                .eq(driverId != null, MonthlyReport::getDriverId, driverId)
                .in(driverId == null, MonthlyReport::getDriverId, driverIds)
                .orderByDesc(MonthlyReport::getReportMonth));
        return new PageResponse<>(p.getRecords().stream().map(this::toVO).toList(), p.getTotal(), page, pageSize);
    }

    @Override
    public MonthlyReportVO detail(Long id, Long currentUserId) {
        return toVO(get(id, currentUserId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(MonthlyReportSaveRequest request, Long currentUserId) {
        MonthlyReport r = new MonthlyReport();
        ensureDriverOwned(request.getDriverId(), currentUserId);
        fill(r, request);
        r.setDeleted(0);
        monthlyReportMapper.insert(r);
        return r.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, MonthlyReportSaveRequest request, Long currentUserId) {
        MonthlyReport r = get(id, currentUserId);
        ensureDriverOwned(request.getDriverId(), currentUserId);
        fill(r, request);
        monthlyReportMapper.updateById(r);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MonthlyReportVO forceRegenerate(Long driverId, String reportMonth, Long currentUserId, String modelName) {
        log.info("[MonthlyReport] forceRegenerate driverId={}, reportMonth={}, model={}", driverId, reportMonth, modelName);
        
        if (StringUtils.hasText(modelName)) {
            glmProperties.setModel(modelName);
        }
        
        ensureDriverOwned(driverId, currentUserId);
        MonthlyReport report = monthlyReportMapper.selectOne(new LambdaQueryWrapper<MonthlyReport>()
                .eq(MonthlyReport::getDriverId, driverId)
                .eq(MonthlyReport::getReportMonth, reportMonth)
                .eq(MonthlyReport::getDeleted, 0)
                .last("limit 1"));
        if (report == null) {
            report = new MonthlyReport();
            report.setDriverId(driverId);
            report.setReportMonth(reportMonth);
            report.setReportTitle(reportMonth + " 月度安全报告");
            report.setDeleted(0);
        }
        MonthlyReportSaveRequest request = new MonthlyReportSaveRequest();
        request.setDriverId(driverId);
        request.setReportMonth(reportMonth);
        request.setReportTitle(reportMonth + " 月度安全报告");
        request.setReadStatus(report.getReadStatus());
        request.setTotalViolations(resolveMonthlyViolationCount(driverId, reportMonth));
        fill(report, request);
        if (report.getId() == null) {
            monthlyReportMapper.insert(report);
        } else {
            monthlyReportMapper.updateById(report);
        }
        return toVO(report);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int publishCurrentMonthReports(Long currentUserId, String modelName) {
        List<Long> driverIds = ownedDriverIds(currentUserId);
        String reportMonth = YearMonth.now().minusMonths(1).format(DateTimeFormatter.ofPattern("yyyy.MM"));
        log.info("[MonthlyPublish] currentUserId={}, reportMonth={}, modelName={}, driverIds={}", currentUserId, reportMonth, modelName, driverIds);
        if (driverIds.isEmpty()) {
            log.warn("[MonthlyPublish] no owned drivers found for currentUserId={}", currentUserId);
            return 0;
        }
        int successCount = 0;
        int failedCount = 0;
        for (Long driverId : driverIds) {
            log.info("[MonthlyPublish] generating report for driverId={}, reportMonth={}, model={}", driverId, reportMonth, modelName);
            try {
                forceRegenerateWithRetry(driverId, reportMonth, currentUserId, modelName);
                successCount++;
                log.info("[MonthlyPublish] success driverId={}", driverId);
            } catch (Exception ex) {
                failedCount++;
                log.error("[MonthlyPublish] failed driverId={}, reason={}", driverId, ex.getMessage());
            }
        }
        log.info("[MonthlyPublish] finished currentUserId={}, reportMonth={}, successCount={}, failedCount={}", currentUserId, reportMonth, successCount, failedCount);
        return successCount;
    }

    private void forceRegenerateWithRetry(Long driverId, String reportMonth, Long currentUserId, String modelName) {
        int maxRetries = 2;
        Exception lastException = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                if (attempt > 0) {
                    log.info("[MonthlyPublish] retry attempt {} for driverId={}", attempt, driverId);
                    Thread.sleep(2000);
                }
                
                // 暂时通过修改 glmProperties 来传递 modelName (最简单的注入方式)
                if (StringUtils.hasText(modelName)) {
                    glmProperties.setModel(modelName);
                }
                
                forceRegenerate(driverId, reportMonth, currentUserId, modelName);
                return;
            } catch (Exception ex) {
                lastException = ex;
                if (ex.getMessage() != null && ex.getMessage().contains("429")) {
                    log.warn("[MonthlyPublish] 429 rate limit for driverId={}, attempt={}", driverId, attempt);
                    if (attempt < maxRetries) {
                        continue;
                    }
                }
                throw new IllegalStateException("月报生成失败: " + ex.getMessage(), ex);
            }
        }
        throw new IllegalStateException("月报生成失败（已重试" + maxRetries + "次）: " + (lastException != null ? lastException.getMessage() : "未知错误"), lastException);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long currentUserId) {
        MonthlyReport r = get(id, currentUserId);
        r.setDeleted(1);
        monthlyReportMapper.updateById(r);
    }

    private MonthlyReport get(Long id, Long currentUserId) {
        MonthlyReport r = monthlyReportMapper.selectById(id);
        if (r == null || Integer.valueOf(1).equals(r.getDeleted())) throw new IllegalArgumentException("月报不存在");
        ensureDriverOwned(r.getDriverId(), currentUserId);
        return r;
    }

    private void fill(MonthlyReport r, MonthlyReportSaveRequest req) {
        r.setDriverId(req.getDriverId());
        r.setReportMonth(req.getReportMonth());
        r.setReportTitle(req.getReportTitle());
        BigDecimal avgScore = resolveMonthlyAverageScore(req.getDriverId(), req.getReportMonth());
        r.setAvgSessionScore(avgScore);
        r.setTotalViolations(req.getTotalViolations());
        r.setReadStatus(req.getReadStatus() == null ? 0 : req.getReadStatus());
        if (StringUtils.hasText(req.getReadTime())) {
            r.setReadTime(LocalDateTime.parse(req.getReadTime(), DTF));
        } else if (Integer.valueOf(1).equals(r.getReadStatus()) && r.getReadTime() == null) {
            r.setReadTime(LocalDateTime.now());
        }
        if (StringUtils.hasText(req.getReportMarkdown())) {
            r.setReportMarkdown(req.getReportMarkdown());
        } else {
            r.setReportMarkdown(buildDriverReportMarkdown(req.getDriverId(), req.getReportMonth(), avgScore, req.getTotalViolations()));
        }
        r.setPdfUrl(req.getPdfUrl());
    }

    private MonthlyReportVO toVO(MonthlyReport r) {
        DriverProfile driverProfile = driverProfileMapper.selectById(r.getDriverId());
        SysUser driverUser = driverProfile == null || driverProfile.getUserId() == null ? null : sysUserMapper.selectById(driverProfile.getUserId());
        MonthlyReportVO vo = new MonthlyReportVO();
        vo.setId(r.getId()); vo.setDriverId(r.getDriverId()); vo.setDriverName(driverUser == null ? null : driverUser.getRealName()); vo.setEmployeeId(driverProfile == null ? null : driverProfile.getEmployeeId()); vo.setReportMonth(r.getReportMonth()); vo.setReportTitle(r.getReportTitle());
        vo.setAvgSessionScore(r.getAvgSessionScore() == null ? null : r.getAvgSessionScore().toPlainString()); vo.setTotalViolations(r.getTotalViolations());
        vo.setReportMarkdown(r.getReportMarkdown()); vo.setPdfUrl(r.getPdfUrl()); vo.setReadStatus(r.getReadStatus()); vo.setReadTime(r.getReadTime() == null ? null : r.getReadTime().format(DTF));
        return vo;
    }

    private String buildDriverReportMarkdown(Long driverId, String reportMonth, BigDecimal avgScore, Integer totalViolations) {
        try {
            Map<String, Object> snapshot = buildDriverSnapshot(driverId, reportMonth, avgScore, totalViolations);
            String modelName = StringUtils.hasText(glmProperties.getModel()) ? glmProperties.getModel() : DEFAULT_MODEL;
            log.info("[MonthlyReportAI] generating report for driverId={}, model={}", driverId, modelName);
            String markdown = callAiForFullReport(snapshot, modelName);
            log.info("[MonthlyReportAI] generation success for driverId={}", driverId);
            return markdown;
        } catch (Exception ex) {
            log.error("[MonthlyReportAI] generation failed, reason={}", ex.getMessage(), ex);
            throw new IllegalStateException("AI 月报生成失败: " + ex.getMessage());
        }
    }

    private Map<String, Object> buildDriverSnapshot(Long driverId, String reportMonth, BigDecimal avgScore, Integer totalViolations) {
        YearMonth yearMonth = YearMonth.parse(reportMonth.replace('.', '-') + "-01", DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        LocalDateTime start = yearMonth.atDay(1).atStartOfDay();
        LocalDateTime end = yearMonth.plusMonths(1).atDay(1).atStartOfDay();
        
        List<DrivingSession> monthSessions = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getDeleted, 0)
                .eq(DrivingSession::getDriverId, driverId))
                .stream()
                .filter(session -> session.getStartTime() != null && !session.getStartTime().isBefore(start) && session.getStartTime().isBefore(end))
                .toList();
        
        List<Long> sessionIds = monthSessions.stream().map(DrivingSession::getId).toList();
        List<ViolationRecord> violations = sessionIds.isEmpty() ? List.of() : violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getDeleted, 0)
                .in(ViolationRecord::getSessionId, sessionIds)
                .orderByDesc(ViolationRecord::getStartTime));

        DriverProfile driverProfile = driverProfileMapper.selectById(driverId);
        SysUser driverUser = driverProfile == null || driverProfile.getUserId() == null ? null : sysUserMapper.selectById(driverProfile.getUserId());
        
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("reportMonth", reportMonth);
        snapshot.put("driverName", driverUser == null ? "未知驾驶员" : driverUser.getRealName());
        snapshot.put("averageScore", avgScore == null ? "N/A" : avgScore.setScale(2, RoundingMode.HALF_UP));
        snapshot.put("totalViolations", violations.size());
        snapshot.put("sessionCount", monthSessions.size());
        
        snapshot.put("violationDetails", violations.stream().limit(15).map(v -> Map.of(
                "type", v.getViolationType(),
                "time", v.getStartTime() == null ? "" : v.getStartTime().format(DTF),
                "level", v.getDangerLevel() == null ? "中" : (v.getDangerLevel() >= 80 ? "严重" : "一般")
        )).toList());
        
        return snapshot;
    }

    private String callAiForFullReport(Map<String, Object> snapshot, String modelName) throws Exception {
        String userPrompt = "驾驶员数据如下：\n" + objectMapper.writeValueAsString(snapshot) + "\n\n请以此生成深度安全研判报告。";
        String responseBody = callAiCommon(FULL_REPORT_SYSTEM_PROMPT, userPrompt, modelName, false);
        JsonNode root = objectMapper.readTree(responseBody);
        return root.path("choices").path(0).path("message").path("content").asText("");
    }

    private String callAiCommon(String systemPrompt, String userPrompt, String modelName, boolean isJsonMode) throws Exception {
        boolean useGlm = modelName.toUpperCase().contains("GLM");
        boolean useDashScope = modelName.toLowerCase().contains("deepseek") || modelName.toLowerCase().contains("kimi") || modelName.toLowerCase().contains("qwen");

        String baseUrl, chatPath, apiKey;
        Integer maxTokens;
        Double temperature;

        if (useDashScope && dashScopeProperties.isEnabled() && StringUtils.hasText(dashScopeProperties.getApiKey())) {
            baseUrl = dashScopeProperties.getBaseUrl();
            chatPath = dashScopeProperties.getChatPath();
            apiKey = dashScopeProperties.getApiKey();
            maxTokens = isJsonMode ? 1024 : 4096;
            temperature = isJsonMode ? 0.1 : 0.7;
        } else if (useGlm && glmProperties.isEnabled() && StringUtils.hasText(glmProperties.getApiKey())) {
            baseUrl = glmProperties.getBaseUrl();
            chatPath = glmProperties.getChatPath();
            apiKey = glmProperties.getApiKey();
            maxTokens = isJsonMode ? 1024 : 4096;
            temperature = isJsonMode ? 0.1 : 0.3;
        } else {
            throw new IllegalStateException("AI 模型未启用或未配置 API Key");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", modelName);
        payload.put("temperature", temperature);
        payload.put("max_tokens", maxTokens);
        payload.put("messages", List.of(
            Map.of("role", "system", "content", systemPrompt),
            Map.of("role", "user", "content", userPrompt)
        ));

        String requestUrl = joinUrl(baseUrl, chatPath);
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(requestUrl))
            .timeout(Duration.ofSeconds(180))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + apiKey)
            .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        log.info("[MonthlyReportAI] mode={}, status={}, body={}", isJsonMode ? "METADATA" : "FULL_REPORT", response.statusCode(), truncateForLog(response.body()));
        if (response.statusCode() != 200) {
            throw new IllegalStateException("AI 返回错误: " + response.statusCode());
        }
        return response.body();
    }

    private Integer resolveMonthlyViolationCount(Long driverId, String reportMonth) {
        if (driverId == null || !StringUtils.hasText(reportMonth)) {
            return 0;
        }
        YearMonth yearMonth = YearMonth.parse(reportMonth.replace('.', '-') + "-01", DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        LocalDateTime start = yearMonth.atDay(1).atStartOfDay();
        LocalDateTime end = yearMonth.plusMonths(1).atDay(1).atStartOfDay();
        List<Long> sessionIds = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                        .eq(DrivingSession::getDeleted, 0)
                        .eq(DrivingSession::getDriverId, driverId))
                .stream()
                .filter(session -> session.getStartTime() != null && !session.getStartTime().isBefore(start) && session.getStartTime().isBefore(end))
                .map(DrivingSession::getId)
                .toList();
        return sessionIds.isEmpty() ? 0 : Math.toIntExact(violationRecordMapper.selectCount(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getDeleted, 0)
                .in(ViolationRecord::getSessionId, sessionIds)));
    }

    private BigDecimal resolveMonthlyAverageScore(Long driverId, String reportMonth) {
        if (driverId == null || reportMonth == null || reportMonth.isBlank()) {
            return null;
        }
        YearMonth yearMonth = YearMonth.parse(reportMonth.replace('.', '-') + "-01", DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        LocalDateTime start = yearMonth.atDay(1).atStartOfDay();
        LocalDateTime end = yearMonth.plusMonths(1).atDay(1).atStartOfDay();
        List<DrivingSession> sessions = drivingSessionMapper.selectList(new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getDeleted, 0)
                .eq(DrivingSession::getDriverId, driverId));
        double avg = sessions.stream()
                .filter(session -> session.getStartTime() != null && !session.getStartTime().isBefore(start) && session.getStartTime().isBefore(end))
                .map(DrivingSession::getSessionScore)
                .filter(score -> score != null)
                .mapToDouble(BigDecimal::doubleValue)
                .average()
                .orElse(Double.NaN);
        return Double.isNaN(avg) ? null : BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP);
    }

    private List<Long> ownedDriverIds(Long currentUserId) {
        return driverProfileMapper.selectList(new LambdaQueryWrapper<DriverProfile>()
                        .eq(DriverProfile::getDeleted, 0)
                        .eq(DriverProfile::getCreatedBy, currentUserId))
                .stream()
                .map(DriverProfile::getId)
                .toList();
    }

    private Long resolveDriverOwnerUserId(Long driverId) {
        DriverProfile driverProfile = driverProfileMapper.selectById(driverId);
        if (driverProfile == null || driverProfile.getCreatedBy() == null) {
            throw new IllegalArgumentException("驾驶员不存在");
        }
        return driverProfile.getCreatedBy();
    }

    private String extractJson(String raw) {
        if (!StringUtils.hasText(raw)) {
            return raw;
        }
        String cleaned = raw.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?\\s*", "");
            cleaned = cleaned.replaceFirst("\\s*```$", "");
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        return start >= 0 && end > start ? cleaned.substring(start, end + 1) : cleaned;
    }

    private String toJson(Object value) { try { return value == null ? null : objectMapper.writeValueAsString(value); } catch (Exception ex) { return null; } }
    private String text(Object value) { return value == null ? null : String.valueOf(value); }
    private int intValue(Object value) { return value instanceof Number n ? n.intValue() : value == null || String.valueOf(value).isBlank() ? 0 : Integer.parseInt(String.valueOf(value)); }
    private BigDecimal decimal(Object value) { return value instanceof BigDecimal b ? b : value == null || String.valueOf(value).isBlank() ? BigDecimal.ZERO : new BigDecimal(String.valueOf(value)); }
    private String joinUrl(String baseUrl, String path) { String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl; String suffix = path.startsWith("/") ? path : "/" + path; return base + suffix; }
    private String truncateForLog(String value) { return !StringUtils.hasText(value) ? "" : (value.length() > 1200 ? value.substring(0, 1200) + "...(truncated)" : value); }

    private void ensureDriverOwned(Long driverId, Long currentUserId) {
        if (driverId == null) {
            throw new IllegalArgumentException("驾驶员不存在");
        }
        Long count = driverProfileMapper.selectCount(new LambdaQueryWrapper<DriverProfile>()
                .eq(DriverProfile::getId, driverId)
                .eq(DriverProfile::getDeleted, 0)
                .eq(DriverProfile::getCreatedBy, currentUserId));
        if (count == null || count == 0) {
            throw new IllegalArgumentException("无权访问该驾驶员月报");
        }
    }
}
