package com.jianwei.supervision.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianwei.supervision.config.AliyunSmsProperties;
import com.jianwei.supervision.service.SmsSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AliyunSmsSender implements SmsSender {

    private final AliyunSmsProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports() {
        return properties.isEnabled()
                && hasText(properties.getAccessKeyId())
                && hasText(properties.getAccessKeySecret())
                && hasText(properties.getSignName())
                && hasText(properties.getTemplateCode());
    }

    @Override
    public void sendRiskAlert(String phoneNumber, String driverName, String violationLabel, Integer score) {
        if (!supports() || !hasText(phoneNumber)) {
            return;
        }
        try {
            RestTemplate restTemplate = new RestTemplateBuilder()
                    .setConnectTimeout(Duration.ofSeconds(5))
                    .setReadTimeout(Duration.ofSeconds(10))
                    .build();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(properties.getAccessKeySecret());
            Map<String, Object> payload = Map.of(
                    "accessKeyId", properties.getAccessKeyId(),
                    "phoneNumber", phoneNumber,
                    "signName", properties.getSignName(),
                    "templateCode", properties.getTemplateCode(),
                    "templateParam", objectMapper.writeValueAsString(Map.of(
                            "driverName", driverName == null ? "驾驶员" : driverName,
                            "violationLabel", violationLabel == null ? "异常驾驶行为" : violationLabel,
                            "score", score == null ? 0 : score
                    ))
            );
            restTemplate.postForEntity(properties.getEndpoint(), new HttpEntity<>(payload, headers), String.class);
        } catch (Exception ex) {
            log.warn("Aliyun sms send failed: {}", ex.getMessage());
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
