package com.jianwei.supervision.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class ConfidenceScale {
    private ConfidenceScale() {}

    // 模型输出为概率，兼容已换算为百分数的推理服务。
    public static int fromInference(Object value) {
        if (value == null) return 93;
        try {
            BigDecimal number = new BigDecimal(value.toString().trim());
            if (number.signum() < 0 || number.compareTo(BigDecimal.valueOf(100)) > 0) return 93;
            BigDecimal percent = number.compareTo(BigDecimal.ONE) <= 0 ? number.movePointRight(2) : number;
            return percent.setScale(0, RoundingMode.HALF_UP).intValueExact();
        } catch (NumberFormatException | ArithmeticException ex) {
            return 93;
        }
    }

    // 客户端请求已是百分制，1 表示 1%，只在持久化前转换一次。
    public static BigDecimal forStorage(Integer percent) {
        if (percent == null) percent = 95;
        if (percent < 0 || percent > 100) throw new IllegalArgumentException("置信度应在 0 至 100 之间");
        return BigDecimal.valueOf(percent, 2);
    }
}
