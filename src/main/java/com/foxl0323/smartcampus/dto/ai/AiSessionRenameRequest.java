package com.foxl0323.smartcampus.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "会话重命名请求")
public record AiSessionRenameRequest(
    @NotBlank(message = "标题不能为空")
    @Size(max = 64, message = "标题长度不能超过 64 字")
    @Schema(description = "新标题", example = "图书馆攻略")
    String title) {
}
