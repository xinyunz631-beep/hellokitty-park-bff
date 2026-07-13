package com.example.hellokitty.thirdparty.service.pos;

import com.example.hellokitty.common.error.BizException;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PosMemberClientExceptionTranslatorTest {

    private final PosMemberClientExceptionTranslator translator = new PosMemberClientExceptionTranslator(
            JsonMapper.builder().findAndAddModules().build()
    );

    @Test
    void shouldRestoreMemberBusinessErrorFromWrappedFeignResponse() {
        FeignException feignException = feignBadRequest(
                "{\"success\":false,\"code\":\"CRM_MEMBER_CODE_EXPIRED\","
                        + "\"message\":\"会员码已过期，请刷新会员码后重试\",\"data\":null}"
        );

        RuntimeException translated = translator.translate(new IllegalStateException("No fallback available", feignException));

        assertThat(translated).isInstanceOf(BizException.class);
        BizException bizException = (BizException) translated;
        assertThat(bizException.code()).isEqualTo("CRM_MEMBER_CODE_EXPIRED");
        assertThat(bizException.getMessage()).isEqualTo("会员码已过期，请刷新会员码后重试");
    }

    @Test
    void shouldKeepOriginalExceptionWhenFeignBodyIsNotBusinessJson() {
        IllegalStateException wrapper = new IllegalStateException("No fallback available", feignBadRequest("bad-body"));

        assertThat(translator.translate(wrapper)).isSameAs(wrapper);
    }

    private FeignException feignBadRequest(String body) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "http://member-service/api/member/crm/member-code/resolve",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response response = Response.builder()
                .request(request)
                .status(400)
                .reason("Bad Request")
                .headers(Map.of("Content-Type", java.util.List.of("application/json")))
                .body(body, StandardCharsets.UTF_8)
                .build();
        return FeignException.errorStatus("resolveMemberCode", response);
    }
}
