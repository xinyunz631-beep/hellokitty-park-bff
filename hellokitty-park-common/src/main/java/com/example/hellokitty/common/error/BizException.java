package com.example.hellokitty.common.error;

/**
 * 可预期业务异常的基类。
 */
public class BizException extends RuntimeException {

    private final String code;

    public BizException(String code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 返回对外暴露的稳定业务错误码。
     */
    public String code() {
        return code;
    }
}
