package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @GetMapping("/ping")
    public ApiResponse<Map<String, Object>> ping() {
        Map<String, Object> data = new HashMap<>();
        data.put("service", "jianwei-supervision-backend");
        data.put("time", LocalDateTime.now().toString());
        return ApiResponse.success(data);
    }

    @GetMapping("/redis")
    public ApiResponse<Map<String, Object>> redis() {
        String key = "jianwei:test:health";
        String value = "ok@" + LocalDateTime.now();
        stringRedisTemplate.opsForValue().set(key, value, 60, TimeUnit.SECONDS);

        Map<String, Object> data = new HashMap<>();
        data.put("key", key);
        data.put("value", stringRedisTemplate.opsForValue().get(key));
        data.put("ttlSeconds", stringRedisTemplate.getExpire(key));
        return ApiResponse.success(data);
    }
}
