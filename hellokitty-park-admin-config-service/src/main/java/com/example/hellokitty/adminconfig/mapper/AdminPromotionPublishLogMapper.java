package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;

/**
 * 控制台促销发布流水 MyBatis Mapper。
 */
@Mapper
public interface AdminPromotionPublishLogMapper {

    /**
     * 写入促销增量发布流水。
     */
    int insertPublishLog(
            @Param("publishNo") String publishNo,
            @Param("publishType") String publishType,
            @Param("publishMode") String publishMode,
            @Param("changeType") String changeType,
            @Param("sceneType") String sceneType,
            @Param("targetNo") String targetNo,
            @Param("payloadJson") String payloadJson,
            @Param("redisKey") String redisKey,
            @Param("syncVersion") long syncVersion,
            @Param("publishStatus") String publishStatus,
            @Param("errorMessage") String errorMessage,
            @Param("publishedBy") String publishedBy,
            @Param("publishedAt") OffsetDateTime publishedAt
    );
}
