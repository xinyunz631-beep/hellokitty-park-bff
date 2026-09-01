package com.example.hellokitty.bff.controller.crm;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.mall.BffMallFavoriteService;
import com.example.hellokitty.bff.miniprogram.MiniProgramIdentityClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneCredential;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneNumber;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffCrmControllerTest {

    @Test
    void legacyBindShouldExchangeWechatPhoneCodeOnServer() {
        MemberClient memberClient = mock(MemberClient.class);
        MiniProgramIdentityClient identityClient = mock(MiniProgramIdentityClient.class);
        BffMallFavoriteService favoriteService = mock(BffMallFavoriteService.class);
        AuthenticatedUser user = new AuthenticatedUser(
                "HKP-SESSION-LEGACY-BIND",
                MiniProgramPlatform.WECHAT,
                "HKP-OPENID-LEGACY-BIND",
                "wx72b9e08ce45d3e79",
                "HKP-TOKEN-LEGACY-BIND",
                Instant.now().plusSeconds(3600)
        );
        when(identityClient.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx72b9e08ce45d3e79",
                new MiniProgramPhoneCredential("hkp-phone-code", null, null, null, null)
        )).thenReturn(new MiniProgramPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx72b9e08ce45d3e79",
                "13451896732",
                "13451896732",
                "86"
        ));
        when(memberClient.bindLegacyMember(any(CrmLegacyMemberBindRequest.class))).thenReturn(ApiResponse.ok(
                new CrmLegacyMemberBindView(
                        "HKP-MEMBER-001",
                        "HKP-LEGACY-001",
                        "13451896732",
                        true,
                        "绑定成功",
                        OffsetDateTime.parse("2026-07-01T13:40:00+08:00")
                )
        ));

        BffCrmController controller = new BffCrmController(
                memberClient,
                favoriteService,
                identityClient,
                JsonMapper.builder().findAndAddModules().build()
        );

        var response = controller.bindLegacyMember(
                user,
                new BffCrmController.CrmLegacyBindSubmitRequest("hkp-phone-code", null, null, null, null)
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().phone()).isEqualTo("13451896732");
        verify(memberClient).bindLegacyMember(new CrmLegacyMemberBindRequest(
                new com.example.hellokitty.common.crm.CrmMemberIdentity(
                        "WECHAT",
                        "wx72b9e08ce45d3e79",
                        "HKP-OPENID-LEGACY-BIND"
                ),
                "13451896732"
        ));
    }

    @Test
    void legacyBindShouldRestoreBusinessErrorFromWrappedFeignException() {
        MemberClient memberClient = mock(MemberClient.class);
        MiniProgramIdentityClient identityClient = mock(MiniProgramIdentityClient.class);
        AuthenticatedUser user = new AuthenticatedUser(
                "HKP-SESSION-LEGACY-BIND",
                MiniProgramPlatform.WECHAT,
                "HKP-OPENID-LEGACY-BIND",
                "wx72b9e08ce45d3e79",
                "HKP-TOKEN-LEGACY-BIND",
                Instant.now().plusSeconds(3600)
        );
        when(identityClient.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx72b9e08ce45d3e79",
                new MiniProgramPhoneCredential("hkp-phone-code", null, null, null, null)
        )).thenReturn(new MiniProgramPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx72b9e08ce45d3e79",
                "13451896732",
                "13451896732",
                "86"
        ));
        FeignException feignException = feignBadRequest(
                "{\"success\":false,\"code\":\"CRM_LEGACY_MEMBER_NOT_FOUND\","
                        + "\"message\":\"未查询到会员信息\",\"data\":null}"
        );
        when(memberClient.bindLegacyMember(any(CrmLegacyMemberBindRequest.class)))
                .thenThrow(new IllegalStateException("No fallback available", feignException));

        BffCrmController controller = new BffCrmController(
                memberClient,
                mock(BffMallFavoriteService.class),
                identityClient,
                JsonMapper.builder().findAndAddModules().build()
        );

        var response = controller.bindLegacyMember(
                user,
                new BffCrmController.CrmLegacyBindSubmitRequest("hkp-phone-code", null, null, null, null)
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("CRM_LEGACY_MEMBER_NOT_FOUND");
        assertThat(response.message()).isEqualTo("未查询到会员信息");
    }

    @Test
    void legacyBindShouldKeepUnexpectedRuntimeException() {
        MemberClient memberClient = mock(MemberClient.class);
        MiniProgramIdentityClient identityClient = mock(MiniProgramIdentityClient.class);
        AuthenticatedUser user = new AuthenticatedUser(
                "HKP-SESSION-LEGACY-BIND",
                MiniProgramPlatform.WECHAT,
                "HKP-OPENID-LEGACY-BIND",
                "wx72b9e08ce45d3e79",
                "HKP-TOKEN-LEGACY-BIND",
                Instant.now().plusSeconds(3600)
        );
        when(identityClient.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx72b9e08ce45d3e79",
                new MiniProgramPhoneCredential("hkp-phone-code", null, null, null, null)
        )).thenReturn(new MiniProgramPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx72b9e08ce45d3e79",
                "13451896732",
                "13451896732",
                "86"
        ));
        IllegalStateException failure = new IllegalStateException("unexpected");
        when(memberClient.bindLegacyMember(any(CrmLegacyMemberBindRequest.class))).thenThrow(failure);

        BffCrmController controller = new BffCrmController(
                memberClient,
                mock(BffMallFavoriteService.class),
                identityClient,
                JsonMapper.builder().findAndAddModules().build()
        );

        assertThatThrownBy(() -> controller.bindLegacyMember(
                user,
                new BffCrmController.CrmLegacyBindSubmitRequest("hkp-phone-code", null, null, null, null)
        )).isSameAs(failure);
    }

    private FeignException feignBadRequest(String body) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "http://hellokitty-park-member-service/api/member/crm/legacy-bind",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response response = Response.builder()
                .request(request)
                .status(400)
                .reason("Bad Request")
                .headers(Map.of("Content-Type", List.of("application/json")))
                .body(body, StandardCharsets.UTF_8)
                .build();
        return FeignException.errorStatus("MemberClient#bindLegacyMember", response);
    }
}
