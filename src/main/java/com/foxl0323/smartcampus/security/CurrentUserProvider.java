package com.foxl0323.smartcampus.security;

import com.foxl0323.smartcampus.entity.AuthUser;
import com.foxl0323.smartcampus.enums.UserRoleEnum;
import com.foxl0323.smartcampus.enums.UserStatusEnum;
import com.foxl0323.smartcampus.exception.BusinessException;
import com.foxl0323.smartcampus.exception.ForbiddenException;
import com.foxl0323.smartcampus.exception.UnauthorizedException;
import com.foxl0323.smartcampus.mapper.AuthUserMapper;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
@RequiredArgsConstructor
public class CurrentUserProvider {

    private final JwtService jwtService;
    private final AuthUserMapper userMapper;

    /** 解析当前请求用户：无令牌、验签失败、用户被禁用或令牌版本号过期均返回 empty */
    public Optional<AuthUser> optionalUser() {
        String authorization = currentAuthorization();
        if (!StringUtils.hasText(authorization)) {
            return Optional.empty();
        }
        String token = authorization.startsWith("Bearer ")
            ? authorization.substring(7).trim()
            : authorization.trim();
        if (!StringUtils.hasText(token)) {
            return Optional.empty();
        }
        try {
            JwtService.JwtPrincipal principal = jwtService.parse(token);
            AuthUser user = userMapper.findById(principal.userId());
            if (user == null || !Objects.equals(user.getStatus(), UserStatusEnum.ACTIVE.getCode())) {
                return Optional.empty();
            }
            // 令牌版本号不匹配（改密或检测到盗用后已 +1）→ 旧 Access Token 立即失效
            int userTokenVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
            if (principal.tokenVersion() != userTokenVersion) {
                return Optional.empty();
            }
            return Optional.of(user);
        } catch (BusinessException ex) {
            return Optional.empty();
        }
    }

    /** 当前登录用户，未登录抛 401 */
    public AuthUser currentUser() {
        return optionalUser().orElseThrow(() -> new UnauthorizedException("未登录或登录状态已过期"));
    }

    /** 要求当前用户为管理员，否则抛 403 */
    public void requireAdmin() {
        AuthUser user = currentUser();
        if (!isAdmin(user)) {
            throw new ForbiddenException("无权访问");
        }
    }

    /** 是否管理员（含超级管理员） */
    public boolean isAdmin(AuthUser user) {
        return Objects.equals(user.getRole(), UserRoleEnum.ADMIN.getCode())
            || Objects.equals(user.getRole(), UserRoleEnum.SUPER_ADMIN.getCode());
    }

    private String currentAuthorization() {
        ServletRequestAttributes attributes =
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        return attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
    }
}
