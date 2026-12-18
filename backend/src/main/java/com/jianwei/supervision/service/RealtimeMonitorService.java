package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.ai.NormalizedInferenceEvent;
import com.jianwei.supervision.dto.ai.RealtimeInferRequest;

import java.util.List;
import java.util.Map;

public interface RealtimeMonitorService {
    Map<String, Object> inferFrame(RealtimeInferRequest request);
    List<NormalizedInferenceEvent> normalizeInferenceEvents(Map<String, Object> inferResult);
}
