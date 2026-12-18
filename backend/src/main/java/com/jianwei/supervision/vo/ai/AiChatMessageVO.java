package com.jianwei.supervision.vo.ai;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiChatMessageVO {
    private Long id;
    private String role;
    private String content;
    private String createTime;
}
