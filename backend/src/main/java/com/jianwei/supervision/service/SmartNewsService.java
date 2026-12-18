package com.jianwei.supervision.service;

import com.jianwei.supervision.vo.news.SmartNewsVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface SmartNewsService {
    SmartNewsVO summary(String query);
    SseEmitter stream(String query, String sessionId, Long userId);
    String ping(String query);
}
