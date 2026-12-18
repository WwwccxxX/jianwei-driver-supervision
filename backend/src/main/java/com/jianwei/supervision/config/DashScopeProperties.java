package com.jianwei.supervision.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.dashscope")
public class DashScopeProperties {
    private boolean enabled = true;
    private String baseUrl = "https://dashscope.aliyuncs.com";
    private String chatPath = "/compatible-mode/v1/chat/completions";
    private String apiKey = "";
    private Integer maxTokens = 2048;
    private Double temperature = 0.3;
}
