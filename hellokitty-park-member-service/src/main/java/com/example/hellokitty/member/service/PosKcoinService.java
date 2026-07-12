package com.example.hellokitty.member.service;

import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionRequest;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.redis.CrmRedisKeys;
import com.example.hellokitty.member.mapper.PosKcoinMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * POS K 币真实扣款与退款服务。
 */
@Service
public class PosKcoinService {

    private final PosKcoinMapper posKcoinMapper;

    private final StringRedisTemplate redisTemplate;

    public PosKcoinService(PosKcoinMapper posKcoinMapper, StringRedisTemplate redisTemplate) {
        this.posKcoinMapper = posKcoinMapper;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public CrmPosKcoinTransactionView debit(CrmPosKcoinTransactionRequest request) {
        ValidRequest valid = validate(request);
        PosKcoinMapper.TransactionRow existing = posKcoinMapper.findTransaction(valid.transactionNo());
        if (existing != null) {
            return view(existing, true);
        }
        PosKcoinMapper.MemberKcoinRow member = lockMember(valid.identity());
        PosKcoinMapper.OrderBalanceRow orderBalance = orderBalance(member.memberNo(), valid.orderNo());
        long netDebitCent = orderBalance.netDebitAmountCent();
        if (netDebitCent > 0L) {
            if (netDebitCent != valid.amountCent()) {
                throw new BizException("POS_KCOIN_ORDER_AMOUNT_CONFLICT", "该订单已存在不同金额的 K 币扣款");
            }
            return new CrmPosKcoinTransactionView(
                    valid.transactionNo(), valid.orderNo(), "DEBIT", valid.amountCent(),
                    member.cardCoinBalanceCent() + valid.amountCent(), member.cardCoinBalanceCent(), true
            );
        }
        if (member.cardCoinBalanceCent() < valid.amountCent()) {
            throw new BizException("KCOIN_BALANCE_NOT_ENOUGH", "K 币余额不足");
        }
        long afterBalanceCent = member.cardCoinBalanceCent() - valid.amountCent();
        int inserted = posKcoinMapper.insertTransaction(new PosKcoinMapper.TransactionInsert(
                valid.transactionNo(), valid.orderNo(), member.memberNo(), "DEBIT", valid.amountCent(),
                member.cardCoinBalanceCent(), afterBalanceCent, "POS 订单 K 币支付"
        ));
        if (inserted <= 0) {
            return view(posKcoinMapper.findTransaction(valid.transactionNo()), true);
        }
        if (posKcoinMapper.deductMemberKcoin(member.memberNo(), valid.amountCent()) <= 0) {
            throw new BizException("KCOIN_BALANCE_NOT_ENOUGH", "K 币余额不足");
        }
        evictMemberProfile(member);
        return new CrmPosKcoinTransactionView(
                valid.transactionNo(), valid.orderNo(), "DEBIT", valid.amountCent(),
                member.cardCoinBalanceCent(), afterBalanceCent, false
        );
    }

    @Transactional
    public CrmPosKcoinTransactionView refund(CrmPosKcoinTransactionRequest request) {
        ValidRequest valid = validate(request);
        PosKcoinMapper.TransactionRow existing = posKcoinMapper.findTransaction(valid.transactionNo());
        if (existing != null) {
            return view(existing, true);
        }
        PosKcoinMapper.MemberKcoinRow member = lockMember(valid.identity());
        PosKcoinMapper.OrderBalanceRow orderBalance = orderBalance(member.memberNo(), valid.orderNo());
        if (valid.amountCent() > orderBalance.netDebitAmountCent()) {
            throw new BizException("POS_KCOIN_REFUND_EXCEEDS_PAYMENT", "K 币退款金额超过订单实际扣款");
        }
        long afterBalanceCent = member.cardCoinBalanceCent() + valid.amountCent();
        int inserted = posKcoinMapper.insertTransaction(new PosKcoinMapper.TransactionInsert(
                valid.transactionNo(), valid.orderNo(), member.memberNo(), "REFUND", valid.amountCent(),
                member.cardCoinBalanceCent(), afterBalanceCent, "POS 订单 K 币退款"
        ));
        if (inserted <= 0) {
            return view(posKcoinMapper.findTransaction(valid.transactionNo()), true);
        }
        if (posKcoinMapper.refundMemberKcoin(member.memberNo(), valid.amountCent()) <= 0) {
            throw new BizException("CRM_MEMBER_NOT_FOUND", "会员不存在或已停用");
        }
        evictMemberProfile(member);
        return new CrmPosKcoinTransactionView(
                valid.transactionNo(), valid.orderNo(), "REFUND", valid.amountCent(),
                member.cardCoinBalanceCent(), afterBalanceCent, false
        );
    }

    private ValidRequest validate(CrmPosKcoinTransactionRequest request) {
        if (request == null || request.identity() == null) {
            throw new BizException("CRM_MEMBER_IDENTITY_REQUIRED", "会员身份不能为空");
        }
        String orderNo = requireText(request.orderNo(), "orderNo 不能为空");
        String transactionNo = requireText(request.transactionNo(), "transactionNo 不能为空");
        if (request.amountCent() <= 0L) {
            throw new BizException("POS_KCOIN_AMOUNT_INVALID", "K 币金额必须大于 0");
        }
        return new ValidRequest(request.identity(), orderNo, transactionNo, request.amountCent());
    }

    private PosKcoinMapper.MemberKcoinRow lockMember(CrmMemberIdentity identity) {
        PosKcoinMapper.MemberKcoinRow member = posKcoinMapper.lockMemberByIdentity(
                identity.platform(), identity.appId(), identity.externalUserId()
        );
        if (member == null) {
            throw new BizException("CRM_MEMBER_NOT_FOUND", "会员不存在或已停用");
        }
        return member;
    }

    private PosKcoinMapper.OrderBalanceRow orderBalance(String memberNo, String orderNo) {
        PosKcoinMapper.OrderBalanceRow balance = posKcoinMapper.sumOrderTransactions(memberNo, orderNo);
        return balance == null ? new PosKcoinMapper.OrderBalanceRow(0L, 0L) : balance;
    }

    private CrmPosKcoinTransactionView view(PosKcoinMapper.TransactionRow row, boolean idempotent) {
        if (row == null) {
            throw new IllegalStateException("POS Kcoin transaction idempotency lookup failed");
        }
        return new CrmPosKcoinTransactionView(
                row.transactionNo(), row.orderNo(), row.transactionType(), row.amountCent(),
                row.beforeBalanceCent(), row.afterBalanceCent(), idempotent
        );
    }

    private void evictMemberProfile(PosKcoinMapper.MemberKcoinRow member) {
        redisTemplate.delete(CrmRedisKeys.memberProfile(member.platform(), member.appId(), member.externalUserId()));
    }

    private String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("INVALID_REQUEST", message);
        }
        return value.trim();
    }

    private record ValidRequest(
            CrmMemberIdentity identity,
            String orderNo,
            String transactionNo,
            long amountCent
    ) {
    }
}
