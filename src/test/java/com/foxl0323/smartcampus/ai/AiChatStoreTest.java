package com.foxl0323.smartcampus.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.foxl0323.smartcampus.entity.AiChatMessage;
import com.foxl0323.smartcampus.entity.AiChatSession;
import com.foxl0323.smartcampus.entity.AiChatUsage;
import com.foxl0323.smartcampus.mapper.AiChatMessageMapper;
import com.foxl0323.smartcampus.mapper.AiChatSessionMapper;
import com.foxl0323.smartcampus.mapper.AiChatUsageMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AiChatStoreTest {

    @Mock
    private AiChatSessionMapper sessionMapper;
    @Mock
    private AiChatMessageMapper messageMapper;
    @Mock
    private AiChatUsageMapper usageMapper;

    @InjectMocks
    private AiChatStore store;

    @Test
    void saveRoundPersistsBothMessagesUsageAndTouchesSession() {
        store.saveRound(1L, 7L, "问题", "回答", 10, 20);

        ArgumentCaptor<AiChatMessage> messageCaptor = ArgumentCaptor.forClass(AiChatMessage.class);
        verify(messageMapper, times(2)).insert(messageCaptor.capture());
        List<AiChatMessage> messages = messageCaptor.getAllValues();
        assertThat(messages.get(0).getRole()).isEqualTo("user");
        assertThat(messages.get(0).getContent()).isEqualTo("问题");
        assertThat(messages.get(0).getSessionId()).isEqualTo(7L);
        assertThat(messages.get(1).getRole()).isEqualTo("assistant");
        assertThat(messages.get(1).getContent()).isEqualTo("回答");
        assertThat(messages.get(1).getSessionId()).isEqualTo(7L);

        ArgumentCaptor<AiChatUsage> usageCaptor = ArgumentCaptor.forClass(AiChatUsage.class);
        verify(usageMapper).insert(usageCaptor.capture());
        AiChatUsage usage = usageCaptor.getValue();
        assertThat(usage.getUserId()).isEqualTo(1L);
        assertThat(usage.getSessionId()).isEqualTo(7L);
        assertThat(usage.getPromptTokens()).isEqualTo(10);
        assertThat(usage.getCompletionTokens()).isEqualTo(20);

        verify(sessionMapper).touch(7L);
    }

    @Test
    void createSessionAndSaveRoundCreatesSessionThenPersistsRound() {
        // 模拟 MyBatis useGeneratedKeys 回填主键
        doAnswer(invocation -> {
            AiChatSession session = invocation.getArgument(0);
            session.setId(42L);
            return 1;
        }).when(sessionMapper).insert(any(AiChatSession.class));

        Long sessionId = store.createSessionAndSaveRound(1L, "标题", "问题", "回答", 5, 6);

        assertThat(sessionId).isEqualTo(42L);
        ArgumentCaptor<AiChatSession> sessionCaptor = ArgumentCaptor.forClass(AiChatSession.class);
        verify(sessionMapper).insert(sessionCaptor.capture());
        assertThat(sessionCaptor.getValue().getUserId()).isEqualTo(1L);
        assertThat(sessionCaptor.getValue().getTitle()).isEqualTo("标题");

        ArgumentCaptor<AiChatMessage> messageCaptor = ArgumentCaptor.forClass(AiChatMessage.class);
        verify(messageMapper, times(2)).insert(messageCaptor.capture());
        assertThat(messageCaptor.getAllValues())
            .allSatisfy(m -> assertThat(m.getSessionId()).isEqualTo(42L));
    }

    @Test
    void recordFailureInsertsZeroTokenUsageAllowingNullSession() {
        store.recordFailure(1L, null);

        ArgumentCaptor<AiChatUsage> usageCaptor = ArgumentCaptor.forClass(AiChatUsage.class);
        verify(usageMapper).insert(usageCaptor.capture());
        AiChatUsage usage = usageCaptor.getValue();
        assertThat(usage.getUserId()).isEqualTo(1L);
        assertThat(usage.getSessionId()).isNull();
        assertThat(usage.getPromptTokens()).isZero();
        assertThat(usage.getCompletionTokens()).isZero();
    }
}
