package com.example.hellokitty.adminconfig.client;

import com.example.hellokitty.adminconfig.config.VerifierThirdPartyProperties;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import org.slf4j.MDC;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 核销应用到 thirdparty-service 的内部客户端。
 */
@Component
public class ZhiyoubaoVerificationClient {

    private static final ParameterizedTypeReference<ApiResponse<ZhiyoubaoVerificationResult>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public ZhiyoubaoVerificationClient(VerifierThirdPartyProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    String traceId = MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY);
                    if (traceId != null && !traceId.isBlank()) {
                        request.getHeaders().set(TraceIdConstants.TRACE_ID_HEADER, traceId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    public ZhiyoubaoVerificationResult verify(String couponCode, String deviceNo) {
        try {
            ApiResponse<ZhiyoubaoVerificationResult> response = restClient.post()
                    .uri("/api/thirdparty/order/zhiyoubao/coupons/verify")
                    .body(new ZhiyoubaoVerificationRequest(couponCode, deviceNo))
                    .retrieve()
                    .body(RESPONSE_TYPE);
            if (response == null || !response.success() || response.data() == null) {
                throw new BizException(
                        "ADMIN_COUPON_THIRDPARTY_FAILED",
                        response == null ? "智游宝核销服务无响应" : response.message()
                );
            }
            return response.data();
        } catch (BizException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new BizException("ADMIN_COUPON_THIRDPARTY_UNAVAILABLE", "智游宝核销服务暂不可用");
        }
    }
}
