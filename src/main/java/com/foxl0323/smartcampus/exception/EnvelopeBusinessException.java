package com.foxl0323.smartcampus.exception;

import org.springframework.http.HttpStatus;

/**
 * 信封业务异常：HTTP 恒为 200，错误信息只体现在响应信封中（code≠200 + message）。
 * 用于「接口本身的业务失败」（如密码错误），与登录态失效（HTTP 401）区分，
 * 避免前端拦截器将业务失败误判为会话过期。
 */
public class EnvelopeBusinessException extends BusinessException {

    public EnvelopeBusinessException(String message) {
        super(message);
    }

    public EnvelopeBusinessException(HttpStatus status, String message) {
        super(status, message);
    }
}
