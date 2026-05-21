package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/**
 * 控制台促销增量发布响应。
 *
 * @param publishNo   发布流水号
 * @param publishMode 发布模式，当前固定为 INCREMENTAL
 * @param publishType 发布类型
 * @param changeType  变更类型
 * @param sceneType   适用场景
 * @param targetNo    发布目标编号
 * @param redisKey    本次写入的 Redis 主 key
 * @param syncVersion 增量版本号
 * @param status      发布状态
 * @param publishedAt 发布时间
 */
@Schema(description = "控制台促销增量发布响应")
public record PromotionPublishResponse(
        @Schema(description = "发布流水号")
        String publishNo,

        @Schema(description = "发布模式")
        String publishMode,

        @Schema(description = "发布类型")
        String publishType,

        @Schema(description = "变更类型")
        String changeType,

        @Schema(description = "适用场景")
        String sceneType,

        @Schema(description = "发布目标编号")
        String targetNo,

        @Schema(description = "Redis 主 key")
        String redisKey,

        @Schema(description = "增量版本号")
        long syncVersion,

        @Schema(description = "发布状态")
        String status,

        @Schema(description = "发布时间")
        OffsetDateTime publishedAt
) {
}
