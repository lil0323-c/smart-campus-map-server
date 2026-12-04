package com.foxl0323.smartcampus.security;

import com.foxl0323.smartcampus.entity.AuthRefreshToken;
import com.foxl0323.smartcampus.exception.RefreshTokenReplayException;
import com.foxl0323.smartcampus.exception.UnauthorizedException;
import com.foxl0323.smartcampus.mapper.AuthRefreshTokenMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 撤销原因：正常轮换 */
    public static final String REASON_ROTATED = "rotated";
    /** 撤销原因：主动登出 */
    public static final String REASON_LOGOUT = "logout";
    /** 撤销原因：安全事件（改密、重放检测、管理员操作） */
    public static final String REASON_SECURITY = "security";

    /**
     * 轮换宽限期：前端并发/重试会让多个 refresh 携带同一个旧 token 到达，
     * 宽限期内的重放视为并发冲突而非盗用，不触发全端吊销
     */
    private static final Duration ROTATION_GRACE = Duration.ofSeconds(10);

    private final AuthRefreshTokenMapper refreshTokenMapper;
    private final JwtProperties properties;

    /** 创建会话：生成随机令牌，哈希落库，原始令牌仅返回这一次 */
    public String create(Long userId, String client) {
        String rawToken = generateRawToken();
        AuthRefreshToken token = new AuthRefreshToken();
        token.setUserId(userId);
        token.setClient(client);
        token.setTokenHash(hash(rawToken));
        token.setExpiresAt(LocalDateTime.now(ZONE).plus(properties.getRefreshTokenTtl()));
        refreshTokenMapper.insert(token);
        return rawToken;
    }

    /** 校验令牌有效性；已撤销的按撤销原因分流（见 handleRevoked） */
    public AuthRefreshToken validate(String rawToken) {
        AuthRefreshToken token = refreshTokenMapper.findByHash(hash(rawToken));
        LocalDateTime now = LocalDateTime.now(ZONE);
        if (token == null || !token.getExpiresAt().isAfter(now)) {
            throw new UnauthorizedException("刷新令牌无效或已过期");
        }
        if (token.getRevokedAt() != null) {
            handleRevoked(token, now);
        }
        return token;
    }

    /** 撤销当前用户的指定令牌（主动登出） */
    public void revoke(String rawToken, Long userId) {
        AuthRefreshToken token = refreshTokenMapper.findByHash(hash(rawToken));
        if (token != null && token.getUserId().equals(userId) && token.getRevokedAt() == null) {
            refreshTokenMapper.revokeById(token.getId(), LocalDateTime.now(ZONE), REASON_LOGOUT);
        }
    }

    /** 轮换：旧令牌标记为已轮换 */
    public void revokeById(Long id) {
        refreshTokenMapper.revokeById(id, LocalDateTime.now(ZONE), REASON_ROTATED);
    }

    /** 安全事件：吊销该用户全部令牌 */
    public void revokeAll(Long userId) {
        refreshTokenMapper.revokeAllByUserId(userId, LocalDateTime.now(ZONE), REASON_SECURITY);
    }

    /** 已撤销令牌的分流：logout 提示登出、宽限期内 rotated 提示重试，其余视为盗用全端吊销 */
    private void handleRevoked(AuthRefreshToken token, LocalDateTime now) {
        String reason = token.getRevokedReason();
        if (REASON_LOGOUT.equals(reason)) {
            // 主动登出后的重放：明确告知，不株连其他会话
            throw new UnauthorizedException("登录状态已退出，请重新登录");
        }
        if (REASON_ROTATED.equals(reason)
            && token.getRevokedAt().isAfter(now.minus(ROTATION_GRACE))) {
            // 宽限期内的轮换重放 = 并发/重试冲突，提示重试，不触发安全吊销
            throw new UnauthorizedException("登录状态刷新中，请稍后重试");
        }
        // 其余情况（安全吊销、超宽限期的轮换重放、升级前无原因的旧数据）视为盗用信号：
        // 吊销该用户全部 Refresh Token。调用方（refresh）不能处于事务中，
        // 否则这里的吊销会随异常回滚而失效。
        revokeAll(token.getUserId());
        throw new RefreshTokenReplayException(token.getUserId());
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }
}
