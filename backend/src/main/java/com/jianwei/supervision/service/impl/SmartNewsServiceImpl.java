package com.jianwei.supervision.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianwei.supervision.config.AdpProperties;
import com.jianwei.supervision.dto.news.SmartNewsAgentResponse;
import com.jianwei.supervision.service.AiChatService;
import com.jianwei.supervision.service.SmartNewsService;
import com.jianwei.supervision.vo.news.SmartNewsLinkVO;
import com.jianwei.supervision.vo.news.SmartNewsVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
public class SmartNewsServiceImpl implements SmartNewsService {
    private static final String DEFAULT_NEWS_QUERY = " ";
    private static final List<String> NEWS_KEYWORDS = List.of("新闻", "推送", "定时", "今日", "动态", "资讯", "行业");

    private final AdpProperties adpProperties;
    private final ObjectMapper objectMapper;
    private final AiChatService aiChatService;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    public SmartNewsServiceImpl(AdpProperties adpProperties, ObjectMapper objectMapper, AiChatService aiChatService) {
        this.adpProperties = adpProperties;
        this.objectMapper = objectMapper;
        this.aiChatService = aiChatService;
    }

    @Override
    public SmartNewsVO summary(String query) {
        String normalizedQuery = normalizeQuery(query);
        if (!adpProperties.isEnabled() || !StringUtils.hasText(adpProperties.getAppKey())) {
            return mockResponse(normalizedQuery);
        }
        try {
            SmartNewsAgentResponse agentResponse = collectAgentResponse(normalizedQuery, null);
            return toVO(agentResponse, normalizedQuery);
        } catch (Exception ex) {
            return mockResponse(normalizedQuery);
        }
    }

    @Override
    public SseEmitter stream(String query, String sessionId, Long userId) {
        SseEmitter emitter = new SseEmitter(120000L);
        CompletableFuture.runAsync(() -> {
            String normalizedQuery = normalizeQuery(query);
            try {
                if (!adpProperties.isEnabled() || !StringUtils.hasText(adpProperties.getAppKey())) {
                    SmartNewsVO mock = mockResponse(normalizedQuery);
                    emitSmartNewsPayload(emitter, mock);
                    saveQaConversationIfNeeded(sessionId, normalizedQuery, mock.getAnswer(), userId);
                    return;
                }
                SmartNewsAgentResponse agentResponse = collectAgentResponse(normalizedQuery, sessionId);
                SmartNewsVO vo = toVO(agentResponse, normalizedQuery);
                emitSmartNewsPayload(emitter, vo);
                saveQaConversationIfNeeded(sessionId, normalizedQuery, vo.getAnswer(), userId);
            } catch (Exception ex) {
                try {
                    emitter.send(SseEmitter.event().name("error").data("{\"type\":\"error\",\"content\":\"智能新闻服务异常\"}"));
                } catch (Exception ignore) {
                }
                emitter.complete();
            }
        });
        return emitter;
    }

    @Override
    public String ping(String query) {
        try {
            SmartNewsAgentResponse response = collectAgentResponse(normalizeQuery(query), null);
            return objectMapper.writeValueAsString(response);
        } catch (Exception ex) {
            return "PING_FAILED: " + ex.getMessage();
        }
    }

