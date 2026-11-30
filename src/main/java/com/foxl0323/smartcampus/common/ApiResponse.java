package com.foxl0323.smartcampus.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "统一响应体")
public record ApiResponse<T>(
    @Schema(description = "状态码，与 HTTP 状态码一致", example = "200") int code,
    @Schema(description = "提示信息", example = "操作成功") String message,
    @Schema(description = "业务数据") T data) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "操作成功", data);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data);
    }

    public static ApiResponse<Void> success(String message) {
        return new ApiResponse<>(200, message, null);
    }

    public static ApiResponse<Void> failure(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
