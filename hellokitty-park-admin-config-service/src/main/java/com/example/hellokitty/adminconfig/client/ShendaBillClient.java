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
 * 核销应用到 thirdparty-service 的深大单据客户端。
 */
@Component
public class ShendaBillClient {

    private static final ParameterizedTypeReference<ApiResponse<ShendaMobileApiResponse>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public ShendaBillClient(VerifierThirdPartyProperties properties) {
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

    public ShendaMobileApiResponse uploadBill(ShendaBillUploadRequest request) {
        try {
            ApiResponse<ShendaMobileApiResponse> response = restClient.post()
                    .uri("/api/thirdparty/order/shenda/bills/upload")
                    .body(request)
                    .retrieve()
                    .body(RESPONSE_TYPE);
            if (response == null || !response.success() || response.data() == null) {
                throw new BizException(
                        "ADMIN_COUPON_SHENDA_FAILED",
                        response == null ? "深大单据服务无响应" : response.message()
                );
            }
            return response.data();
        } catch (BizException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new BizException("ADMIN_COUPON_SHENDA_UNAVAILABLE", "深大单据服务暂不可用");
        }
    }
}
