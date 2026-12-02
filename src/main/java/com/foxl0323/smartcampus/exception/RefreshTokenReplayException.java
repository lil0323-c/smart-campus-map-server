package com.foxl0323.smartcampus.exception;

/**
 * 已轮换/撤销的 Refresh Token 被再次使用，视为盗用信号。
 * 抛出前已由 RefreshTokenService 吊销该用户全部 Refresh Token；
 * 由 AuthServiceImpl 捕获后升级 token_version 并转换为 401。
 */
public class RefreshTokenReplayException extends RuntimeException {

    private final Long userId;

    public RefreshTokenReplayException(Long userId) {
        super("refresh token replay detected, userId=" + userId);
        this.userId = userId;
    }

    public Long userId() {
        return userId;
    }
}
