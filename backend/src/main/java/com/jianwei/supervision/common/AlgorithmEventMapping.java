package com.jianwei.supervision.common;

import java.util.Map;

public final class AlgorithmEventMapping {
    public record EventMeta(String businessCategory, String code, String label, Integer violationType, Integer defaultDangerLevel) {}

    private static final Map<String, EventMeta> EVENT_MAP = Map.ofEntries(
            Map.entry("head_pose_sustained", new EventMeta("fatigue", "head_pose_sustained", "头部姿态异常保持", 1, 2)),
            Map.entry("nodding", new EventMeta("fatigue", "nodding", "点头瞌睡", 1, 3)),
            Map.entry("eyes_closed", new EventMeta("fatigue", "eyes_closed", "闭眼时间异常", 1, 3)),
            Map.entry("perclos_high", new EventMeta("fatigue", "perclos_high", "闭眼时间异常（PERCLOS过高）", 1, 3)),
            Map.entry("blink_frequent", new EventMeta("fatigue", "blink_frequent", "频繁眨眼", 1, 2)),
            Map.entry("yawn_frequent", new EventMeta("fatigue", "yawn_frequent", "频繁打哈欠", 1, 2)),
            Map.entry("smoking", new EventMeta("distraction", "smoking", "抽烟", 4, 2)),
            Map.entry("phone_use", new EventMeta("distraction", "phone_use", "使用手机", 4, 2)),
            Map.entry("drinking", new EventMeta("distraction", "drinking", "喝水", 4, 1)),
            Map.entry("eating", new EventMeta("distraction", "eating", "进食", 4, 2)),
            Map.entry("alcohol_drinking", new EventMeta("distraction", "alcohol_drinking", "喝酒", 4, 3)),
            Map.entry("negative_emotion", new EventMeta("emotion", "negative_emotion", "长时间负面情绪", 3, 3)),
            Map.entry("angry_emotion", new EventMeta("emotion", "angry_emotion", "长时间愤怒情绪", 3, 3)),
            Map.entry("excited_emotion", new EventMeta("emotion", "excited_emotion", "长时间兴奋情绪", 3, 1))
    );

    private static final Map<String, String> RAW_DETECTION_TO_CODE = Map.ofEntries(
            Map.entry("smoke", "smoking"),
            Map.entry("cell phone", "phone_use"),
            Map.entry("cup", "drinking"),
            Map.entry("bottle", "drinking"),
            Map.entry("cup / bottle", "drinking"),
            Map.entry("apple", "eating"),
            Map.entry("wine glass", "alcohol_drinking")
    );

    private static final Map<Integer, String> EMOTION_LABEL_TO_CODE = Map.of(
            2, "negative_emotion",
            3, "excited_emotion",
            4, "negative_emotion",
            5, "negative_emotion",
            6, "angry_emotion"
    );

    private AlgorithmEventMapping() {}

    public static EventMeta byCode(String code) {
        return code == null ? null : EVENT_MAP.get(code);
    }

    public static EventMeta byRawDetection(String rawDetection) {
        if (rawDetection == null) return null;
        String normalized = RAW_DETECTION_TO_CODE.get(rawDetection.trim().toLowerCase());
        return normalized == null ? null : byCode(normalized);
    }

    public static EventMeta byEmotionLabel(Integer emotionLabel) {
        if (emotionLabel == null) return null;
        String code = EMOTION_LABEL_TO_CODE.get(emotionLabel);
        return code == null ? null : byCode(code);
    }

    public static String labelByCode(String code) {
        EventMeta meta = byCode(code);
        return meta == null ? null : meta.label();
    }
}
