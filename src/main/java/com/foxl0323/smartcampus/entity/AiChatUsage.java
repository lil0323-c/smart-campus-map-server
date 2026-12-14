package com.foxl0323.smartcampus.entity;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AiChatUsage {

    private Long id;
    private Long userId;
    private Long sessionId;
    private Integer promptTokens;
    private Integer completionTokens;
    private LocalDateTime createdAt;
}
