package com.example.hellokitty.xxljob.shenda;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/**
 * 读取现有 H5 商城商品列表，用于同步 H5 页面展示的销量。
 */
@Component
public class H5MallSalesClient {

    private static final ParameterizedTypeReference<Map<String, Object>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final ShendaMallInventorySyncProperties properties;

    private final RestClient restClient;

    public H5MallSalesClient(ShendaMallInventorySyncProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getH5MallBaseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    public Map<String, Object> searchProducts(int viewIndex, int viewSize) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("token", "");
        form.add("keyWord", "");
        form.add("productStoreId", properties.getH5MallProductStoreId());
        form.add("prodCatalogId", properties.getH5MallProdCatalogId());
        form.add("viewIndex", String.valueOf(viewIndex));
        form.add("viewSize", String.valueOf(viewSize));
        form.add("orderBy", "");
        form.add("inStock", "");
        form.add("chargeShipping", "");
        form.add("priceLow", "");
        form.add("priceHigh", "");
        form.add("brandId", "");
        form.add("featureIds", "");
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/mobileapi/control/searchProduct")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(RESPONSE_TYPE);
            return response == null ? Map.of() : response;
        } catch (RestClientException exception) {
            throw new BizException("XXL_H5_MALL_SALES_UNAVAILABLE", "H5 商城销量接口暂不可用");
        }
    }
}
