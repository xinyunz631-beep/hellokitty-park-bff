package com.example.hellokitty.member.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;

/**
 * 会员人工等级下限与自动等级更新。
 */
@Mapper
public interface CrmMemberLevelMapper {

    String findLatestManualLevelCode(@Param("memberNo") String memberNo);

    int updateLevelIfUnchanged(
            @Param("memberNo") String memberNo,
            @Param("levelCode") String levelCode,
            @Param("expectedLevelCode") String expectedLevelCode,
            @Param("expectedGrowthValue") long expectedGrowthValue,
            @Param("expectedUpdatedAt") OffsetDateTime expectedUpdatedAt
    );
}
