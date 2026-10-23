package com.example.hellokitty.adminconfig.config;

import com.example.hellokitty.common.tracing.TraceIdConstants;
import feign.RequestInterceptor;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 后台配置服务调用内部服务时透传 traceId。
 */
@Configuration(proxyBeanMethods = false)
public class TraceIdFeignConfiguration {

    /**
     * 将当前请求 MDC 中的 traceId 写入 Feign 请求头。
     */
    @Bean
    public RequestInterceptor traceIdRequestInterceptor() {
        return template -> {
            String traceId = MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY);
            if (traceId != null && !traceId.isBlank()) {
                template.header(TraceIdConstants.TRACE_ID_HEADER, traceId);
            }
        };
    }
}
