package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.storage.AdminFileStorageProperties;
import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * 将 multipart 解析阶段的异常转换为稳定业务错误码。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class AdminFileUploadExceptionHandler {

    private final AdminFileStorageProperties properties;

    public AdminFileUploadExceptionHandler(AdminFileStorageProperties properties) {
        this.properties = properties;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleMaxUploadSize(MaxUploadSizeExceededException exception, HttpServletRequest request) {
        long maxMegabytes = properties.getMaxFileSize() / 1024L / 1024L;
        return ApiResponse.failure("ADMIN_FILE_TOO_LARGE", subject(request) + "大小不能超过 " + maxMegabytes + "MB");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleMissingPart(MissingServletRequestPartException exception, HttpServletRequest request) {
        return ApiResponse.failure("ADMIN_FILE_EMPTY", "请选择需要上传的" + subject(request));
    }

    private String subject(HttpServletRequest request) {
        if (request == null) {
            return "文件";
        }
        String requestUri = request.getRequestURI();
        if (requestUri != null && requestUri.contains("/api/admin-config/files/images")) {
            return "图片";
        }
        return "文件";
    }
}
