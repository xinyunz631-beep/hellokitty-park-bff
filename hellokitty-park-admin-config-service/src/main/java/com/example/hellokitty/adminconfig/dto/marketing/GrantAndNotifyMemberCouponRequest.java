package com.example.hellokitty.adminconfig.dto.marketing;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 管理端给会员发券并推送小程序订阅消息。
 * data 使用微信订阅消息字段名到 {"value":"..."} 的映射。
 */
@Schema(description = "给会员发放一张优惠券，并发送 coupon-issued 订阅消息")
public record GrantAndNotifyMemberCouponRequest(
        @Schema(description = "优惠券模板编号", example = "5260818757605224")
        String couponTemplateId,

        @Schema(description = "请求幂等键；同 key 同参数只发券一次，并复用首次通知回执", example = "HKP-MKT-20261023-01")
        String idempotencyKey,

        @Schema(description = "微信模板字段数据，字段键由 thirdparty Nacos allowlist 校验")
        Map<String, Map<String, String>> data,

        @Schema(description = "小程序内跳转路径")
        String page,

        @Schema(description = "小程序环境：developer/trial/formal")
        String miniprogramState,

        @Schema(description = "消息语言：zh_CN/zh_TW/en")
        String lang,

        @Schema(description = "操作人；管理端鉴权身份仍由现有后台认证负责")
        String operator,

        @Schema(description = "发券备注")
        String remark
) {
}
