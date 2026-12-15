package com.foxl0323.smartcampus.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录结果")
public record LoginResponse(
    @Schema(description = "访问令牌") String accessToken,
    @Schema(description = "令牌类型", example = "Bearer") String tokenType,
    @Schema(description = "访问令牌有效期（秒）") long expiresIn,
    @Schema(description = "用户信息") AuthUserResponse user) {
}
