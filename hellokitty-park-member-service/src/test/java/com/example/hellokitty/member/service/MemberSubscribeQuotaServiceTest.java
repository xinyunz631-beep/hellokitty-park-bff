package com.example.hellokitty.member.service;

import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaIncrementRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaQueryRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.member.mapper.MemberSubscribeQuotaMapper;
import com.example.hellokitty.member.mapper.MemberSubscribeQuotaMapper.QuotaRow;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MemberSubscribeQuotaServiceTest {

    private static final String TPL_ISSUED = "H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc";
    private static final String TPL_EXPIRY = "P3XQDhzLckqPwjXpIltmK6edTDJQ0xxlIOJt4C1u7KQ";

    @Test
    void queryQuotaShouldReturnZeroForUnsubscribedTemplate() {
        MemberSubscribeQuotaMapper mapper = mock(MemberSubscribeQuotaMapper.class);
        MemberSubscribeQuotaService service = new MemberSubscribeQuotaService(mapper);
        CrmMemberIdentity identity = new CrmMemberIdentity("wechat", "wx3db156506a4975a5", "hkp-openid-001");
        when(mapper.findByIdentityAndTemplates("WECHAT", "wx3db156506a4975a5", "hkp-openid-001", List.of(TPL_ISSUED)))
                .thenReturn(List.of());

        CrmMemberSubscribeQuotaView view = service.queryQuota(
                new CrmMemberSubscribeQuotaQueryRequest(identity, List.of(TPL_ISSUED))
        );

        assertThat(view.templateId()).isEqualTo(TPL_ISSUED);
        assertThat(view.hasQuota()).isFalse();
        assertThat(view.remainingCount()).isEqualTo(0);
        assertThat(view.items()).hasSize(1);
        assertThat(view.items().get(0).hasQuota()).isFalse();
        assertThat(view.items().get(0).remainingCount()).isEqualTo(0);
    }

    @Test
    void queryQuotaShouldAggregateMultipleTemplatesInOrder() {
        MemberSubscribeQuotaMapper mapper = mock(MemberSubscribeQuotaMapper.class);
        MemberSubscribeQuotaService service = new MemberSubscribeQuotaService(mapper);
        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx3db156506a4975a5", "hkp-openid-001");
        OffsetDateTime now = OffsetDateTime.parse("2026-11-26T15:30:00+08:00");
        when(mapper.findByIdentityAndTemplates("WECHAT", "wx3db156506a4975a5", "hkp-openid-001", List.of(TPL_ISSUED, TPL_EXPIRY)))
                .thenReturn(List.of(
                        new QuotaRow(TPL_ISSUED, 2, 3, 1, now, now),
                        new QuotaRow(TPL_EXPIRY, 0, 1, 1, now, now)
                ));

        CrmMemberSubscribeQuotaView view = service.queryQuota(
                new CrmMemberSubscribeQuotaQueryRequest(identity, List.of(TPL_ISSUED, TPL_EXPIRY, TPL_ISSUED))
        );

        assertThat(view.templateId()).isNull();
        assertThat(view.hasQuota()).isFalse();
        assertThat(view.remainingCount()).isEqualTo(0);
        assertThat(view.items()).hasSize(2);
        assertThat(view.items().get(0).templateId()).isEqualTo(TPL_ISSUED);
        assertThat(view.items().get(0).hasQuota()).isTrue();
        assertThat(view.items().get(0).remainingCount()).isEqualTo(2);
        assertThat(view.items().get(1).templateId()).isEqualTo(TPL_EXPIRY);
        assertThat(view.items().get(1).hasQuota()).isFalse();
    }

    @Test
    void incrementQuotaShouldDefaultDeltaToOneAndReturnUpdatedQuota() {
        MemberSubscribeQuotaMapper mapper = mock(MemberSubscribeQuotaMapper.class);
        MemberSubscribeQuotaService service = new MemberSubscribeQuotaService(mapper);
        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx3db156506a4975a5", "hkp-openid-001");
        OffsetDateTime now = OffsetDateTime.parse("2026-11-26T15:35:00+08:00");
        when(mapper.findByIdentityAndTemplates("WECHAT", "wx3db156506a4975a5", "hkp-openid-001", List.of(TPL_ISSUED)))
                .thenReturn(List.of(new QuotaRow(TPL_ISSUED, 1, 1, 0, now, null)));

        CrmMemberSubscribeQuotaView view = service.incrementQuota(
                new CrmMemberSubscribeQuotaIncrementRequest(identity, List.of(TPL_ISSUED), null)
        );

        verify(mapper).incrementQuota(eq("WECHAT"), eq("wx3db156506a4975a5"), eq("hkp-openid-001"),
                eq(TPL_ISSUED), eq(1), any(OffsetDateTime.class));
        assertThat(view.templateId()).isEqualTo(TPL_ISSUED);
        assertThat(view.hasQuota()).isTrue();
        assertThat(view.remainingCount()).isEqualTo(1);
    }

    @Test
    void incrementQuotaShouldRejectOutOfRangeDelta() {
        MemberSubscribeQuotaMapper mapper = mock(MemberSubscribeQuotaMapper.class);
        MemberSubscribeQuotaService service = new MemberSubscribeQuotaService(mapper);
        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx3db156506a4975a5", "hkp-openid-001");

        assertThatThrownBy(() -> service.incrementQuota(
                new CrmMemberSubscribeQuotaIncrementRequest(identity, List.of(TPL_ISSUED), 0)
        )).isInstanceOf(BizException.class).extracting("code").isEqualTo("MEMBER_SUBSCRIBE_QUOTA_DELTA_INVALID");
    }
}
