package com.jianwei.supervision.common;

import com.jianwei.supervision.entity.ViolationRecord;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TripSafetyScoreCalculator {
    private static final Map<Integer, Double> TYPE_BASE_PENALTY = Map.of(
            1, 12.0,
            3, 7.0,
            4, 8.0
    );

    private static final Map<Integer, Double> LEVEL_FACTOR = Map.of(
            1, 1.0,
            2, 1.35,
            3, 1.8,
            4, 2.4
    );

    private TripSafetyScoreCalculator() {}

    public static double calculateScore(List<ViolationRecord> violations) {
        if (violations == null || violations.isEmpty()) {
            return 100.0;
        }
        double totalPenalty = violations.stream()
                .mapToDouble(TripSafetyScoreCalculator::eventPenalty)
                .sum();
        return round2(clamp(100.0 - totalPenalty, 0.0, 100.0));
    }

    public static Map<String, Object> buildBreakdown(List<ViolationRecord> violations) {
        Map<String, Object> result = new LinkedHashMap<>();
        double totalPenalty = violations == null ? 0.0 : violations.stream().mapToDouble(TripSafetyScoreCalculator::eventPenalty).sum();
        Map<String, Long> byType = new LinkedHashMap<>();
        if (violations != null) {
            for (ViolationRecord violation : violations) {
                byType.merge(typeLabel(violation.getViolationType()), 1L, Long::sum);
            }
        }
        result.put("score", calculateScore(violations));
        result.put("totalPenalty", round2(totalPenalty));
        result.put("violationCount", violations == null ? 0 : violations.size());
        result.put("typeCount", byType);
        result.put("formula", "score = clamp(100 - Σ(categoryPenalty × severityFactor), 0, 100)");
        return result;
    }

    private static double eventPenalty(ViolationRecord violation) {
        double base = TYPE_BASE_PENALTY.getOrDefault(violation.getViolationType(), 6.0);
        double factor = LEVEL_FACTOR.getOrDefault(violation.getDangerLevel(), 1.0);
        return round2(base * factor);
    }

    private static String typeLabel(Integer type) {
        return switch (type == null ? 0 : type) {
            case 1 -> "疲劳驾驶";
            case 3 -> "情绪异常";
            case 4 -> "分心驾驶";
            default -> "其他违规";
        };
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
