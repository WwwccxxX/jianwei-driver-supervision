package com.jianwei.supervision.service.impl;

import com.jianwei.supervision.entity.*;
import com.jianwei.supervision.mapper.*;
import com.jianwei.supervision.service.*;
import java.time.LocalDateTime;
import java.util.Map;

public class Regression {
    static final ViolationRecordMapper records = new ViolationRecordMapper();
    static final DrivingSessionMapper sessions = new DrivingSessionMapper();
    static final DriverProfileMapper drivers = new DriverProfileMapper();
    static final SysUserMapper users = new SysUserMapper();
    static final VehicleInfoMapper vehicles = new VehicleInfoMapper();
    static final VideoSegmentMapper segments = new VideoSegmentMapper();
    static final LocalDateTime base = LocalDateTime.parse("2026-12-01T10:00:00");
    static final DrivingSession session = new DrivingSession();
    static final ViolationRecord event = new ViolationRecord();
    static Map<String,Object> vod = Map.of();
    static final ViolationManageServiceImpl service = new ViolationManageServiceImpl(
        records,new ViolationAppealMapper(),drivers,sessions,users,vehicles,segments,new VodRecordingService() {
          public Map<String,Object> resolveRecording(Long s, Long r, String a, String b) { return vod; }
          public Map<String,Object> resolveRecording(Long s, Long r, String f, String a, String b) { return vod; }
        },new TripViolationSummary(sessions,records));
    static int count;

    static void check(String scenario, boolean ok) {
        if (!ok) throw new AssertionError(scenario);
        System.out.printf("V%02d\t%s\tPASS%n",++count,scenario);
    }
    static boolean refused(Runnable action) {
        try {action.run();return false;} catch (IllegalArgumentException expected) {return true;}
    }
    static void segment(long id,long trip,int start,int end,String url,int deleted) {
        VideoSegment s=new VideoSegment();s.setId(id);s.setSessionId(trip);
        s.setSegmentStartTime(base.plusSeconds(start));s.setSegmentEndTime(base.plusSeconds(end));
        s.setDurationSeconds(end-start);s.setFileUrl(url);s.setDeleted(deleted);
        segments.insert(s);
    }
    static void move(int start,int seconds) {
        event.setStartTime(base.plusSeconds(start));event.setEndTime(base.plusSeconds(start+seconds));
        event.setDurationSeconds(seconds);
    }
    static boolean aligned(String url,int offset,int end,int duration) {
        var list=service.toVO(event);
        var play=service.playback(7L,1L);
        var export=service.exportClip(7L,1L);
        return url.equals(play.getVideoUrl()) && url.equals(list.getVideoUrl()) && url.equals(export.getClipUrl())
            && play.getVideoStartTime().equals(list.getVideoStartTime()) && play.getVideoEndTime().equals(list.getVideoEndTime())
            && play.getClipStartOffsetSeconds()==offset && list.getClipStartOffsetSeconds()==offset
            && play.getClipEndOffsetSeconds()==end && list.getClipEndOffsetSeconds()==end
            && play.getClipDurationSeconds()==end-offset && export.getClipDurationSeconds()==end-offset
            && play.getVideoDurationSeconds()==duration && play.getViolationId()==7L && export.getViolationId()==7L
            && play.getSessionId()==33L && play.getTripId().equals("TRIP-100033")
            && play.getTripId().equals(list.getTripId()) && "TEST-CAR-35".equals(list.getPlate());
    }
    public static void main(String[] args) {
        System.out.println("ID\tScenario\tResult");
        SysUser admin = new SysUser();admin.setId(1L);admin.setRole(1);admin.setStatus(1);admin.setDeleted(0);
        users.insert(admin);
        session.setId(33L);session.setDriverId(8L);session.setDeleted(0);
        VehicleInfo car=new VehicleInfo();car.setId(9L);car.setPlateNo("TEST-CAR-35");vehicles.insert(car);
        session.setVehicleId(car.getId());
        session.setStartTime(base);session.setEndTime(base.plusMinutes(10));session.setDurationSeconds(600);
        sessions.insert(session);
        event.setId(7L);event.setSessionId(33L);event.setDeleted(0);event.setViolationType(1);
        move(135,8);records.insert(event);
        segment(10,33,0,120,"first",0);
        segment(11,33,120,240,"second",0);
        segment(90,33,300,420,"latest",0);
        segment(91,33,121,200,"deleted",1);
        segment(92,44,122,200,"other-trip",0);
        segment(93,33,123,200,"  ",0);
        segment(94,33,124,140,"too-short",0);
        segments.selectById(94L).setDurationSeconds(5);
        check("event 135..143 belongs to second segment 120..240, offset 15..23",aligned("second",15,23,120));
        var play=service.playback(7L,1L);
        check("source timestamps differ from event timestamps",
            "2026-12-01 10:02:00".equals(play.getVideoStartTime()) && "2026-12-01 10:04:00".equals(play.getVideoEndTime())
            && "2026-12-01 10:02:15".equals(play.getViolationStartTime()) && "2026-12-01 10:02:23".equals(play.getViolationEndTime()));
        move(120,3);
        check("exact boundary belongs to next segment",aligned("second",0,3,120));
        move(118,6);
        check("event crosses segment boundary, return only 2 available seconds",aligned("first",118,120,120));
        move(240,3);
        check("gap leaves list link empty, playback and export unavailable", service.toVO(event).getVideoUrl()==null
            && refused(()->service.playback(7L,1L)) && refused(()->service.exportClip(7L,1L)));
        move(135,8);event.setEndTime(null);
        check("duration fills missing event end time",aligned("second",15,23,120));
        move(135,8);
        vod=Map.of("source","vod-first-video-fallback","videoUrl","unrelated");
        check("unmatched cloud video does not replace a matching local segment",aligned("second",15,23,120));
        vod=Map.of("source","vod-file-id","videoUrl","cloud");
        check("bound VOD uses trip origin",aligned("cloud",135,143,600));
        session.setVodFileId("https://example.invalid/whole.mp4");
        check("direct VOD link takes precedence over resolver",aligned(session.getVodFileId(),135,143,600));
        session.setPlaybackUrl("whole");
        check("session playback takes precedence, remains relative to trip start",aligned("whole",135,143,600));
        check("unknown account cannot access playback or export",refused(()->service.playback(7L,2L))
            && refused(()->service.exportClip(7L,2L)));
    }
}
