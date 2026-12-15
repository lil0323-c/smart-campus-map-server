package com.foxl0323.smartcampus.service.impl;

import com.foxl0323.smartcampus.dto.auth.ChangePasswordRequest;
import com.foxl0323.smartcampus.dto.auth.LoginRequest;
import com.foxl0323.smartcampus.dto.auth.RegisterRequest;
import com.foxl0323.smartcampus.entity.AuthRefreshToken;
import com.foxl0323.smartcampus.entity.AuthUser;
import com.foxl0323.smartcampus.enums.ClientTypeEnum;
import com.foxl0323.smartcampus.enums.UserRoleEnum;
import com.foxl0323.smartcampus.enums.UserStatusEnum;
import com.foxl0323.smartcampus.exception.BusinessException;
import com.foxl0323.smartcampus.exception.EnvelopeBusinessException;
import com.foxl0323.smartcampus.exception.RefreshTokenReplayException;
import com.foxl0323.smartcampus.exception.UnauthorizedException;
import com.foxl0323.smartcampus.mapper.AuthUserMapper;
import com.foxl0323.smartcampus.security.CurrentUserProvider;
import com.foxl0323.smartcampus.security.JwtService;
import com.foxl0323.smartcampus.security.RefreshTokenService;
import com.foxl0323.smartcampus.service.AuthService;
import com.foxl0323.smartcampus.service.AuthTokens;
import com.foxl0323.smartcampus.dto.auth.AuthUserResponse;
import com.foxl0323.smartcampus.dto.auth.LoginResponse;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final AuthUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final CurrentUserProvider currentUserProvider;

    /** 注册：只创建账号，不自动登录、不签发 Token */
    @Override
    @Transactional
    public void register(RegisterRequest request) {
        String username = request.username().trim();
        if (userMapper.findByUsername(username) != null) {
            throw new BusinessException("用户名已存在");
        }

        AuthUser user = new AuthUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setNickname(StringUtils.hasText(request.nickname()) ? request.nickname().trim() : username);
        user.setRole(UserRoleEnum.USER.getCode());
        user.setStatus(UserStatusEnum.ACTIVE.getCode());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("用户名已存在");
        }
    }

    /** 用户名密码登录：校验通过后签发一对 Token；失败走信封错误（HTTP 200 + code≠200），不返回 401 */
    @Override
    @Transactional
    public AuthTokens login(LoginRequest request) {
        AuthUser user = userMapper.findByUsername(request.username().trim());
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new EnvelopeBusinessException("用户名或密码错误");
        }
        if (!Objects.equals(user.getStatus(), UserStatusEnum.ACTIVE.getCode())) {
            throw new EnvelopeBusinessException(HttpStatus.FORBIDDEN, "账号已被禁用");
        }

        // 客户端类型登录时声明一次，写入 JWT claim 与该条 refresh token 会话
        ClientTypeEnum client = ClientTypeEnum.fromCode(request.client());
        userMapper.updateLastLoginAt(user.getId(), LocalDateTime.now(ZONE));
        return buildTokens(user, client.getCode());
    }

    /**
     * 注意：本方法不能加 @Transactional。
     * validate() 检测到重放时会先吊销该用户全部 Refresh Token 再抛异常，
     * 若处于事务中，吊销会随异常回滚而失效。
     * 其后的「撤销旧令牌 + 签发新令牌」即使非原子，最坏结果也只是用户重新登录。
     */
    @Override
    public AuthTokens refresh(String rawRefreshToken) {
        AuthRefreshToken stored;
        try {
            stored = refreshTokenService.validate(rawRefreshToken);
        } catch (RefreshTokenReplayException ex) {
            // 重放确认：同时升级 token_version，让旧 Access Token 立即失效
            userMapper.incrementTokenVersion(ex.userId());
            throw new UnauthorizedException("检测到登录状态异常，已全部注销，请重新登录");
        }
        AuthUser user = userMapper.findById(stored.getUserId());
        if (user == null || !Objects.equals(user.getStatus(), UserStatusEnum.ACTIVE.getCode())) {
            throw new UnauthorizedException("登录状态无效");
        }

        // 轮换：旧 Refresh Token 立即失效，签发新的；客户端类型沿用会话记录
        refreshTokenService.revokeById(stored.getId());
        return buildTokens(user, stored.getClient());
    }

    /** 退出登录：撤销 Cookie 中的 Refresh Token（无 Cookie 时幂等成功） */
    @Override
    public void logout(String rawRefreshToken) {
        AuthUser user = currentUserProvider.currentUser();
        if (StringUtils.hasText(rawRefreshToken)) {
            refreshTokenService.revoke(rawRefreshToken, user.getId());
        }
    }

    /** 当前登录用户信息 */
    @Override
    public AuthUserResponse me() {
        return toAuthUserResponse(currentUserProvider.currentUser());
    }

    /** 修改密码：成功后撤销全部会话，所有端需重新登录；校验失败走信封错误 */
    @Override
    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        AuthUser user = currentUserProvider.currentUser();
        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new EnvelopeBusinessException("原密码错误");
        }
        if (request.oldPassword().equals(request.newPassword())) {
            throw new EnvelopeBusinessException("新密码不能与原密码相同");
        }

        userMapper.updatePassword(user.getId(), passwordEncoder.encode(request.newPassword()));
        // 撤销全部 Refresh Token，并升级 token_version 使旧 Access Token 立即失效
        userMapper.incrementTokenVersion(user.getId());
        refreshTokenService.revokeAll(user.getId());
    }

    /** 签发一对 Token：Access Token 进响应体，Refresh Token 由 Controller 写 Cookie */
    private AuthTokens buildTokens(AuthUser user, String client) {
        String accessToken = jwtService.issueAccessToken(user, client);
        String refreshToken = refreshTokenService.create(user.getId(), client);
        LoginResponse login = new LoginResponse(
            accessToken,
            "Bearer",
            jwtService.accessTokenExpiresInSeconds(),
            toAuthUserResponse(user));
        return new AuthTokens(login, refreshToken);
    }

    private AuthUserResponse toAuthUserResponse(AuthUser user) {
        return new AuthUserResponse(
            user.getId(),
            user.getUsername(),
            user.getNickname(),
            user.getAvatarUrl(),
            user.getBio(),
            user.getRole(),
            user.getStatus());
    }
}
