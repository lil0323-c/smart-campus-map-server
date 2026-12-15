package com.foxl0323.smartcampus.service;

import com.foxl0323.smartcampus.dto.auth.LoginResponse;

/**
 * 认证结果：login 部分进入 JSON 响应体，
 * rawRefreshToken 仅由 Controller 写入 HttpOnly Cookie，不对外暴露。
 */
public record AuthTokens(LoginResponse login, String rawRefreshToken) {
}
