package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.dto.ai.AiChatAskRequest;
import com.jianwei.supervision.entity.AiChatMessage;
import com.jianwei.supervision.entity.AiChatSession;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.mapper.AiChatMessageMapper;
import com.jianwei.supervision.mapper.AiChatSessionMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.service.AiChatService;
import com.jianwei.supervision.service.SmartNewsService;
import com.jianwei.supervision.vo.ai.AiChatAskResponse;
import com.jianwei.supervision.vo.ai.AiChatMessageVO;
import com.jianwei.supervision.vo.ai.AiChatSessionVO;
import com.jianwei.supervision.vo.news.SmartNewsVO;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class AiChatServiceImpl implements AiChatService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AiChatSessionMapper aiChatSessionMapper;
    private final AiChatMessageMapper aiChatMessageMapper;
    private final SysUserMapper sysUserMapper;
    private final SmartNewsService smartNewsService;

    public AiChatServiceImpl(AiChatSessionMapper aiChatSessionMapper,
                             AiChatMessageMapper aiChatMessageMapper,
                             SysUserMapper sysUserMapper,
                             @Lazy SmartNewsService smartNewsService) {
        this.aiChatSessionMapper = aiChatSessionMapper;
        this.aiChatMessageMapper = aiChatMessageMapper;
        this.sysUserMapper = sysUserMapper;
        this.smartNewsService = smartNewsService;
    }

    @Override
    public List<AiChatSessionVO> listSessions(Long userId) {
        requireUser(userId);
        return aiChatSessionMapper.selectList(new LambdaQueryWrapper<AiChatSession>()
                        .eq(AiChatSession::getUserId, userId)
                        .eq(AiChatSession::getDeleted, 0)
                        .orderByDesc(AiChatSession::getLastMessageTime)
                        .orderByDesc(AiChatSession::getId))
                .stream()
                .map(this::toSessionVO)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiChatAskResponse ask(AiChatAskRequest request, Long userId) {
        requireUser(userId);
        AiChatSession session = resolveSession(request.getSessionId(), request.getContent(), userId);
        AiChatMessage userMessage = saveMessage(session.getId(), "user", request.getContent().trim());
        String answer = getAiAnswer(request.getContent().trim());
        AiChatMessage aiMessage = saveMessage(session.getId(), "ai", answer);
        touchSession(session);
        return buildResponse(session.getId(), userMessage, aiMessage);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiChatAskResponse saveConversation(Long sessionId, String question, String answer, Long userId) {
        requireUser(userId);
        AiChatSession session = resolveSession(sessionId, question, userId);
        AiChatMessage userMessage = saveMessage(session.getId(), "user", question.trim());
        AiChatMessage aiMessage = saveMessage(session.getId(), "ai", answer.trim());
        touchSession(session);
        return buildResponse(session.getId(), userMessage, aiMessage);
    }

    private AiChatSession resolveSession(Long sessionId, String firstContent, Long userId) {
        if (sessionId != null) {
            AiChatSession session = aiChatSessionMapper.selectById(sessionId);
            if (session == null || Integer.valueOf(1).equals(session.getDeleted()) || !userId.equals(session.getUserId())) {
                throw new IllegalArgumentException("会话不存在");
            }
            return session;
        }
        AiChatSession session = new AiChatSession();
        session.setUserId(userId);
        session.setTitle(buildTitle(firstContent));
        session.setLastMessageTime(LocalDateTime.now());
        session.setDeleted(0);
        aiChatSessionMapper.insert(session);
        return session;
    }

    private AiChatAskResponse buildResponse(Long sessionId, AiChatMessage userMessage, AiChatMessage aiMessage) {
        AiChatAskResponse response = new AiChatAskResponse();
        response.setSessionId(sessionId);
        response.setUserMessage(toMessageVO(userMessage));
        response.setAiMessage(toMessageVO(aiMessage));
        return response;
    }

    private void touchSession(AiChatSession session) {
        session.setLastMessageTime(LocalDateTime.now());
        aiChatSessionMapper.updateById(session);
    }

    private AiChatSession resolveSession(AiChatAskRequest request, Long userId) {
        return resolveSession(request.getSessionId(), request.getContent(), userId);
    }

    private AiChatMessage saveMessage(Long sessionId, String role, String content) {
        AiChatMessage message = new AiChatMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setDeleted(0);
        aiChatMessageMapper.insert(message);
        return message;
    }

    private AiChatSessionVO toSessionVO(AiChatSession session) {
        AiChatSessionVO vo = new AiChatSessionVO();
        vo.setId(session.getId());
        vo.setTitle(session.getTitle());
        vo.setLastMessageTime(session.getLastMessageTime() == null ? null : session.getLastMessageTime().format(DTF));
        vo.setMessages(aiChatMessageMapper.selectList(new LambdaQueryWrapper<AiChatMessage>()
                        .eq(AiChatMessage::getSessionId, session.getId())
                        .eq(AiChatMessage::getDeleted, 0)
                        .orderByAsc(AiChatMessage::getId))
                .stream().map(this::toMessageVO).toList());
        return vo;
    }

    private AiChatMessageVO toMessageVO(AiChatMessage message) {
        return new AiChatMessageVO(message.getId(), message.getRole(), message.getContent(), message.getCreateTime() == null ? null : message.getCreateTime().format(DTF));
    }

    private SysUser requireUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new IllegalArgumentException("用户不存在");
        }
        return user;
    }

    private String buildTitle(String content) {
        String text = content == null ? "新会话" : content.trim();
        return text.length() <= 20 ? text : text.substring(0, 20);
    }

    private String buildAnswer(String question) {
        return "针对您提出的“" + question + "”，系统已为您生成结构化分析：\n\n"
                + "1. 请优先核查当前驾驶行为与最新监管要求的匹配情况；\n"
                + "2. 若问题涉及违规或风险，请结合该驾驶员最近一次违规记录与画像趋势综合判断；\n"
                + "3. 如需继续追问，我会基于本次会话历史继续回答。";
    }

    private String getAiAnswer(String question) {
        try {
            SmartNewsVO response = smartNewsService.summary(question);
            return response.getAnswer() != null ? response.getAnswer() : response.getDetail();
        } catch (Exception ex) {
            return buildAnswer(question);
        }
    }
}
