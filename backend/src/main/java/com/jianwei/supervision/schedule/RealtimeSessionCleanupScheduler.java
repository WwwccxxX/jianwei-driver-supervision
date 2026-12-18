package com.jianwei.supervision.schedule;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.service.TripViolationSummary;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class RealtimeSessionCleanupScheduler {
    private final DrivingSessionMapper drivingSessionMapper;
    private final TripViolationSummary tripSummary;

    public RealtimeSessionCleanupScheduler(DrivingSessionMapper drivingSessionMapper,
                                           TripViolationSummary tripSummary) {
        this.drivingSessionMapper = drivingSessionMapper;
        this.tripSummary = tripSummary;
    }

    @Scheduled(fixedDelay = 60000)
    public void closeExpiredRealtimeSessions() {
        LocalDateTime now = LocalDateTime.now();
        List<DrivingSession> activeSessions = drivingSessionMapper.selectList(
                new LambdaQueryWrapper<DrivingSession>()
                        .eq(DrivingSession::getDeleted, 0)
                        .isNull(DrivingSession::getEndTime)
                        .in(DrivingSession::getStreamOnlineStatus, List.of(1, 2))
        );

        for (DrivingSession session : activeSessions) {
            if (!isExpired(session, now)) {
                continue;
            }
            closeSession(session, now);
        }
    }

    private boolean isExpired(DrivingSession session, LocalDateTime now) {
        if (session == null || session.getStartTime() == null) {
            return false;
        }
        if (session.getStartTime().toLocalDate().isBefore(now.toLocalDate())) {
            return true;
        }
        LocalDateTime lastHeartbeat = session.getLastStreamHeartbeatTime();
        if (lastHeartbeat != null) {
            return Duration.between(lastHeartbeat, now).toMinutes() >= 2;
        }
        return Duration.between(session.getStartTime(), now).toMinutes() >= 2;
    }

    private void closeSession(DrivingSession session, LocalDateTime now) {
        LocalDateTime fallbackEnd = session.getLastStreamHeartbeatTime() != null ? session.getLastStreamHeartbeatTime() : now;
        if (fallbackEnd.isBefore(session.getStartTime())) {
            fallbackEnd = session.getStartTime().plusMinutes(1);
        }
        tripSummary.close(session, fallbackEnd, 0, true);
    }
}
