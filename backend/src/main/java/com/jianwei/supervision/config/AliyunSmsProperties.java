package com.jianwei.supervision.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.sms.aliyun")
public class AliyunSmsProperties {
    private boolean enabled = false;
    private String endpoint = "https://dysmsapi.aliyuncs.com";
    private String accessKeyId;
    private String accessKeySecret;
    private String signName;
    private String templateCode;
}
