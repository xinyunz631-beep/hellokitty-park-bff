package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * 控制台促销增量发布请求。
 *
 * @param publishType 发布类型：ACTIVITY 活动，COUPON_TEMPLATE 券模板，HOLIDAY 节假日
 * @param changeType  变更类型：UPSERT 新增或更新，DISABLE 停用，DELETE 删除
 * @param sceneType   适用场景：ALL/TICKET/MALL/DINING
 * @param targetNo    发布目标编号，例如活动编号、券模板编号、节假日编号
 * @param syncVersion 增量发布版本号，空时由服务端生成
 * @param payload     增量配置内容，HOLIDAY 类型需包含 holidayDate、holidayName、holidayType、promotionAvailable
 * @param publishedBy 发布人
 */
@Schema(description = "控制台促销增量发布请求")
public record PromotionPublishRequest(
        @Schema(description = "发布类型：ACTIVITY/COUPON_TEMPLATE/HOLIDAY", example = "HOLIDAY")
        @NotBlank(message = "发布类型不能为空")
        String publishType,

        @Schema(description = "变更类型：UPSERT/DISABLE/DELETE", example = "UPSERT")
        @NotBlank(message = "变更类型不能为空")
        String changeType,

        @Schema(description = "适用场景：ALL/TICKET/MALL/DINING", example = "DINING")
        @NotBlank(message = "适用场景不能为空")
        String sceneType,

        @Schema(description = "发布目标编号", example = "HOLIDAY_DINING_20260505")
        @NotBlank(message = "发布目标编号不能为空")
        String targetNo,

        @Schema(description = "增量发布版本号，空时服务端生成", example = "202604270001")
        Long syncVersion,

        @Schema(description = "增量配置内容")
        @NotNull(message = "发布配置内容不能为空")
        Map<String, Object> payload,

        @Schema(description = "发布人", example = "admin")
        String publishedBy
) {
}
