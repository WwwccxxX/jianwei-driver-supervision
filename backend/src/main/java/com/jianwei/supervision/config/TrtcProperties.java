package com.jianwei.supervision.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.trtc")
public class TrtcProperties {
    private Long sdkAppId;
    private String sdkSecretKey;
    private Integer expireSeconds = 3600;
}
