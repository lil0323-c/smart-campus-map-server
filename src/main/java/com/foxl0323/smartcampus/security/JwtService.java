package com.foxl0323.smartcampus.security;

import com.foxl0323.smartcampus.entity.AuthUser;
import com.foxl0323.smartcampus.exception.UnauthorizedException;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class JwtService {

    /** 令牌版本号 claim：与 auth_user.token_version 比对，不一致则令牌失效 */
    private static final String TOKEN_VERSION_CLAIM = "tv";

    /** 客户端类型 claim：web/android/ios，登录时声明，仅用于统计/日志，不作安全决策依据 */
    private static final String CLIENT_CLAIM = "client";

    /** 升级前签发的旧令牌没有 client claim，按 web 处理（存量会话均为 web） */
    private static final String DEFAULT_CLIENT = "web";

    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final JwtProperties properties;

    /** 签发 Access Token：携带 sub/username/tv（令牌版本号）/client（客户端类型） */
    public String issueAccessToken(AuthUser user, String client) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(properties.getIssuer())
            .subject(user.getId().toString())
            .issuedAt(now)
            .expiresAt(now.plus(properties.getAccessTokenTtl()))
            .claim("username", user.getUsername())
            .claim(TOKEN_VERSION_CLAIM, user.getTokenVersion() == null ? 0 : user.getTokenVersion())
            .claim(CLIENT_CLAIM, StringUtils.hasText(client) ? client : DEFAULT_CLIENT)
            .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** 验签并解析令牌；无效或已过期抛 401 */
    public JwtPrincipal parse(String token) {
        try {
            Jwt jwt = jwtDecoder.decode(token);
            Object tv = jwt.getClaim(TOKEN_VERSION_CLAIM);
            // 升级前签发的旧令牌没有 tv claim，按 0 处理，避免全量掉线
            int tokenVersion = tv instanceof Number number ? number.intValue() : 0;
            String client = jwt.getClaimAsString(CLIENT_CLAIM);
            return new JwtPrincipal(
                Long.valueOf(jwt.getSubject()),
                tokenVersion,
                StringUtils.hasText(client) ? client : DEFAULT_CLIENT);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedException("登录状态无效或已过期");
        }
    }

    /** Access Token 有效期（秒），用于响应体的 expiresIn 字段 */
    public long accessTokenExpiresInSeconds() {
        return properties.getAccessTokenTtl().toSeconds();
    }

    public record JwtPrincipal(Long userId, int tokenVersion, String client) {
    }
}
