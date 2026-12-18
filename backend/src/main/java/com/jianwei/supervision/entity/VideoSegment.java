package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("video_segment")
public class VideoSegment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sessionId;
    private LocalDateTime segmentStartTime;
    private LocalDateTime segmentEndTime;
    private Integer durationSeconds;
    private String fileUrl;
    private Long fileSize;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
