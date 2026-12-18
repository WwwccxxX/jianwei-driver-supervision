package com.jianwei.supervision.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.adp")
public class AdpProperties {
    private boolean enabled;
    private String baseUrl = "https://wss.lke.cloud.tencent.com";
    private String workflowPath = "/v1/qbot/chat/sse";
    private String appKey;
    private String visitorBizId = "demo-visitor";
    private Integer streamingThrottle = 10;
    private String searchNetwork = "enable";
    private String stream = "enable";
    private String workflowStatus = "enable";
    private String tcadpUserId = "";
}