    private SmartNewsAgentResponse collectAgentResponse(String query, String sessionId) throws Exception {
        HttpRequest request = buildRequest(query, sessionId);
        HttpResponse<java.io.InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        SmartNewsAgentResponse agentResponse = new SmartNewsAgentResponse();
        StringBuilder replyContent = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("data:")) {
                    continue;
                }
                String payload = line.substring(5).trim();
                if (payload.isBlank()) {
                    continue;
                }
                JsonNode node = objectMapper.readTree(payload);
                String type = node.path("type").asText();
                JsonNode contentNode = node.path("payload").path("content");
                if ("reply".equals(type) && contentNode.isTextual()) {
                    replyContent.append(contentNode.asText(""));
                }
                JsonNode workflowOutput = node.path("payload").path("work_flow").path("current_node").path("Output");
                if (workflowOutput.isTextual() && StringUtils.hasText(workflowOutput.asText())) {
                    fillAgentResponse(agentResponse, workflowOutput.asText(), replyContent.toString());
                }
            }
        }
        if (!StringUtils.hasText(agentResponse.getAnswer()) && !StringUtils.hasText(agentResponse.getAnswerDetail())) {
            fillAgentResponse(agentResponse, replyContent.toString(), replyContent.toString());
        }
        if (!StringUtils.hasText(agentResponse.getRawReplyContent())) {
            agentResponse.setRawReplyContent(replyContent.toString());
        }
        return agentResponse;
    }

    private void fillAgentResponse(SmartNewsAgentResponse agentResponse, String rawOutput, String fallbackReply) {
        try {
            JsonNode outputNode = objectMapper.readTree(rawOutput);
            agentResponse.setAnswer(asText(outputNode, "answer"));
            agentResponse.setAnswerDetail(asText(outputNode, "answer_detail"));
            agentResponse.setSummary(asText(outputNode, "summary"));
            agentResponse.setNewsList(asText(outputNode, "news_list"));
            if (!StringUtils.hasText(agentResponse.getRawReplyContent())) {
                agentResponse.setRawReplyContent(fallbackReply);
            }
        } catch (Exception ignore) {
            if (!StringUtils.hasText(agentResponse.getAnswerDetail())) {
                agentResponse.setAnswerDetail(rawOutput);
            }
            if (!StringUtils.hasText(agentResponse.getAnswer())) {
                agentResponse.setAnswer(rawOutput);
            }
            if (!StringUtils.hasText(agentResponse.getRawReplyContent())) {
                agentResponse.setRawReplyContent(fallbackReply);
            }
        }
    }

    private SmartNewsVO toVO(SmartNewsAgentResponse response, String query) {
        SmartNewsVO vo = new SmartNewsVO();
        boolean newsMode = isNewsMode(query);
        vo.setMode(newsMode ? "news" : "qa");
        vo.setResolvedQuery(query);
        vo.setTriggeredByDefaultInput(isDefaultNewsQuery(query));

        String answer = firstNonBlank(response.getAnswer(), response.getAnswerDetail(), response.getRawReplyContent());
        String detail = firstNonBlank(response.getAnswerDetail(), response.getRawReplyContent(), answer);
        String summary = firstNonBlank(response.getSummary(), summarize(detail));
        List<SmartNewsLinkVO> links = parseLinks(response.getNewsList());

        vo.setSummary(summary);
        vo.setDetail(detail);
        vo.setAnswer(answer);
        vo.setLinks(links);
        return vo;
    }

    private List<SmartNewsLinkVO> parseLinks(String newsListJson) {
        if (!StringUtils.hasText(newsListJson)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(newsListJson, new TypeReference<List<SmartNewsLinkVO>>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private HttpRequest buildRequest(String query, String sessionId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("session_id", StringUtils.hasText(sessionId) ? sessionId : UUID.randomUUID().toString());
        body.put("bot_app_key", adpProperties.getAppKey());
        body.put("visitor_biz_id", adpProperties.getVisitorBizId());
        body.put("content", query);
        body.put("incremental", true);
        body.put("streaming_throttle", adpProperties.getStreamingThrottle());
        body.put("visitor_labels", new ArrayList<>());
        body.put("custom_variables", new LinkedHashMap<>());
        body.put("search_network", adpProperties.getSearchNetwork());
        body.put("stream", adpProperties.getStream());
        body.put("workflow_status", adpProperties.getWorkflowStatus());
        body.put("tcadp_user_id", adpProperties.getTcadpUserId());
        return HttpRequest.newBuilder()
                .uri(URI.create(joinUrl(adpProperties.getBaseUrl(), adpProperties.getWorkflowPath())))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
    }

    private void emitSmartNewsPayload(SseEmitter emitter, SmartNewsVO vo) throws Exception {
        emitter.send(SseEmitter.event().name("message").data(objectMapper.writeValueAsString(Map.of(
                "type", "reply",
                "content", "news".equals(vo.getMode()) ? vo.getDetail() : vo.getAnswer(),
                "data", vo
        ))));
        emitter.send(SseEmitter.event().name("message").data("{\"type\":\"end\",\"content\":\"\"}"));
        emitter.complete();
    }

    private void saveQaConversationIfNeeded(String sessionId, String query, String answer, Long userId) {
        if (userId == null || isNewsMode(query)) {
            return;
        }
        Long parsedSessionId = null;
        if (StringUtils.hasText(sessionId)) {
            try {
                parsedSessionId = Long.valueOf(sessionId);
            } catch (NumberFormatException ignore) {
            }
        }
        aiChatService.saveConversation(parsedSessionId, query, answer, userId);
    }

    private boolean isNewsMode(String query) {
        return isDefaultNewsQuery(query) || NEWS_KEYWORDS.stream().anyMatch(query::contains);
    }

    private boolean isDefaultNewsQuery(String query) {
        return DEFAULT_NEWS_QUERY.equals(query);
    }

    private String normalizeQuery(String query) {
        return StringUtils.hasText(query) ? query.trim() : DEFAULT_NEWS_QUERY;
    }

    private String asText(JsonNode node, String fieldName) {
        JsonNode fieldNode = node.path(fieldName);
        return fieldNode.isMissingNode() || fieldNode.isNull() ? "" : fieldNode.asText("");
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private String summarize(String detail) {
        if (!StringUtils.hasText(detail)) {
            return "";
        }
        String normalized = detail.replaceAll("[#*`>-]", " ").replaceAll("\n+", " ").trim();
        return normalized.length() > 120 ? normalized.substring(0, 120) + "..." : normalized;
    }

    private SmartNewsVO mockResponse(String query) {
        SmartNewsVO vo = new SmartNewsVO();
        boolean newsMode = isNewsMode(query);
        vo.setMode(newsMode ? "news" : "qa");
        vo.setResolvedQuery(query);
        vo.setTriggeredByDefaultInput(isDefaultNewsQuery(query));
        if (newsMode) {
            vo.setSummary("今日交通行业重点仍集中在 AI 监管、疲劳驾驶整治与重点营运车辆安全治理。");
            vo.setDetail("### 今日智能新闻\n\n- 全国多地继续推进 AI 驾驶监管与非现场执法联动。\n- 客货运企业对疲劳驾驶、分心驾驶的专项整治持续升温。\n- 行业对车端感知、视频留证与责任闭环的要求进一步提升。\n");
            vo.setAnswer(vo.getDetail());
            vo.setLinks(List.of(link("AI监管进入重点营运场景深水区", "#", "行业观察", "2026.05.04"), link("多地推进分心驾驶专项治理", "#", "交通资讯", "2026.05.04")));
        } else {
            vo.setSummary("当前未取得智能体实时响应，已回退到本地问答兜底。");
            vo.setDetail("当前未取得智能体实时响应，已回退到本地问答兜底。\n");
            vo.setAnswer("这是基于智能新闻代理的兜底回答：当前问题更适合走问答分支。");
            vo.setLinks(List.of());
        }
        return vo;
    }

    private SmartNewsLinkVO link(String title, String url, String source, String date) {
        SmartNewsLinkVO vo = new SmartNewsLinkVO();
        vo.setTitle(title);
        vo.setUrl(url);
        vo.setSource(source);
        vo.setDate(date);
        return vo;
    }

    private String joinUrl(String baseUrl, String path) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String suffix = path.startsWith("/") ? path : "/" + path;
        return base + suffix;
    }
}
