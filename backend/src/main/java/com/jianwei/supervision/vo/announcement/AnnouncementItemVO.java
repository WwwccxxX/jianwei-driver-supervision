package com.jianwei.supervision.vo.announcement;

import lombok.Data;

@Data
public class AnnouncementItemVO {
    private Long id;
    private String title;
    private String content;
    private String type;
    private String author;
    private String date;
    private Boolean isPinned;
    private Integer readCount;
    private Boolean isRead;
    private Long publisherId;
}
