package com.jianwei.supervision.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.glm")
public class GlmProperties {
    private boolean enabled = true;
    private String baseUrl = "https://open.bigmodel.cn";
    private String chatPath = "/api/paas/v4/chat/completions";
    private String apiKey = "";
    private String model = "GLM-4.7-Flash";
    private Integer maxTokens = 2048;
    private Double temperature = 0.3;
}
