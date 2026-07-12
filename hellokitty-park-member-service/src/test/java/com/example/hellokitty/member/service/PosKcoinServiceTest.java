package com.example.hellokitty.member.service;

import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionRequest;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.member.mapper.PosKcoinMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PosKcoinServiceTest {

    @Test
    void debitShouldDeductExactCentAndWriteLedger() {
        PosKcoinMapper mapper = mock(PosKcoinMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        when(mapper.lockMemberByIdentity("WECHAT", "wx-app", "member-user"))
                .thenReturn(member(1000000L));
        when(mapper.sumOrderTransactions("1260701000000261", "HKPPOSKCO260712120000001"))
                .thenReturn(new PosKcoinMapper.OrderBalanceRow(0L, 0L));
        when(mapper.insertTransaction(any())).thenReturn(1);
        when(mapper.deductMemberKcoin("1260701000000261", 3900L)).thenReturn(1);
        PosKcoinService service = new PosKcoinService(mapper, redisTemplate);

        CrmPosKcoinTransactionView result = service.debit(request(
                "HKPPOSKCO260712120000001",
                "POSPAY_HKPPOSKCO260712120000001_Q1",
                3900L
        ));

        assertThat(result.beforeBalanceCent()).isEqualTo(1000000L);
        assertThat(result.afterBalanceCent()).isEqualTo(996100L);
        assertThat(result.idempotent()).isFalse();
        verify(mapper).deductMemberKcoin("1260701000000261", 3900L);
    }

    @Test
    void debitShouldNotRepeatWhenOrderAlreadyHasSameNetDebit() {
        PosKcoinMapper mapper = mock(PosKcoinMapper.class);
        when(mapper.lockMemberByIdentity("WECHAT", "wx-app", "member-user"))
                .thenReturn(member(996100L));
        when(mapper.sumOrderTransactions("1260701000000261", "HKPPOSKCO260712120000002"))
                .thenReturn(new PosKcoinMapper.OrderBalanceRow(3900L, 0L));
        PosKcoinService service = new PosKcoinService(mapper, mock(StringRedisTemplate.class));

        CrmPosKcoinTransactionView result = service.debit(request(
                "HKPPOSKCO260712120000002",
                "POSPAY_HKPPOSKCO260712120000002_Q2",
                3900L
        ));

        assertThat(result.idempotent()).isTrue();
        assertThat(result.afterBalanceCent()).isEqualTo(996100L);
        verify(mapper, never()).insertTransaction(any());
        verify(mapper, never()).deductMemberKcoin(any(), eq(3900L));
    }

    @Test
    void refundShouldRestoreExactCentWithinOrderNetDebit() {
        PosKcoinMapper mapper = mock(PosKcoinMapper.class);
        when(mapper.lockMemberByIdentity("WECHAT", "wx-app", "member-user"))
                .thenReturn(member(996100L));
        when(mapper.sumOrderTransactions("1260701000000261", "HKPPOSKCO260712120000003"))
                .thenReturn(new PosKcoinMapper.OrderBalanceRow(3900L, 0L));
        when(mapper.insertTransaction(any())).thenReturn(1);
        when(mapper.refundMemberKcoin("1260701000000261", 3900L)).thenReturn(1);
        PosKcoinService service = new PosKcoinService(mapper, mock(StringRedisTemplate.class));

        CrmPosKcoinTransactionView result = service.refund(request(
                "HKPPOSKCO260712120000003",
                "POSREF_HKPPOSKCO260712120000003_R1",
                3900L
        ));

        assertThat(result.beforeBalanceCent()).isEqualTo(996100L);
        assertThat(result.afterBalanceCent()).isEqualTo(1000000L);
        verify(mapper).refundMemberKcoin("1260701000000261", 3900L);
    }

    @Test
    void refundShouldRejectAmountAboveOrderNetDebit() {
        PosKcoinMapper mapper = mock(PosKcoinMapper.class);
        when(mapper.lockMemberByIdentity("WECHAT", "wx-app", "member-user"))
                .thenReturn(member(996100L));
        when(mapper.sumOrderTransactions("1260701000000261", "HKPPOSKCO260712120000004"))
                .thenReturn(new PosKcoinMapper.OrderBalanceRow(3900L, 0L));
        PosKcoinService service = new PosKcoinService(mapper, mock(StringRedisTemplate.class));

        assertThatThrownBy(() -> service.refund(request(
                "HKPPOSKCO260712120000004",
                "POSREF_HKPPOSKCO260712120000004_R1",
                4000L
        )))
                .isInstanceOf(BizException.class)
                .extracting(error -> ((BizException) error).code())
                .isEqualTo("POS_KCOIN_REFUND_EXCEEDS_PAYMENT");
    }

    private CrmPosKcoinTransactionRequest request(String orderNo, String transactionNo, long amountCent) {
        return new CrmPosKcoinTransactionRequest(
                new CrmMemberIdentity("WECHAT", "wx-app", "member-user"),
                orderNo,
                transactionNo,
                amountCent
        );
    }

    private PosKcoinMapper.MemberKcoinRow member(long balanceCent) {
        return new PosKcoinMapper.MemberKcoinRow(
                "1260701000000261",
                "WECHAT",
                "wx-app",
                "member-user",
                balanceCent
        );
    }
}
