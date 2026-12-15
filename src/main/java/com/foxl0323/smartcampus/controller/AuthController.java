package com.foxl0323.smartcampus.controller;

import com.foxl0323.smartcampus.common.ApiResponse;
import com.foxl0323.smartcampus.dto.auth.ChangePasswordRequest;
import com.foxl0323.smartcampus.dto.auth.LoginRequest;
import com.foxl0323.smartcampus.dto.auth.RegisterRequest;
import com.foxl0323.smartcampus.exception.UnauthorizedException;
import com.foxl0323.smartcampus.security.RefreshTokenCookieService;
import com.foxl0323.smartcampus.security.annotation.RequireAuth;
import com.foxl0323.smartcampus.service.AuthService;
import com.foxl0323.smartcampus.service.AuthTokens;
import com.foxl0323.smartcampus.dto.auth.AuthUserResponse;
import com.foxl0323.smartcampus.dto.auth.LoginResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证", description = "注册、登录、刷新令牌、退出登录")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_TOKEN_COOKIE = "${app.security.refresh-cookie.name:refresh_token}";

    private final AuthService authService;
    private final RefreshTokenCookieService refreshTokenCookieService;

    @Operation(summary = "注册", description = "注册不自动登录，成功后再调用登录接口")
    @PostMapping("/register")
    public ApiResponse<Void> register(@RequestBody @Valid RegisterRequest request) {
        authService.register(request);
        return ApiResponse.success("注册成功，请登录");
    }

    @Operation(summary = "登录", description = "Refresh Token 通过 HttpOnly Cookie 下发，不在响应体中返回")
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@RequestBody @Valid LoginRequest request, HttpServletResponse response) {
        AuthTokens tokens = authService.login(request);
        refreshTokenCookieService.write(response, tokens.rawRefreshToken());
        return ApiResponse.success("登录成功", tokens.login());
    }

    @Operation(summary = "刷新访问令牌", description = "从 HttpOnly Cookie 读取 Refresh Token，轮换后写回 Cookie")
    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(
        @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken,
        HttpServletResponse response) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new UnauthorizedException("缺少刷新令牌");
        }
        AuthTokens tokens = authService.refresh(refreshToken);
        refreshTokenCookieService.write(response, tokens.rawRefreshToken());
        return ApiResponse.success("刷新成功", tokens.login());
    }

    @Operation(summary = "退出登录", description = "撤销 Cookie 中的 Refresh Token 并清除该 Cookie")
    @PostMapping("/logout")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public ApiResponse<Void> logout(
        @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken,
        HttpServletResponse response) {
        authService.logout(refreshToken);
        refreshTokenCookieService.clear(response);
        return ApiResponse.success("退出成功");
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public ApiResponse<AuthUserResponse> me() {
        return ApiResponse.success(authService.me());
    }

    @Operation(summary = "修改密码", description = "修改成功后撤销全部 Refresh Token，需要重新登录")
    @PostMapping("/change-password")
    @RequireAuth
    @SecurityRequirement(name = "BearerAuth")
    public ApiResponse<Void> changePassword(@RequestBody @Valid ChangePasswordRequest request) {
        authService.changePassword(request);
        return ApiResponse.success("密码修改成功");
    }
}
