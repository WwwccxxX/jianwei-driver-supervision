package com.jianwei.supervision.service.impl;

import com.jianwei.supervision.config.VodProperties;
import com.jianwei.supervision.service.VodRecordingService;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.vod.v20180717.VodClient;
import com.tencentcloudapi.vod.v20180717.models.DescribeMediaInfosRequest;
import com.tencentcloudapi.vod.v20180717.models.MediaBasicInfo;
import com.tencentcloudapi.vod.v20180717.models.MediaInfo;
import com.tencentcloudapi.vod.v20180717.models.SearchMediaRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class VodRecordingServiceImpl implements VodRecordingService {

    private static final ZoneId TRIP_ZONE = ZoneId.of("Asia/Shanghai");
    private final VodProperties vodProperties;

    @Override
    public Map<String, Object> resolveRecording(Long sessionId, Long roomId, String tripStartTime, String tripEndTime) {
        return resolveRecording(sessionId, roomId, null, tripStartTime, tripEndTime);
    }

    @Override
    public Map<String, Object> resolveRecording(Long sessionId, Long roomId, String vodFileId, String tripStartTime, String tripEndTime) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", vodProperties.isEnabled());
        result.put("sessionId", sessionId);
        result.put("roomId", roomId);
        result.put("tripStartTime", tripStartTime);
        result.put("tripEndTime", tripEndTime);
        result.put("matched", false);
        result.put("source", "vod");
        result.put("videoUrl", null);
        result.put("fileId", null);

        if (!vodProperties.isEnabled() || blank(vodProperties.getSecretId()) || blank(vodProperties.getSecretKey())) {
            return result;
        }

        boolean byFile = !blank(vodFileId);
        // 调用方已能直接使用行程上的录像 URL，无需再检索云端。
        if (byFile && vodFileId.startsWith("http")) return result;
        Instant start = timestamp(tripStartTime);
        Instant end = timestamp(tripEndTime);
        if (!byFile && (roomId == null || start == null || end == null || !start.isBefore(end))) return result;

        try {
            Credential credential = new Credential(vodProperties.getSecretId(), vodProperties.getSecretKey());
            VodClient client = new VodClient(credential, vodProperties.getRegion());
            MediaInfo[] candidates;
            if (byFile) {
                DescribeMediaInfosRequest request = new DescribeMediaInfosRequest();
                request.setFileIds(new String[]{vodFileId});
                candidates = client.DescribeMediaInfos(request).getMediaInfoSet();
            } else {
                SearchMediaRequest request = new SearchMediaRequest();
                request.setText(roomId + "_");
                request.setStartTime(start.toString());
                request.setEndTime(end.toString());
                Integer limit = vodProperties.getSearchLimit();
                request.setLimit(limit == null || limit <= 0 ? 20L : limit.longValue());
                var response = client.SearchMedia(request);
                candidates = response.getMediaInfoSet();
                if (candidates == null || (response.getTotalCount() != null && response.getTotalCount() > candidates.length)) {
                    return result;
                }
            }

            MediaInfo media = selectRecording(candidates, vodFileId, roomId, start, end);
            if (media == null) return result;
            MediaBasicInfo basic = media.getBasicInfo();
            result.put("matched", true);
            result.put("source", byFile ? "vod-file-id" : "vod-room-time");
            result.put("fileId", media.getFileId());
            result.put("videoUrl", basic.getMediaUrl());
            result.put("fileName", basic.getName());
            result.put("createTime", basic.getCreateTime());
        } catch (TencentCloudSDKException | RuntimeException ex) {
            result.put("error", "云端录像查询失败");
        }
        return result;
    }

    private MediaInfo selectRecording(MediaInfo[] candidates, String fileId, Long roomId, Instant start, Instant end) {
        if (candidates == null) return null;
        MediaInfo match = null;
        for (MediaInfo media : candidates) {
            if (media == null || blank(media.getFileId())) continue;
            MediaBasicInfo basic = media.getBasicInfo();
            if (basic == null || blank(basic.getMediaUrl())) continue;
            if (!blank(fileId)) {
                if (fileId.equals(media.getFileId())) return media;
                continue;
            }
            if (blank(basic.getName()) || !basic.getName().startsWith(roomId + "_")) continue;
            Instant created = timestamp(basic.getCreateTime());
            if (created == null || created.isBefore(start) || !created.isBefore(end)) continue;
            // 多个文件均符合房间及时段时，等待行程绑定明确的文件编号。
            if (match != null && !match.getFileId().equals(media.getFileId())) return null;
            match = media;
        }
        return match;
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private Instant timestamp(String text) {
        if (blank(text)) return null;
        String value = text.trim().replace(' ', 'T');
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(value).atZone(TRIP_ZONE).toInstant();
            } catch (DateTimeParseException invalid) {
                return null;
            }
        }
    }
}
