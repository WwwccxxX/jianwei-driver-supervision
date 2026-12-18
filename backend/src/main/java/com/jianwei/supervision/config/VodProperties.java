package com.jianwei.supervision.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.vod")
public class VodProperties {
    private boolean enabled = false;
    private String endpoint;
    private String region = "ap-guangzhou";
    private String secretId;
    private String secretKey;
    private String bucket;
    private String baseUrl;
    private Integer searchLimit = 20;
}
