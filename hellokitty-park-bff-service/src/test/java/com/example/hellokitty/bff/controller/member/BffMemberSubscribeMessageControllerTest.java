package com.example.hellokitty.bff.controller.member;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.controller.member.BffMemberSubscribeMessageController.SubscribeQuotaIncrementBody;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaIncrementRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaItemView;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaQueryRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaView;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffMemberSubscribeMessageControllerTest {

    private static final String TPL_ISSUED = "H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc";
    private static final String TPL_EXPIRY = "P3XQDhzLckqPwjXpIltmK6edTDJQ0xxlIOJt4C1u7KQ";

    @Test
    void queryQuotaShouldSplitCommaSeparatedTemplateIdsAndDeriveIdentityFromToken() {
        MemberClient memberClient = mock(MemberClient.class);
        BffMemberSubscribeMessageController controller = new BffMemberSubscribeMessageController(
                memberClient, new ObjectMapper()
        );
        CrmMemberSubscribeQuotaView expected = new CrmMemberSubscribeQuotaView(
                null,
                true,
                1,
                List.of(
                        new CrmMemberSubscribeQuotaItemView(TPL_ISSUED, true, 2, 2, 0, null, null),
                        new CrmMemberSubscribeQuotaItemView(TPL_EXPIRY, true, 1, 1, 0, null, null)
                )
        );
        when(memberClient.querySubscribeQuota(any())).thenReturn(ApiResponse.ok(expected));

        ApiResponse<CrmMemberSubscribeQuotaView> response = controller.queryQuota(
                currentUser(),
                null,
                List.of(TPL_ISSUED + "," + TPL_EXPIRY)
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().hasQuota()).isTrue();
        ArgumentCaptor<CrmMemberSubscribeQuotaQueryRequest> captor =
                ArgumentCaptor.forClass(CrmMemberSubscribeQuotaQueryRequest.class);
        verify(memberClient).querySubscribeQuota(captor.capture());
        assertThat(captor.getValue().identity().platform()).isEqualTo("WECHAT");
        assertThat(captor.getValue().identity().appId()).isEqualTo("wx3db156506a4975a5");
        assertThat(captor.getValue().identity().externalUserId()).isEqualTo("HKP-OPENID-001");
        assertThat(captor.getValue().templateIds()).containsExactly(TPL_ISSUED, TPL_EXPIRY);
    }

    @Test
    void incrementQuotaShouldAcceptSingleTemplateId() {
        MemberClient memberClient = mock(MemberClient.class);
        BffMemberSubscribeMessageController controller = new BffMemberSubscribeMessageController(
                memberClient, new ObjectMapper()
        );
        CrmMemberSubscribeQuotaView expected = new CrmMemberSubscribeQuotaView(
                TPL_ISSUED,
                true,
                1,
                List.of(new CrmMemberSubscribeQuotaItemView(TPL_ISSUED, true, 1, 1, 0, null, null))
        );
        when(memberClient.incrementSubscribeQuota(any())).thenReturn(ApiResponse.ok(expected));

        ApiResponse<CrmMemberSubscribeQuotaView> response = controller.incrementQuota(
                currentUser(),
                new SubscribeQuotaIncrementBody(TPL_ISSUED, null, null)
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().remainingCount()).isEqualTo(1);
        ArgumentCaptor<CrmMemberSubscribeQuotaIncrementRequest> captor =
                ArgumentCaptor.forClass(CrmMemberSubscribeQuotaIncrementRequest.class);
        verify(memberClient).incrementSubscribeQuota(captor.capture());
        assertThat(captor.getValue().templateIds()).containsExactly(TPL_ISSUED);
        assertThat(captor.getValue().delta()).isNull();
    }

    @Test
    void queryQuotaShouldRejectMissingTemplateId() {
        BffMemberSubscribeMessageController controller = new BffMemberSubscribeMessageController(
                mock(MemberClient.class), new ObjectMapper()
        );

        assertThatThrownBy(() -> controller.queryQuota(currentUser(), "  ", null))
                .isInstanceOf(BizException.class)
                .extracting("code")
                .isEqualTo("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_REQUIRED");
    }

    private static AuthenticatedUser currentUser() {
        return new AuthenticatedUser(
                "hkp-sub-001",
                MiniProgramPlatform.WECHAT,
                "HKP-OPENID-001",
                "wx3db156506a4975a5",
                "hkp-tok-001",
                Instant.parse("2026-11-27T00:00:00Z")
        );
    }
}
