package com.foxl0323.smartcampus.security;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 负责 Refresh Token 的 HttpOnly Cookie 写入与清除。
 * 令牌本体只出现在 Cookie 中，不进入任何 JSON 响应体。
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookieService {

    private final RefreshCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    /** 写入 Refresh Token Cookie，Max-Age 与令牌有效期一致 */
    public void write(HttpServletResponse response, String rawRefreshToken) {
        ResponseCookie cookie = base(rawRefreshToken)
            .maxAge(jwtProperties.getRefreshTokenTtl())
            .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    /** 清除 Cookie：同 name/path 下发空值 + Max-Age=0，浏览器才会删除 */
    public void clear(HttpServletResponse response) {
        ResponseCookie cookie = base("").maxAge(0).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(cookieProperties.getName(), value)
            .httpOnly(true)
            .path(cookieProperties.getPath())
            .secure(cookieProperties.isSecure())
            .sameSite(cookieProperties.getSameSite());
    }
}
