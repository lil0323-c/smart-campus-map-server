package com.foxl0323.smartcampus.dto.system;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "系统连通性信息")
public record PingResponse(
    @Schema(description = "服务状态", example = "UP") String status,
    @Schema(description = "服务器时间（Asia/Shanghai）", example = "2026-11-30T15:37:06.885+08:00")
    OffsetDateTime serverTime) {
}
