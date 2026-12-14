package com.foxl0323.smartcampus.vo.ai;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "AI 对话响应")
public record AiChatVO(
    @Schema(description = "会话ID，后续消息带上它即可延续上下文") Long sessionId,
    @Schema(description = "AI 回复内容") String reply) {
}
