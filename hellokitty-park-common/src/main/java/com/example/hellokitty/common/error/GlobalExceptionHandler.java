package com.example.hellokitty.common.error;

import com.example.hellokitty.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 将 BFF 或本地 service 模块抛出的异常转换为统一接口响应。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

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
     * 处理未预期异常，避免向客户端泄露堆栈细节。
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> handleException(Exception exception, HttpServletRequest request) {
        return ApiResponse.failure("INTERNAL_ERROR", request.getRequestURI() + " failed");
    }
}
