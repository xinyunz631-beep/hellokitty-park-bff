package com.example.hellokitty.common.api;

/**
 * BFF 接口统一返回体。
 */
public record ApiResponse<T>(boolean success, String code, String message, T data) {

    /**
     * 创建成功响应，并携带业务数据。
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, "OK", "success", data);
    }

    /**
     * 创建失败响应，并携带稳定错误码。
     */
    public static <T> ApiResponse<T> failure(String code, String message) {
        return new ApiResponse<>(false, code, message, null);
    }
}
