package com.example.hellokitty.member.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * CRM 会员成长值入账 Mapper。
 */
@Mapper
public interface MemberGrowthMapper {

    PaymentOrderRow findOrderByOrderNo(@Param("orderNo") String orderNo);

    List<String> findUnpostedPaidOrderNos(
            @Param("since") OffsetDateTime since,
            @Param("limit") int limit
    );

    MemberProfileRow lockProfileByIdentity(
            @Param("platform") String platform,
            @Param("appId") String appId,
            @Param("externalUserId") String externalUserId
    );

    int insertProfileIfAbsent(
            @Param("memberNo") String memberNo,
            @Param("platform") String platform,
            @Param("appId") String appId,
            @Param("externalUserId") String externalUserId
    );

    int insertMemberStatIfAbsent(@Param("memberNo") String memberNo);

    List<GrowthSchemeRow> findMatchingGrowthSchemes(
            @Param("memberSchemeId") String memberSchemeId,
            @Param("levelCode") String levelCode,
            @Param("transactionType") String transactionType
    );

    int insertGrowthRecord(@Param("record") GrowthRecordInsert record);

    int updateProfileGrowth(@Param("change") ProfileGrowthChange change);

    record PaymentOrderRow(
            String orderNo,
            String platform,
            String appId,
            String externalUserId,
            String sceneType,
            long payableAmountCent,
            String orderStatus,
            String paymentChannel,
            String channel,
            String contactName,
            OffsetDateTime paidAt,
            OffsetDateTime createdAt
    ) {
    }

    record MemberProfileRow(
            String memberNo,
            String platform,
            String appId,
            String externalUserId,
            String levelCode,
            String memberSchemeId,
            long growthValue,
            long pointsBalance
    ) {
    }

    record GrowthSchemeRow(
            String schemeId,
            String schemeName,
            String settlementBase,
            Long baseAmountCent,
            long growthValue,
            boolean pointsLinked,
            Double pointsMultiplier,
            String expireMode,
            Integer expireAfterDays,
            LocalDate expireAt
    ) {
    }

    record GrowthRecordInsert(
            String recordId,
            String memberNo,
            String bizType,
            String bizNo,
            String title,
            long growthValue,
            long pointsValue,
            String changeType,
            String pointsStatus,
            long balanceAfter,
            OffsetDateTime expireAt,
            String operatorName,
            OffsetDateTime occurredAt,
            String remark
    ) {
    }

    record ProfileGrowthChange(
            String memberNo,
            long growthDelta,
            long pointsDelta,
            long paidAmountCent,
            OffsetDateTime occurredAt
    ) {
    }
}
