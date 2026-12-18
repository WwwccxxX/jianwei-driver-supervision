package com.jianwei.supervision.service;

import java.util.Map;

public interface VodRecordingService {
    Map<String, Object> resolveRecording(Long sessionId, Long roomId, String tripStartTime, String tripEndTime);
    Map<String, Object> resolveRecording(Long sessionId, Long roomId, String vodFileId, String tripStartTime, String tripEndTime);
}
