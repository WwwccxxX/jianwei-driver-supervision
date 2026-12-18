package com.jianwei.supervision.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.inference")
public class InferenceProperties {
    private boolean enabled = true;
    private String baseUrl = "http://127.0.0.1:8000";
    private String inferFramePath = "/infer/frame";
    private Integer connectTimeoutMs = 5000;
    private Integer readTimeoutMs = 15000;
}
