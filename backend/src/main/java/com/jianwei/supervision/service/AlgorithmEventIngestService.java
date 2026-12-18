package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.ai.AlgorithmEventIngestRequest;

import java.util.Map;

public interface AlgorithmEventIngestService {
    Map<String, Object> ingest(AlgorithmEventIngestRequest request);
}
