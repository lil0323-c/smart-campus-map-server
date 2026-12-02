package com.foxl0323.smartcampus.vo.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录结果")
public record LoginVO(
    @Schema(description = "访问令牌") String accessToken,
    @Schema(description = "令牌类型", example = "Bearer") String tokenType,
    @Schema(description = "访问令牌有效期（秒）") long expiresIn,
    @Schema(description = "用户信息") AuthUserVO user) {
}
