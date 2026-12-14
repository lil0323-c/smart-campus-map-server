package com.foxl0323.smartcampus.ai;

import com.foxl0323.smartcampus.entity.AiChatMessage;
import com.foxl0323.smartcampus.entity.AiChatSession;
import com.foxl0323.smartcampus.exception.BusinessException;
import com.foxl0323.smartcampus.mapper.AiChatMessageMapper;
import com.foxl0323.smartcampus.mapper.AiChatSessionMapper;
import com.foxl0323.smartcampus.mapper.AiChatUsageMapper;
import com.foxl0323.smartcampus.vo.ai.AiChatVO;
import com.foxl0323.smartcampus.vo.ai.AiMessageVO;
import com.foxl0323.smartcampus.vo.ai.AiSessionVO;
import com.openai.client.OpenAIClient;
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIServiceException;
import com.openai.errors.PermissionDeniedException;
import com.openai.errors.RateLimitException;
import com.openai.errors.UnauthorizedException;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionStreamOptions;
import com.openai.models.completions.CompletionUsage;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatService {

    private final OpenAIClient openAIClient;
    private final AiProperties properties;
    private final AiRateLimitProperties rateLimitProperties;
    private final AiChatSessionMapper sessionMapper;
    private final AiChatMessageMapper messageMapper;
    private final AiChatUsageMapper usageMapper;
    private final AiChatStore aiChatStore;
    private final BurstRateLimiter burstRateLimiter;
    private final ThreadPoolTaskExecutor aiStreamExecutor;
    private final ScheduledExecutorService aiSseHeartbeatScheduler;

    /** 多轮问答：限流校验 → 拼历史上下文调用模型 → 持久化问答与用量，返回回复与会话ID */
    public AiChatVO chat(Long userId, Long sessionId, String message) {
        if (!StringUtils.hasText(properties.getApiKey())) {
            throw new BusinessException("AI 服务未配置 API Key");
        }
        checkQuota(userId);
        if (sessionId == null) {
            // 新会话：先调模型成功后再建会话，避免失败留下空会话
            ModelReply reply = callModel(null, message);
            Long newSessionId = aiChatStore.createSessionAndSaveRound(
                userId, buildTitle(message), message, reply.content(),
                reply.promptTokens(), reply.completionTokens());
            return new AiChatVO(newSessionId, reply.content());
        }
        requireOwnedSession(userId, sessionId);
        ModelReply reply = callModel(sessionId, message);
        aiChatStore.saveRound(userId, sessionId, message, reply.content(),
            reply.promptTokens(), reply.completionTokens());
        return new AiChatVO(sessionId, reply.content());
    }

    /**
     * SSE 流式问答：限流与归属校验在 Web 线程同步完成（失败直接抛异常），
     * 流式消费在 ai-stream 线程池执行。事件：delta（增量文本）→ done（sessionId）或 error（错误信息）
     */
    public SseEmitter chatStream(Long userId, Long sessionId, String message) {
        if (!StringUtils.hasText(properties.getApiKey())) {
            throw new BusinessException("AI 服务未配置 API Key");
        }
        checkQuota(userId);
        if (sessionId != null) {
            requireOwnedSession(userId, sessionId);
        }
        SseEmitter emitter = new SseEmitter(180_000L);
        aiStreamExecutor.execute(() -> doStream(userId, sessionId, message, emitter));
        return emitter;
    }

    /** 当前用户的会话列表，按最近活跃倒序 */
    public List<AiSessionVO> listSessions(Long userId) {
        return sessionMapper.findByUserId(userId).stream()
            .map(s -> new AiSessionVO(s.getId(), s.getTitle(), s.getCreatedAt(), s.getUpdatedAt()))
            .toList();
    }

    /** 会话消息列表，校验会话归属当前用户 */
    public List<AiMessageVO> listMessages(Long userId, Long sessionId) {
        requireOwnedSession(userId, sessionId);
        return messageMapper.findBySessionId(sessionId).stream()
            .map(m -> new AiMessageVO(m.getId(), m.getRole(), m.getContent(), m.getCreatedAt()))
            .toList();
    }

    /** 双层限流校验：突发窗口（内存）+ 每日次数与 token 配额（DB），在调模型前拦截 */
    private void checkQuota(Long userId) {
        if (!burstRateLimiter.tryAcquire(userId, rateLimitProperties.getPerMinute())) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试");
        }
        int todayCount = usageMapper.countTodayByUserId(userId);
        if (todayCount >= rateLimitProperties.getDailyRequests()) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                "今日对话次数已用完（上限 " + rateLimitProperties.getDailyRequests() + " 次），明天再来");
        }
        long todayTokens = usageMapper.sumTodayTokensByUserId(userId);
        if (todayTokens >= rateLimitProperties.getDailyTokens()) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                "今日额度已用完，明天再来");
        }
    }

    /** 校验会话存在且归属当前用户；不区分「不存在」与「无权」，避免暴露他人会话 */
    private AiChatSession requireOwnedSession(Long userId, Long sessionId) {
        AiChatSession session = sessionMapper.findById(sessionId);
        if (session == null || !Objects.equals(session.getUserId(), userId)) {
            throw new BusinessException("会话不存在");
        }
        return session;
    }

    /** 会话标题取首条消息前 30 字 */
    private String buildTitle(String message) {
        String trimmed = message.trim().replaceAll("\\s+", " ");
        return trimmed.length() <= 30 ? trimmed : trimmed.substring(0, 30) + "…";
    }

    /** 模型回复内容 + token 用量（部分端点不返回 usage 时兜底为 0） */
    private record ModelReply(String content, int promptTokens, int completionTokens) {
        static ModelReply of(ChatCompletion completion) {
            String content = completion.choices().stream()
                .findFirst()
                .flatMap(choice -> choice.message().content())
                .filter(StringUtils::hasText)
                .orElseThrow(() -> new BusinessException(
                    HttpStatus.SERVICE_UNAVAILABLE, "AI 服务暂无回复，请稍后重试"));
            CompletionUsage usage = completion.usage().orElse(null);
            int prompt = usage == null ? 0 : (int) usage.promptTokens();
            int completionTokens = usage == null ? 0 : (int) usage.completionTokens();
            return new ModelReply(content, prompt, completionTokens);
        }
    }

    /** 构造请求参数：系统提示词 + 最近 N 条历史（正序）+ 本次消息；非流式与流式共用 */
    private ChatCompletionCreateParams.Builder newParamsBuilder(Long sessionId, String message) {
        ChatCompletionCreateParams.Builder builder = ChatCompletionCreateParams.builder()
            .model(properties.getModel())
            .maxTokens(properties.getMaxTokens());
        if (StringUtils.hasText(properties.getSystemPrompt())) {
            builder.addSystemMessage(properties.getSystemPrompt());
        }
        if (sessionId != null) {
            List<AiChatMessage> history = messageMapper.findRecentBySessionId(
                sessionId, properties.getHistoryLimit());
            // 倒序取出后反转，按时间正序拼接
            Collections.reverse(history);
            for (AiChatMessage item : history) {
                if (AiChatStore.ROLE_ASSISTANT.equals(item.getRole())) {
                    builder.addAssistantMessage(item.getContent());
                } else {
                    builder.addUserMessage(item.getContent());
                }
            }
        }
        builder.addUserMessage(message);
        return builder;
    }

    /** 调用模型（非流式）；上游异常映射为友好错误 */
    private ModelReply callModel(Long sessionId, String message) {
        ChatCompletion completion;
        try {
            completion = openAIClient.chat().completions().create(newParamsBuilder(sessionId, message).build());
        } catch (OpenAIIoException e) {
            log.warn("AI 端点网络异常: {}", e.getMessage());
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI 服务网络异常，请稍后重试");
        } catch (RateLimitException e) {
            log.warn("AI 端点限流: {}", e.getMessage());
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI 服务请求过于频繁，请稍后重试");
        } catch (UnauthorizedException | PermissionDeniedException e) {
            // 密钥问题属服务端配置错误，不向客户端暴露细节
            log.warn("AI 端点鉴权失败: {}", e.getMessage());
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI 服务鉴权配置异常，请联系管理员");
        } catch (OpenAIServiceException e) {
            log.warn("AI 端点调用失败: status={}", e.statusCode());
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI 服务调用失败，请稍后重试");
        }
        return ModelReply.of(completion);
    }

    /** 流式消费（ai-stream 线程）：逐 chunk 推送 delta，结束后持久化并推送 done/error */
    private void doStream(Long userId, Long sessionId, String message, SseEmitter emitter) {
        // 客户端断开/超时/出错时关闭上游流，避免继续烧 token；
        // 多个回调可能并发触发，用一次性标记保证只关闭、只记录一次
        AtomicReference<StreamResponse<ChatCompletionChunk>> upstreamRef = new AtomicReference<>();
        AtomicBoolean upstreamClosed = new AtomicBoolean(false);
        Runnable cancelUpstream = () -> {
            StreamResponse<ChatCompletionChunk> upstream = upstreamRef.get();
            if (upstream != null && upstreamClosed.compareAndSet(false, true)) {
                try {
                    upstream.close();
                    log.info("SSE 连接结束，已关闭上游流");
                } catch (Exception ignored) {
                }
            }
        };
        emitter.onCompletion(cancelUpstream);
        emitter.onTimeout(cancelUpstream);
        emitter.onError(e -> cancelUpstream.run());
        // 心跳：周期性发注释行保活，防代理掐断静默连接；发送失败（客户端断开）则取消上游
        long heartbeatSeconds = properties.getSseHeartbeatSeconds();
        ScheduledFuture<?> heartbeat = aiSseHeartbeatScheduler.scheduleAtFixedRate(
            () -> {
                if (!sendQuietly(emitter, SseEmitter.event().comment("ping"))) {
                    cancelUpstream.run();
                }
            }, heartbeatSeconds, heartbeatSeconds, TimeUnit.SECONDS);
        StringBuilder accumulated = new StringBuilder();
        int promptTokens = 0;
        int completionTokens = 0;
        try {
            ChatCompletionCreateParams params = newParamsBuilder(sessionId, message)
                .streamOptions(ChatCompletionStreamOptions.builder().includeUsage(true).build())
                .build();
            try (StreamResponse<ChatCompletionChunk> stream =
                     openAIClient.chat().completions().createStreaming(params)) {
                upstreamRef.set(stream);
                var iterator = stream.stream().iterator();
                while (iterator.hasNext()) {
                    ChatCompletionChunk chunk = iterator.next();
                    if (!chunk.choices().isEmpty()) {
                        Optional<String> delta = chunk.choices().get(0).delta().content();
                        if (delta.isPresent() && !delta.get().isEmpty()) {
                            accumulated.append(delta.get());
                            if (!sendQuietly(emitter, SseEmitter.event().name("delta").data(delta.get()))) {
                                // 客户端已断开，取消上游并结束
                                cancelUpstream.run();
                                return;
                            }
                        }
                    }
                    if (chunk.usage().isPresent()) {
                        CompletionUsage usage = chunk.usage().get();
                        promptTokens = (int) usage.promptTokens();
                        completionTokens = (int) usage.completionTokens();
                    }
                }
            }
            String reply = accumulated.toString();
            if (!StringUtils.hasText(reply)) {
                sendStreamError(emitter, "AI 服务暂无回复，请稍后重试");
                return;
            }
            Long finalSessionId = persistRound(userId, sessionId, message, reply,
                promptTokens, completionTokens);
            if (!sendQuietly(emitter, SseEmitter.event().name("done").data(finalSessionId))) {
                // done 发送失败，但已落库，直接结束
                emitter.complete();
                return;
            }
            emitter.complete();
        } catch (OpenAIIoException e) {
            log.warn("AI 流式网络异常: {}", e.getMessage());
            sendStreamError(emitter, "AI 服务网络异常，请稍后重试");
        } catch (RateLimitException e) {
            log.warn("AI 流式端点限流: {}", e.getMessage());
            sendStreamError(emitter, "AI 服务请求过于频繁，请稍后重试");
        } catch (UnauthorizedException | PermissionDeniedException e) {
            log.warn("AI 流式鉴权失败: {}", e.getMessage());
            sendStreamError(emitter, "AI 服务鉴权配置异常，请联系管理员");
        } catch (OpenAIServiceException e) {
            log.warn("AI 流式调用失败: status={}", e.statusCode());
            sendStreamError(emitter, "AI 服务调用失败，请稍后重试");
        } catch (Exception e) {
            // 含上游被主动取消（客户端断开）等场景，只记录不再次发送
            log.info("AI 流式处理结束: {}", e.getMessage());
            emitter.complete();
        } finally {
            heartbeat.cancel(false);
        }
    }

    /** 持久化本轮问答并返回最终会话ID（新会话成功后才建库，不留空会话） */
    private Long persistRound(Long userId, Long sessionId, String message, String reply,
                              int promptTokens, int completionTokens) {
        if (sessionId == null) {
            return aiChatStore.createSessionAndSaveRound(
                userId, buildTitle(message), message, reply, promptTokens, completionTokens);
        }
        aiChatStore.saveRound(userId, sessionId, message, reply, promptTokens, completionTokens);
        return sessionId;
    }

    /** 推送 error 事件后正常关闭流（不用 completeWithError，避免前端收到连接级错误） */
    private void sendStreamError(SseEmitter emitter, String message) {
        sendQuietly(emitter, SseEmitter.event().name("error").data(message));
        emitter.complete();
    }

    /**
     * 同步发送 SSE 事件：心跳线程与流式消费线程可能并发写，用锁防交错。
     * 返回 false 表示客户端已断开，调用方应取消上游并结束。
     */
    private boolean sendQuietly(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        synchronized (emitter) {
            try {
                emitter.send(event);
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }
}
