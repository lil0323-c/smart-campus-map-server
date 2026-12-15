package com.foxl0323.smartcampus.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录用户信息")
public record AuthUserResponse(
    @Schema(description = "用户 ID") Long id,
    @Schema(description = "用户名") String username,
    @Schema(description = "昵称") String nickname,
    @Schema(description = "头像 URL") String avatarUrl,
    @Schema(description = "个人简介") String bio,
    @Schema(description = "角色：1-普通用户, 2-管理员, 3-超级管理员") Integer role,
    @Schema(description = "状态：0-禁用, 1-正常") Integer status) {
}
