package com.jianwei.supervision.vo.violation;

import lombok.Data;

@Data
public class ViolationManageItemVO {
    private String id;
    private String driver;
    private String plate;
    private String type;
    private String level;
    private String time;
    private String duration;
    private String status;
    private String thumbnail;
    private Integer confidence;
    private String tripId;
    private String location;
    private String description;
    private Long appealId;
    private String appealReason;
    private String appealSubmitTime;
    private String videoUrl;
    private String videoStartTime;
    private String videoEndTime;
    private Integer clipStartOffsetSeconds;
    private Integer clipEndOffsetSeconds;
}
