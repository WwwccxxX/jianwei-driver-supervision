package com.jianwei.supervision.dto.announcement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AnnouncementSaveRequest {
    @NotBlank(message = "标题不能为空")
    @Size(max = 128, message = "标题长度不能超过128")
    private String title;
    @NotBlank(message = "内容不能为空")
    private String content;
    @NotBlank(message = "类型不能为空")
    private String type;
    @Size(max = 64, message = "作者长度不能超过64")
    private String authorName;
    private Long publisherId;
    private Integer targetRole;
    private Long targetUserId;
    private Boolean pinned;
    private Integer status;
}
