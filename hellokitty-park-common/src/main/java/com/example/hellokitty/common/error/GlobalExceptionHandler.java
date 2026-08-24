package com.example.hellokitty.common.error;

import com.example.hellokitty.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 将 BFF 或本地 service 模块抛出的异常转换为统一接口响应。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理可预期的业务异常。
     */
    @ExceptionHandler(BizException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleBizException(BizException exception) {
        return ApiResponse.failure(exception.code(), exception.getMessage());
    }

    /**
     * 处理请求参数校验失败。
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleValidationException(Exception exception) {
        return ApiResponse.failure("VALIDATION_ERROR", exception.getMessage());
    }

    /**
     * 处理 JSON 请求体缺失、格式错误等解析失败。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleRequestBodyException(HttpMessageNotReadableException exception) {
        return ApiResponse.failure("REQUEST_BODY_INVALID", "请求体格式不正确");
    }

    /**
     * 处理 Content-Type 未按接口要求传递的请求。
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public ApiResponse<Void> handleMediaTypeException(HttpMediaTypeNotSupportedException exception) {
        return ApiResponse.failure("UNSUPPORTED_MEDIA_TYPE", "请求 Content-Type 不支持，请使用 application/json");
    }

    /**
     * 处理未预期异常，避免向客户端泄露堆栈细节。
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> handleException(Exception exception, HttpServletRequest request) {
        log.error("unhandled exception uri={}", request.getRequestURI(), exception);
        return ApiResponse.failure("INTERNAL_ERROR", request.getRequestURI() + " failed");
    }
}
