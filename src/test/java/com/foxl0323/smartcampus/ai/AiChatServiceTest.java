package com.foxl0323.smartcampus.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foxl0323.smartcampus.entity.AiChatMessage;
import com.foxl0323.smartcampus.entity.AiChatSession;
import com.foxl0323.smartcampus.exception.BusinessException;
import com.foxl0323.smartcampus.mapper.AiChatMessageMapper;
import com.foxl0323.smartcampus.mapper.AiChatSessionMapper;
import com.foxl0323.smartcampus.mapper.AiChatUsageMapper;
import com.openai.client.OpenAIClient;
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIIoException;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionMessageParam;
import com.openai.models.completions.CompletionUsage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@ExtendWith(MockitoExtension.class)
class AiChatServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long SESSION_ID = 7L;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private OpenAIClient openAIClient;
    @Mock
    private AiChatSessionMapper sessionMapper;
    @Mock
    private AiChatMessageMapper messageMapper;
    @Mock
    private AiChatUsageMapper usageMapper;
    @Mock
    private AiChatStore aiChatStore;
    @Mock
    private BurstRateLimiter burstRateLimiter;
    @Mock
    private ThreadPoolTaskExecutor aiStreamExecutor;
    @Mock
    private ScheduledExecutorService aiSseHeartbeatScheduler;
    @Mock
    private ScheduledFuture<?> heartbeatFuture;

    private AiProperties properties;
    private AiRateLimitProperties rateLimitProperties;
    private AiChatService service;

    @BeforeEach
    void setUp() {
        properties = new AiProperties();
        properties.setApiKey("sk-test");
        properties.setSystemPrompt("SYS");
        rateLimitProperties = new AiRateLimitProperties();
        service = new AiChatService(openAIClient, properties, rateLimitProperties,
            sessionMapper, messageMapper, usageMapper, aiChatStore, burstRateLimiter,
            aiStreamExecutor, aiSseHeartbeatScheduler);
        // 配额默认放行；流式任务同步执行；心跳调度返回可控的 future
        lenient().when(burstRateLimiter.tryAcquire(anyLong(), anyInt())).thenReturn(true);
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(aiStreamExecutor).execute(any(Runnable.class));
        lenient().when(aiSseHeartbeatScheduler.scheduleAtFixedRate(
            any(Runnable.class), anyLong(), anyLong(), any(TimeUnit.class)))
            .thenAnswer(invocation -> heartbeatFuture);
    }

    // ---------- 上下文拼装 ----------

    @Test
    void assemblesContextWithSystemHistoryChronologicalThenCurrentMessage() {
        when(sessionMapper.findById(SESSION_ID)).thenReturn(sessionOwnedBy(USER_ID));
        // SQL 倒序返回（最新在前），Service 应反转为时间正序
        List<AiChatMessage> historyDesc = new ArrayList<>(List.of(
            message("assistant", "旧答"), message("user", "旧问2"), message("user", "旧问1")));
        when(messageMapper.findRecentBySessionId(SESSION_ID, properties.getHistoryLimit()))
            .thenReturn(historyDesc);
        stubStream(List.of());

        service.chatStream(USER_ID, SESSION_ID, "现在的问题");

        ArgumentCaptor<ChatCompletionCreateParams> captor =
            ArgumentCaptor.forClass(ChatCompletionCreateParams.class);
        verify(openAIClient.chat().completions()).createStreaming(captor.capture());
        List<ChatCompletionMessageParam> messages = captor.getValue().messages();
        assertThat(messages).hasSize(5);
        assertThat(messages.get(0).isSystem()).isTrue();
        assertThat(messages.get(0).asSystem().content().asText()).isEqualTo("SYS");
        assertThat(messages.get(1).isUser()).isTrue();
        assertThat(messages.get(1).asUser().content().asText()).isEqualTo("旧问1");
        assertThat(messages.get(2).asUser().content().asText()).isEqualTo("旧问2");
        assertThat(messages.get(3).isAssistant()).isTrue();
        assertThat(messages.get(3).asAssistant().content()).hasValueSatisfying(
            content -> assertThat(content.asText()).isEqualTo("旧答"));
        assertThat(messages.get(4).asUser().content().asText()).isEqualTo("现在的问题");
    }

    @Test
    void historyIsFetchedWithConfiguredLimit() {
        when(sessionMapper.findById(SESSION_ID)).thenReturn(sessionOwnedBy(USER_ID));
        when(messageMapper.findRecentBySessionId(anyLong(), anyInt())).thenReturn(new ArrayList<>());
        stubStream(List.of());

        service.chatStream(USER_ID, SESSION_ID, "hi");

        // 截断靠 SQL LIMIT 实现，必须携带配置的 historyLimit
        verify(messageMapper).findRecentBySessionId(SESSION_ID, 20);
    }

    // ---------- 会话归属校验 ----------

    @Test
    void rejectsWhenSessionMissingOrOwnedByAnotherUser() {
        when(sessionMapper.findById(SESSION_ID)).thenReturn(null);
        assertThatThrownBy(() -> service.chatStream(USER_ID, SESSION_ID, "hi"))
            .isInstanceOf(BusinessException.class)
            .hasMessage("会话不存在");
        assertThatThrownBy(() -> service.listMessages(USER_ID, SESSION_ID))
            .isInstanceOf(BusinessException.class)
            .hasMessage("会话不存在");

        // 存在但属于他人：同样报「不存在」，不暴露会话的存在性
        Long foreignId = 8L;
        when(sessionMapper.findById(foreignId)).thenReturn(sessionOwnedBy(2L));
        assertThatThrownBy(() -> service.chatStream(USER_ID, foreignId, "hi"))
            .isInstanceOf(BusinessException.class)
            .hasMessage("会话不存在");
    }

    // ---------- 每日配额 ----------

    @Test
    void rejectsWhenBurstLimitExceeded() {
        when(burstRateLimiter.tryAcquire(USER_ID, rateLimitProperties.getPerMinute()))
            .thenReturn(false);

        assertThatThrownBy(() -> service.chatStream(USER_ID, null, "hi"))
            .isInstanceOf(BusinessException.class)
            .satisfies(ex -> assertThat(((BusinessException) ex).getStatus())
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS))
            .hasMessageContaining("请求过于频繁");
        verify(aiStreamExecutor, never()).execute(any(Runnable.class));
    }

    @Test
    void rejectsWhenDailyRequestQuotaExhausted() {
        when(usageMapper.countTodayByUserId(USER_ID))
            .thenReturn(rateLimitProperties.getDailyRequests());

        assertThatThrownBy(() -> service.chatStream(USER_ID, null, "hi"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("今日对话次数已用完");
        verify(aiStreamExecutor, never()).execute(any(Runnable.class));
    }

    @Test
    void rejectsWhenDailyTokenQuotaExhausted() {
        when(usageMapper.countTodayByUserId(USER_ID)).thenReturn(0);
        when(usageMapper.sumTodayTokensByUserId(USER_ID))
            .thenReturn(rateLimitProperties.getDailyTokens());

        assertThatThrownBy(() -> service.chatStream(USER_ID, null, "hi"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("今日额度已用完");
        verify(aiStreamExecutor, never()).execute(any(Runnable.class));
    }

    // ---------- SSE 生命周期 ----------

    @Test
    void normalStreamSendsDeltasThenDoneAndPersistsRound() {
        stubStream(List.of(deltaChunk("你"), deltaChunk("好"), usageChunk(11, 22)));
        when(aiChatStore.createSessionAndSaveRound(
            eq(USER_ID), eq("你好地图"), eq("你好地图"), eq("你好"), eq(11), eq(22)))
            .thenReturn(99L);
        RecordingEmitter emitter = new RecordingEmitter();

        service.doStream(USER_ID, null, "你好地图", emitter);

        String events = emitter.joinedPayload();
        assertThat(events).contains("delta").contains("你").contains("好");
        assertThat(events).contains("done").contains("99");
        assertThat(emitter.completed).isTrue();
        verify(heartbeatFuture).cancel(false);
    }

    @Test
    void newSessionTitleIsFirst30CharsOfMessage() {
        String longMessage = "一二三四五六七八九十".repeat(5);
        stubStream(List.of(deltaChunk("答")));
        when(aiChatStore.createSessionAndSaveRound(
            eq(USER_ID), anyString(), eq(longMessage), anyString(), anyInt(), anyInt()))
            .thenReturn(1L);

        service.doStream(USER_ID, null, longMessage, new RecordingEmitter());

        ArgumentCaptor<String> titleCaptor = ArgumentCaptor.forClass(String.class);
        verify(aiChatStore).createSessionAndSaveRound(
            eq(USER_ID), titleCaptor.capture(), eq(longMessage), anyString(), anyInt(), anyInt());
        assertThat(titleCaptor.getValue())
            .isEqualTo("一二三四五六七八九十".repeat(3) + "…");
    }

    @Test
    void clientDisconnectClosesUpstreamAndStopsPersisting() {
        StreamResponse<ChatCompletionChunk> upstream =
            stubStream(List.of(deltaChunk("你"), deltaChunk("好")));
        SseEmitter brokenEmitter = new SseEmitter(180_000L) {
            @Override
            public void send(SseEventBuilder builder) {
                throw new IllegalStateException("客户端已断开");
            }
        };

        service.doStream(USER_ID, SESSION_ID, "hi", brokenEmitter);

        // 客户端断开：关闭上游流止损，不落库、也不算失败调用
        verify(upstream, atLeastOnce()).close();
        verify(aiChatStore, never()).saveRound(anyLong(), anyLong(), anyString(), anyString(),
            anyInt(), anyInt());
        verify(aiChatStore, never()).recordFailure(anyLong(), any());
        verify(heartbeatFuture).cancel(false);
    }

    @Test
    void upstreamFailureSendsErrorEventAndRecordsFailure() {
        when(openAIClient.chat().completions().createStreaming(any(ChatCompletionCreateParams.class)))
            .thenThrow(new OpenAIIoException("连接失败", new IOException("boom")));
        RecordingEmitter emitter = new RecordingEmitter();

        service.doStream(USER_ID, SESSION_ID, "hi", emitter);

        assertThat(emitter.joinedPayload()).contains("error").contains("网络异常");
        assertThat(emitter.completed).isTrue();
        // 失败调用落 0 token 记录，计入每日次数配额
        verify(aiChatStore).recordFailure(USER_ID, SESSION_ID);
        verify(heartbeatFuture).cancel(false);
    }

    @Test
    void emptyReplySendsErrorEventAndRecordsFailure() {
        stubStream(List.of());
        RecordingEmitter emitter = new RecordingEmitter();

        service.doStream(USER_ID, null, "hi", emitter);

        assertThat(emitter.joinedPayload()).contains("error").contains("暂无回复");
        // 新会话失败：sessionId 为空也落失败记录
        verify(aiChatStore).recordFailure(USER_ID, null);
        verify(heartbeatFuture).cancel(false);
    }

    // ---------- 测试辅助 ----------

    private static AiChatSession sessionOwnedBy(Long ownerId) {
        AiChatSession session = new AiChatSession();
        session.setId(SESSION_ID);
        session.setUserId(ownerId);
        return session;
    }

    private static AiChatMessage message(String role, String content) {
        AiChatMessage message = new AiChatMessage();
        message.setSessionId(SESSION_ID);
        message.setRole(role);
        message.setContent(content);
        return message;
    }

    @SuppressWarnings("unchecked")
    private StreamResponse<ChatCompletionChunk> stubStream(List<ChatCompletionChunk> chunks) {
        StreamResponse<ChatCompletionChunk> response = mock(StreamResponse.class);
        when(response.stream()).thenReturn(chunks.stream());
        when(openAIClient.chat().completions().createStreaming(any(ChatCompletionCreateParams.class)))
            .thenReturn(response);
        return response;
    }

    private static ChatCompletionChunk deltaChunk(String text) {
        return ChatCompletionChunk.builder()
            .id("chatcmpl-test")
            .created(1L)
            .model("deepseek-chat")
            .addChoice(ChatCompletionChunk.Choice.builder()
                .index(0)
                .delta(ChatCompletionChunk.Choice.Delta.builder().content(text).build())
                .build())
            .build();
    }

    private static ChatCompletionChunk usageChunk(int promptTokens, int completionTokens) {
        return ChatCompletionChunk.builder()
            .id("chatcmpl-test")
            .created(1L)
            .model("deepseek-chat")
            .choices(List.of())
            .usage(CompletionUsage.builder()
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .totalTokens((long) promptTokens + completionTokens)
                .build())
            .build();
    }

    /** 记录下发事件原文的 SseEmitter，便于断言事件序列 */
    private static final class RecordingEmitter extends SseEmitter {

        private final List<String> payloads = new ArrayList<>();
        private boolean completed;

        private RecordingEmitter() {
            super(180_000L);
        }

        @Override
        public void send(SseEventBuilder builder) {
            for (DataWithMediaType entry : builder.build()) {
                payloads.add(String.valueOf(entry.getData()));
            }
        }

        @Override
        public void complete() {
            completed = true;
            super.complete();
        }

        private String joinedPayload() {
            return String.join("", payloads);
        }
    }
}
