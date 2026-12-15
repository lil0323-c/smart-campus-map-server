package com.foxl0323.smartcampus.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "注册参数")
public record RegisterRequest(
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 50, message = "用户名长度需在 3-50 之间")
    @Schema(description = "用户名")
    String username,

    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 64, message = "密码长度需在 8-64 之间")
    @Schema(description = "密码")
    String password,

    @Size(max = 50, message = "昵称长度不能超过 50")
    @Schema(description = "昵称，未填时使用用户名")
    String nickname) {
}
