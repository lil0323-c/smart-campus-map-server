package com.foxl0323.smartcampus.security;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.security.refresh-cookie")
public class RefreshCookieProperties {

    /** Cookie 名称；Controller 的 @CookieValue 默认值需与此保持一致 */
    @NotBlank
    private String name = "refresh_token";

    /** 仅 /api/auth 下的接口（refresh、logout）会携带该 Cookie */
    @NotBlank
    private String path = "/api/auth";

    /** 默认 true（安全优先）；本地 http 开发在 application-local.yml 覆盖为 false */
    private boolean secure = true;

    /** Strict：跨站请求不携带，缓解 CSRF */
    @NotBlank
    private String sameSite = "Strict";
}
