package com.jianwei.supervision.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.common.TripSafetyScoreCalculator;
import com.jianwei.supervision.entity.DrivingSession;
import com.jianwei.supervision.entity.ViolationRecord;
import com.jianwei.supervision.mapper.DrivingSessionMapper;
import com.jianwei.supervision.mapper.ViolationRecordMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class TripViolationSummary {
    private final DrivingSessionMapper sessions;
    private final ViolationRecordMapper violations;

    public TripViolationSummary(DrivingSessionMapper sessions, ViolationRecordMapper violations) {
        this.sessions = sessions;
        this.violations = violations;
    }

    // 先锁行程再改违规。同一行程的并发上报、核销和结算按此顺序执行。
    @Transactional(propagation = Propagation.MANDATORY)
    public DrivingSession lockSession(Long sessionId) {
        DrivingSession session = sessions.selectOne(new LambdaQueryWrapper<DrivingSession>()
                .eq(DrivingSession::getId, sessionId)
                .eq(DrivingSession::getDeleted, 0)
                .last("FOR UPDATE"));
        if (session == null) throw new IllegalArgumentException("行程不存在");
        return session;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void refresh(DrivingSession session) {
        // 当前读可见本事务写入和排队期间刚提交的记录。计数与计分共用这一份数据。
        List<ViolationRecord> active = violations.selectList(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getSessionId, session.getId())
                .eq(ViolationRecord::getDeleted, 0)
                .orderByAsc(ViolationRecord::getStartTime)
                .last("FOR UPDATE"));
        session.setViolationCount(active.size());
        session.setSessionScore(BigDecimal.valueOf(TripSafetyScoreCalculator.calculateScore(active)));
        sessions.updateById(session);
    }

    @Transactional(rollbackFor = Exception.class)
    public void close(DrivingSession snapshot, LocalDateTime end, int streamStatus, boolean expired) {
        DrivingSession current = lockSession(snapshot.getId());
        if (current.getEndTime() != null) return;
        if (expired && !Objects.equals(snapshot.getLastStreamHeartbeatTime(), current.getLastStreamHeartbeatTime())) {
            return; // 扫描后收到新心跳，本轮不再关闭。
        }
        current.setEndTime(end);
        current.setDurationSeconds(Math.max(60, (int) Duration.between(current.getStartTime(), end).getSeconds()));
        current.setStreamOnlineStatus(streamStatus);
        current.setInferenceStatus(0);
        current.setLastStreamHeartbeatTime(end);
        refresh(current);
    }
}
