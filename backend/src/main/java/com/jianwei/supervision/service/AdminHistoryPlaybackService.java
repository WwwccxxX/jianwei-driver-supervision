package com.jianwei.supervision.service;

import java.util.List;
import java.util.Map;

public interface AdminHistoryPlaybackService {
    List<Map<String, Object>> list(Long operatorId, String date, String risk);

    Map<String, Object> detail(Long sessionId, Long operatorId);
}
