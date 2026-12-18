package com.jianwei.supervision.vo.ai;

import lombok.Data;

import java.util.List;

@Data
public class AiChatSessionVO {
    private Long id;
    private String title;
    private String lastMessageTime;
    private List<AiChatMessageVO> messages;
}
