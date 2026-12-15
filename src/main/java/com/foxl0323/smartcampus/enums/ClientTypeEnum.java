package com.foxl0323.smartcampus.enums;

import com.foxl0323.smartcampus.exception.BusinessException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 客户端类型。登录时由客户端声明，写入 JWT claim 与 refresh token 会话，
 * 仅用于统计/日志/通道选择，禁止作为安全决策依据（客户端自述，可伪造）。
 * 新增平台时同步 LoginRequest 的 @Pattern 校验。
 */
@Getter
@RequiredArgsConstructor
public enum ClientTypeEnum {

    WEB("web", "Web 端"),
    ANDROID("android", "Android App"),
    IOS("ios", "iOS App");

    private final String code;
    private final String desc;

    /** 未声明时按 web 处理（升级前的存量会话均为 web） */
    public static ClientTypeEnum fromCode(String code) {
        if (code == null || code.isBlank()) {
            return WEB;
        }
        for (ClientTypeEnum type : values()) {
            if (type.code.equalsIgnoreCase(code.trim())) {
                return type;
            }
        }
        throw new BusinessException("client 仅支持 web/android/ios");
    }
}
