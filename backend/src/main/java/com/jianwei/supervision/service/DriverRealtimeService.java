package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.driver.DriverRealtimeHeartbeatRequest;
import com.jianwei.supervision.vo.driver.DriverRealtimeDetailVO;
import com.jianwei.supervision.vo.driver.DriverRealtimeSessionVO;

import java.util.List;

public interface DriverRealtimeService {
    DriverRealtimeSessionVO startDriverSession(Long userId);
    DriverRealtimeSessionVO currentDriverSession(Long userId);
    DriverRealtimeSessionVO heartbeat(Long userId, DriverRealtimeHeartbeatRequest request);
    void stopDriverSession(Long userId, String sessionId);
    List<DriverRealtimeSessionVO> activeSessions(Long viewerUserId);
    DriverRealtimeSessionVO viewerSession(Long driverId, Long viewerUserId);
    DriverRealtimeDetailVO realtimeDetail(Long driverId, Long viewerUserId);
    void syncRealtimeSessionBinding(String sessionId, Long drivingSessionId, Long userId);
    Long resolveDrivingSessionId(String sessionId, Long userId);
}
