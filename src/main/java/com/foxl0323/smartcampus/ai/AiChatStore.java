package com.foxl0323.smartcampus.ai;

import com.foxl0323.smartcampus.entity.AiChatMessage;
import com.foxl0323.smartcampus.entity.AiChatSession;
import com.foxl0323.smartcampus.entity.AiChatUsage;
import com.foxl0323.smartcampus.mapper.AiChatMessageMapper;
import com.foxl0323.smartcampus.mapper.AiChatSessionMapper;
import com.foxl0323.smartcampus.mapper.AiChatUsageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 对话持久化组件。独立成 Bean 是为了让 @Transactional 生效
 * （AiChatService 自调用会绕过代理），同时避免远程调用期间持有数据库连接。
 */
@Component
@RequiredArgsConstructor
public class AiChatStore {

    static final String ROLE_USER = "user";
    static final String ROLE_ASSISTANT = "assistant";

    private final AiChatSessionMapper sessionMapper;
    private final AiChatMessageMapper messageMapper;
    private final AiChatUsageMapper usageMapper;

    /** 创建新会话并持久化首轮问答与用量，返回会话ID（模型调用成功后才落库，不留空会话） */
    @Transactional
    public Long createSessionAndSaveRound(Long userId, String title,
                                          String userMessage, String assistantReply,
                                          int promptTokens, int completionTokens) {
        AiChatSession session = new AiChatSession();
        session.setUserId(userId);
        session.setTitle(title);
        sessionMapper.insert(session);
        saveRound(userId, session.getId(), userMessage, assistantReply, promptTokens, completionTokens);
        return session.getId();
    }

    /** 持久化本轮问答（用户消息 + 助手回复）与 token 用量，并刷新会话活跃时间 */
    @Transactional
    public void saveRound(Long userId, Long sessionId, String userMessage, String assistantReply,
                          int promptTokens, int completionTokens) {
        AiChatMessage userMsg = new AiChatMessage();
        userMsg.setSessionId(sessionId);
        userMsg.setRole(ROLE_USER);
        userMsg.setContent(userMessage);
        messageMapper.insert(userMsg);

        AiChatMessage assistantMsg = new AiChatMessage();
        assistantMsg.setSessionId(sessionId);
        assistantMsg.setRole(ROLE_ASSISTANT);
        assistantMsg.setContent(assistantReply);
        messageMapper.insert(assistantMsg);

        AiChatUsage usage = new AiChatUsage();
        usage.setUserId(userId);
        usage.setSessionId(sessionId);
        usage.setPromptTokens(promptTokens);
        usage.setCompletionTokens(completionTokens);
        usageMapper.insert(usage);

        sessionMapper.touch(sessionId);
    }

    /**
     * 记录一次失败调用（0 token），让每日次数配额覆盖失败请求。
     * 新会话失败时没有会话，sessionId 传 null。
     */
    @Transactional
    public void recordFailure(Long userId, Long sessionId) {
        AiChatUsage usage = new AiChatUsage();
        usage.setUserId(userId);
        usage.setSessionId(sessionId);
        usage.setPromptTokens(0);
        usage.setCompletionTokens(0);
        usageMapper.insert(usage);
    }
}
