package com.example.hellokitty.common.tracing;

/**
 * 链路追踪请求头和 MDC key。
 */
public final class TraceIdConstants {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    public static final String TRACE_ID_MDC_KEY = "traceId";

    private TraceIdConstants() {
    }
}
