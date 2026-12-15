package com.foxl0323.smartcampus.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "AI 会话信息")
public record AiSessionResponse(
    @Schema(description = "会话ID") Long id,
    @Schema(description = "会话标题") String title,
    @Schema(description = "创建时间") LocalDateTime createdAt,
    @Schema(description = "最近活跃时间") LocalDateTime updatedAt) {
}
