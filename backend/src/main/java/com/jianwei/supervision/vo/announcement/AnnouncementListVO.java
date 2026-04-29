package com.jianwei.supervision.vo.announcement;

import lombok.Data;

import java.util.List;

@Data
public class AnnouncementListVO {
    private List<AnnouncementItemVO> list;
    private Integer unreadCount;
    private Long page;
    private Long pageSize;
    private Long total;
}
