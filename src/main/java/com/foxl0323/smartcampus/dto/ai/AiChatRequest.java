package com.foxl0323.smartcampus.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "AI 对话请求")
public record AiChatRequest(
    @Schema(description = "会话ID，不传则创建新会话", example = "1")
    Long sessionId,

    @NotBlank(message = "消息不能为空")
    @Size(max = 2000, message = "消息长度不能超过 2000 字")
    @Schema(description = "用户消息", example = "推荐一个适合自习的地方")
    String message) {
}
