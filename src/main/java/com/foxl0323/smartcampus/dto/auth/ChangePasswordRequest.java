package com.foxl0323.smartcampus.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "修改密码参数")
public record ChangePasswordRequest(
    @NotBlank(message = "原密码不能为空")
    @Schema(description = "原密码")
    String oldPassword,

    @NotBlank(message = "新密码不能为空")
    @Size(min = 8, max = 64, message = "新密码长度需在 8-64 之间")
    @Schema(description = "新密码")
    String newPassword) {
}
