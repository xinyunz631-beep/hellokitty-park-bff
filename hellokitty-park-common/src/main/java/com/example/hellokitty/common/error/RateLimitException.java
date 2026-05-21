package com.example.hellokitty.common.error;

public class RateLimitException extends BizException {

    public RateLimitException(String resource) {
        super("RATE_LIMITED", "Request was rate limited: " + resource);
    }
}
