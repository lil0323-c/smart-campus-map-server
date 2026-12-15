package com.foxl0323.smartcampus.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "AI 会话消息")
public record AiMessageResponse(
    @Schema(description = "消息ID") Long id,
    @Schema(description = "角色：user / assistant") String role,
    @Schema(description = "消息内容") String content,
    @Schema(description = "发送时间") LocalDateTime createdAt) {
}
