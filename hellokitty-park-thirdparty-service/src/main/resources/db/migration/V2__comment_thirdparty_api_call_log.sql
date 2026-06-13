COMMENT ON TABLE thirdparty_api_call_log IS '三方接口调用日志，记录 thirdparty-service 调用外部供应商接口的请求、响应、状态、耗时与业务关联信息。';

COMMENT ON COLUMN thirdparty_api_call_log.id IS '主键 ID。';
COMMENT ON COLUMN thirdparty_api_call_log.trace_id IS '链路追踪 ID，对应请求链路中的 x-trace-id/MDC traceId。';
COMMENT ON COLUMN thirdparty_api_call_log.vendor IS '三方供应商标识，例如 SHENDA、ZHIYOUBAO。';
COMMENT ON COLUMN thirdparty_api_call_log.operation IS '三方业务操作标识，例如下单、发码、核销状态查询等。';
COMMENT ON COLUMN thirdparty_api_call_log.endpoint IS '实际调用的三方接口地址或路径。';
COMMENT ON COLUMN thirdparty_api_call_log.http_method IS 'HTTP 请求方法，例如 GET、POST。';
COMMENT ON COLUMN thirdparty_api_call_log.business_order_no IS '业务订单号或三方业务单号，用于按订单追踪调用链路。';
COMMENT ON COLUMN thirdparty_api_call_log.request_payload IS '脱敏后的请求参数摘要，JSONB 格式。';
COMMENT ON COLUMN thirdparty_api_call_log.response_payload IS '解析后的三方响应字段摘要，JSONB 格式。';
COMMENT ON COLUMN thirdparty_api_call_log.response_body IS '脱敏后的三方原始响应正文，适用于 XML、文本或无法完整结构化的响应。';
COMMENT ON COLUMN thirdparty_api_call_log.call_status IS '调用结果状态：SUCCESS 成功，FAILED 失败。';
COMMENT ON COLUMN thirdparty_api_call_log.vendor_code IS '三方返回码或业务状态码。';
COMMENT ON COLUMN thirdparty_api_call_log.error_code IS '系统侧归一化错误码或异常类型。';
COMMENT ON COLUMN thirdparty_api_call_log.error_message IS '错误信息摘要，最大 512 字符。';
COMMENT ON COLUMN thirdparty_api_call_log.duration_ms IS '接口调用耗时，单位毫秒。';
COMMENT ON COLUMN thirdparty_api_call_log.created_at IS '日志创建时间。';
