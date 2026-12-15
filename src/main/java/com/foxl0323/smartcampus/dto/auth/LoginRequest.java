package com.foxl0323.smartcampus.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "登录参数")
public record LoginRequest(
    @NotBlank(message = "用户名不能为空")
    @Schema(description = "用户名")
    String username,

    @NotBlank(message = "密码不能为空")
    @Schema(description = "密码")
    String password,

    @Pattern(regexp = "web|android|ios", message = "client 仅支持 web/android/ios")
    @Schema(description = "客户端类型：web/android/ios，不传默认 web", example = "web")
    String client) {
}
