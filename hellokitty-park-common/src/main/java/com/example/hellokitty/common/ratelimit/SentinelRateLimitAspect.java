package com.example.hellokitty.common.ratelimit;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.example.hellokitty.common.error.RateLimitException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * 对标记了 {@link RateLimited} 的方法执行 Sentinel 限流保护。
 */
@Aspect
@Component
public class SentinelRateLimitAspect {

    /**
     * 方法执行前进入对应 Sentinel 资源，触发限流时抛出统一业务异常。
     */
    @Around("@annotation(rateLimited)")
    public Object around(ProceedingJoinPoint joinPoint, RateLimited rateLimited) throws Throwable {
        Entry entry = null;
        try {
            entry = SphU.entry(rateLimited.resource());
            return joinPoint.proceed();
        } catch (BlockException exception) {
            throw new RateLimitException(rateLimited.resource());
        } finally {
            if (entry != null) {
                entry.exit();
            }
        }
    }
}
