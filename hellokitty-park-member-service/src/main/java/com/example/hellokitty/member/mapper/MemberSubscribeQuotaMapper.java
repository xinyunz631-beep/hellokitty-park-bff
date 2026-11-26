package com.example.hellokitty.member.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 会员微信订阅消息模板剩余次数 Mapper。
 */
@Mapper
public interface MemberSubscribeQuotaMapper {

    List<QuotaRow> findByIdentityAndTemplates(
            @Param("platform") String platform,
            @Param("appId") String appId,
            @Param("externalUserId") String externalUserId,
            @Param("templateIds") List<String> templateIds
    );

    int incrementQuota(
            @Param("platform") String platform,
            @Param("appId") String appId,
            @Param("externalUserId") String externalUserId,
            @Param("templateId") String templateId,
            @Param("delta") int delta,
            @Param("now") OffsetDateTime now
    );

    record QuotaRow(
            String templateId,
            int remainingCount,
            int totalGrantedCount,
            int totalConsumedCount,
            OffsetDateTime lastSubscribedAt,
            OffsetDateTime lastConsumedAt
    ) {
    }
}
