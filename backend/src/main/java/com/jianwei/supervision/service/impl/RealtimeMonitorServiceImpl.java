package com.jianwei.supervision.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianwei.supervision.common.ConfidenceScale;
import com.jianwei.supervision.config.InferenceProperties;
import com.jianwei.supervision.dto.ai.NormalizedInferenceEvent;
import com.jianwei.supervision.dto.ai.RealtimeInferRequest;
import com.jianwei.supervision.service.RealtimeMonitorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimeMonitorServiceImpl implements RealtimeMonitorService {

    private final InferenceProperties inferenceProperties;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> inferFrame(RealtimeInferRequest request) {
        if (!inferenceProperties.isEnabled()) {
            return Collections.singletonMap("message", "inference-service disabled");
        }

        RestTemplate restTemplate = new RestTemplateBuilder()
                .setConnectTimeout(Duration.ofMillis(inferenceProperties.getConnectTimeoutMs()))
                .setReadTimeout(Duration.ofMillis(inferenceProperties.getReadTimeoutMs()))
                .build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<RealtimeInferRequest> entity = new HttpEntity<>(request, headers);

        String url = inferenceProperties.getBaseUrl() + inferenceProperties.getInferFramePath();
        ResponseEntity<String> response;
        try {
            response = restTemplate.postForEntity(url, entity, String.class);
        } catch (RestClientException ex) {
            log.error("Call inference service failed, url={} message={}", url, ex.getMessage(), ex);
            throw new IllegalStateException("推理服务连接失败：" + (ex.getMessage() == null ? "unknown error" : ex.getMessage()));
        }
        try {
            Map<String, Object> body = objectMapper.readValue(response.getBody(), new TypeReference<>() {});
            Object data = body.get("data");
            Map<String, Object> result;
            if (data instanceof Map<?, ?> dataMap) {
                result = new HashMap<>((Map<String, Object>) dataMap);
            } else {
                result = new HashMap<>(body);
            }
            List<Map<String, Object>> violations = castViolations(result.get("violations"));
            enrichViolationsWithAudio(violations);
            result.put("violations", violations);
            result.put("violationSummary", summarizeViolations(violations));
            result.put("normalizedEvents", normalizeInferenceEvents(result));
            result.put("hasViolation", hasActualViolation(violations));
            return result;
        } catch (Exception ex) {
            log.error("Parse inference response failed", ex);
            throw new IllegalStateException("解析推理服务响应失败");
        }
    }

    @Override
    public List<NormalizedInferenceEvent> normalizeInferenceEvents(Map<String, Object> inferResult) {
        Object violationsObj = inferResult.get("violations");
        if (!(violationsObj instanceof List<?> violations)) {
            return List.of();
        }
        List<NormalizedInferenceEvent> events = violations.stream()
                .filter(Map.class::isInstance)
                .map(item -> (Map<String, Object>) item)
                .filter(this::isActualViolation)
                .map(this::toNormalizedEvent)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        applyOverallDangerPromotion(events);
        return events;
    }

    private List<Map<String, Object>> castViolations(Object violationsObj) {
        if (!(violationsObj instanceof List<?> violations)) {
            return new java.util.ArrayList<>();
        }
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Object item : violations) {
            if (item instanceof Map<?, ?> map) {
                result.add(standardizeViolation(new HashMap<>((Map<String, Object>) map)));
            }
        }
        return result;
    }

    private void enrichViolationsWithAudio(List<Map<String, Object>> violations) {
        for (Map<String, Object> item : violations) {
            if (!isActualViolation(item)) {
                item.remove("audioUrl");
                continue;
            }
            String category = asString(item.get("category"));
            String type = asString(item.get("type"));
            String label = asString(item.get("label"));
            String level = asString(item.get("level"));
            String audioFileName = resolveAudioFileName(category, type, label, level);
            if (audioFileName != null) {
                item.put("audioUrl", "/audio/" + audioFileName);
            }
        }
    }

    private Map<String, Object> summarizeViolations(List<Map<String, Object>> violations) {
        if (violations == null || violations.isEmpty()) {
            return Map.of(
                    "overallLevel", "正常",
                    "severeCount", 0,
                    "mildCount", 0,
                    "fatigueCount", 0,
                    "distractionCount", 0,
                    "emotionCount", 0
            );
        }
        int severeCount = 0;
        int mildCount = 0;
        int highestLevel = 0;
        int fatigueCount = 0;
        int distractionCount = 0;
        int emotionCount = 0;
        for (Map<String, Object> item : violations) {
            Integer level = resolveDangerLevel(asString(item.get("level")));
            if (level == null) {
                continue;
            }
            highestLevel = Math.max(highestLevel, level);
            String category = String.valueOf(item.getOrDefault("category", ""));
            if (level >= 3) {
                severeCount++;
            } else {
                mildCount++;
            }
            switch (category) {
                case "fatigue" -> fatigueCount++;
                case "distraction" -> distractionCount++;
                case "emotion" -> emotionCount++;
                default -> {
                }
            }
        }

        String overallLevel;
        if (highestLevel == 4 || severeCount > 1) {
            overallLevel = "极度严重";
        } else if (severeCount == 1) {
            overallLevel = "严重";
        } else if (highestLevel == 2 || mildCount >= 2) {
            overallLevel = "中度";
        } else if (mildCount == 1) {
            overallLevel = "轻度";
        } else {
            overallLevel = "正常";
        }
        return Map.of(
                "overallLevel", overallLevel,
                "severeCount", severeCount,
                "mildCount", mildCount,
                "fatigueCount", fatigueCount,
                "distractionCount", distractionCount,
                "emotionCount", emotionCount
        );
    }

    private boolean hasActualViolation(List<Map<String, Object>> violations) {
        return violations != null && violations.stream().anyMatch(this::isActualViolation);
    }

    private boolean isActualViolation(Map<String, Object> item) {
        return resolveDangerLevel(asString(item.get("level"))) != null;
    }

    private void applyOverallDangerPromotion(List<NormalizedInferenceEvent> events) {
        long severeCount = events.stream().filter(event -> Integer.valueOf(3).equals(event.getDangerLevel()) || Integer.valueOf(4).equals(event.getDangerLevel())).count();
        long mildOrMediumCount = events.stream().filter(event -> Integer.valueOf(1).equals(event.getDangerLevel()) || Integer.valueOf(2).equals(event.getDangerLevel())).count();
        if (severeCount > 1) {
            events.forEach(event -> {
                if (event.getDangerLevel() != null && event.getDangerLevel() >= 3) {
                    event.setDangerLevel(4);
                    event.setLevel("极度严重");
                }
            });
            return;
        }
        if (mildOrMediumCount >= 2) {
            events.forEach(event -> {
                if (Integer.valueOf(1).equals(event.getDangerLevel()) || Integer.valueOf(2).equals(event.getDangerLevel())) {
                    event.setDangerLevel(2);
                    event.setLevel("中度");
                }
            });
        }
    }

    private NormalizedInferenceEvent toNormalizedEvent(Map<String, Object> item) {
        String category = asString(item.get("category"));
        String type = asString(item.get("type"));
        String label = asString(item.get("label"));
        String level = standardLevel(asString(item.get("level")));
        NormalizedInferenceEvent event = new NormalizedInferenceEvent();
        event.setCategory(category);
        event.setLevel(level);
        event.setDangerLevel(resolveDangerLevel(level));
        event.setRawType(type);
        event.setRawLabel(label);
        event.setConfidence(ConfidenceScale.fromInference(item.get("confidence")));
        event.setRemark(asString(item.get("remark")));
        event.setEventCode(resolveEventCode(category, type, label));
        return event.getEventCode() == null ? null : event;
    }

    private String resolveEventCode(String category, String type, String label) {
        String source = ((type == null ? "" : type) + " " + (label == null ? "" : label)).toLowerCase();
        if (source.contains("perclos")) return "perclos_high";
        if (source.contains("eyes_closed") || source.contains("闭眼时间") || source.contains("闭眼过长")) return "perclos_high";
        if (source.contains("blink") || source.contains("眨眼")) return "blink_frequent";
        if (source.contains("yawn") || source.contains("哈欠")) return "yawn_frequent";
        if (source.contains("head_pose") || source.contains("头部姿态") || source.contains("姿态异常")) return "head_pose_sustained";
        if (source.contains("nodding") || source.contains("点头")) return "head_pose_sustained";
        if (source.contains("fatigue_monitor") || source.contains("fatigue")) return "perclos_high";
        if (source.contains("cell phone") || source.contains("phone") || source.contains("手机")) return "phone_use";
        if (source.contains("smoke") || source.contains("抽烟") || source.contains("smoking")) return "smoking";
        if (source.contains("wine glass") || source.contains("alcohol") || source.contains("酒")) return "alcohol_drinking";
        if (source.contains("bottle") || source.contains("cup") || source.contains("drink") || source.contains("喝水")) return "drinking";
        if (source.contains("apple") || source.contains("eat") || source.contains("进食")) return "eating";
        if (source.contains("angry") || source.contains("愤怒")) return "angry_emotion";
        if (source.contains("negative") || source.contains("消极") || source.contains("负面")
                || source.contains("sad") || source.contains("fear") || source.contains("disgust")) return "negative_emotion";
        if (source.contains("excited") || source.contains("surprise") || source.contains("兴奋")) return "excited_emotion";
        if ("fatigue".equalsIgnoreCase(category)) return "perclos_high";
        return null;
    }

    // 疲劳引擎使用独立分级，统一后再参与同帧合并、语音选择和风险汇总。
    private String standardLevel(String level) {
        String value = level == null ? "" : level.trim();
        return switch (value) {
            case "预警", "轻度疲劳" -> "轻度";
            case "疲劳" -> "中度";
            case "严重疲劳" -> "严重";
            default -> value;
        };
    }

    private Map<String, Object> standardizeViolation(Map<String, Object> item) {
        if ("fatigue".equalsIgnoreCase(asString(item.get("category")))) {
            String level = standardLevel(asString(item.get("level")));
            item.put("level", level);
            item.put("status", switch (level) {
                case "轻度" -> "轻微疲劳";
                case "中度" -> "疲劳";
                case "严重", "极度严重" -> "严重疲劳";
                default -> "正常";
            });
        }
        return item;
    }

    private Integer resolveDangerLevel(String level) {
        return switch (standardLevel(level)) {
            case "轻度" -> 1;
            case "中度" -> 2;
            case "严重" -> 3;
            case "极度严重" -> 4;
            default -> null;
        };
    }

    private String resolveAudioFileName(String category, String type, String label, String level) {
        String severity = resolveSeverity(level);
        String normalizedType = ((type == null ? "" : type) + " " + (label == null ? "" : label)).toLowerCase();
        if ("fatigue".equalsIgnoreCase(category)) {
            if (normalizedType.contains("perclos") || normalizedType.contains("闭眼") || normalizedType.contains("eyes_closed")) return "fatigue_perclos_" + severity + ".mp3";
            if (normalizedType.contains("blink") || normalizedType.contains("眨眼")) return "fatigue_blink_" + severity + ".mp3";
            if (normalizedType.contains("yawn") || normalizedType.contains("哈欠")) return "fatigue_yawn_" + severity + ".mp3";
            if (normalizedType.contains("head_pose") || normalizedType.contains("头部")) return "fatigue_head_pose_" + severity + ".mp3";
            if (normalizedType.contains("nodding") || normalizedType.contains("点头")) return "fatigue_nodding_" + severity + ".mp3";
            return "fatigue_perclos_" + severity + ".mp3";
        }
        if ("distraction".equalsIgnoreCase(category)) {
            if (normalizedType.contains("cell phone") || normalizedType.contains("phone") || normalizedType.contains("手机")) return "distraction_phone_" + severity + ".mp3";
            if (normalizedType.contains("smoke") || normalizedType.contains("抽烟") || normalizedType.contains("smoking")) return "distraction_smoking_" + severity + ".mp3";
            if (normalizedType.contains("wine glass") || normalizedType.contains("alcohol") || normalizedType.contains("酒")) return "distraction_alcohol_severe.mp3";
            if (normalizedType.contains("bottle") || normalizedType.contains("cup") || normalizedType.contains("drink") || normalizedType.contains("喝水")) return "distraction_drinking_" + severity + ".mp3";
            if (normalizedType.contains("apple") || normalizedType.contains("eat") || normalizedType.contains("进食")) return "distraction_eating_" + severity + ".mp3";
            return null;
        }
        if ("emotion".equalsIgnoreCase(category)) {
            if (normalizedType.contains("angry") || normalizedType.contains("愤怒")) return "emotion_angry_" + severity + ".mp3";
            if (normalizedType.contains("excited") || normalizedType.contains("surprise") || normalizedType.contains("兴奋")) return "emotion_excited_" + severity + ".mp3";
            return "emotion_negative_" + severity + ".mp3";
        }
        return null;
    }

    private String resolveSeverity(String level) {
        Integer danger = resolveDangerLevel(level);
        return danger != null && danger >= 3 ? "severe" : "mild";
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

}
