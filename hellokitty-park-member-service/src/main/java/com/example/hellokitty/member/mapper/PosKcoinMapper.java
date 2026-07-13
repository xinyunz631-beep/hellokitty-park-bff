package com.example.hellokitty.member.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;

/**
 * POS K 币扣款、退款 Mapper。
 */
@Mapper
public interface PosKcoinMapper {

    MemberKcoinRow lockMemberByIdentity(
            @Param("platform") String platform,
            @Param("appId") String appId,
            @Param("externalUserId") String externalUserId
    );

    TransactionRow findTransaction(@Param("transactionNo") String transactionNo);

    OrderBalanceRow sumOrderTransactions(
            @Param("memberNo") String memberNo,
            @Param("orderNo") String orderNo
    );

    int insertTransaction(@Param("transaction") TransactionInsert transaction);

    int deductMemberKcoin(
            @Param("memberNo") String memberNo,
            @Param("amountCent") long amountCent
    );

    int refundMemberKcoin(
            @Param("memberNo") String memberNo,
            @Param("amountCent") long amountCent
    );

    record MemberKcoinRow(
            String memberNo,
            String platform,
            String appId,
            String externalUserId,
            long cardCoinBalanceCent
    ) {
    }

    record TransactionRow(
            String transactionNo,
            String orderNo,
            String memberNo,
            String transactionType,
            long amountCent,
            long beforeBalanceCent,
            long afterBalanceCent,
            OffsetDateTime createdAt
    ) {
    }

    record OrderBalanceRow(
            long debitAmountCent,
            long refundAmountCent
    ) {
        public long netDebitAmountCent() {
            return Math.max(0L, debitAmountCent - refundAmountCent);
        }
    }

    record TransactionInsert(
            String transactionNo,
            String orderNo,
            String memberNo,
            String transactionType,
            long amountCent,
            long beforeBalanceCent,
            long afterBalanceCent,
            String remark
    ) {
    }
}
