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

        @Schema(
                description = "coupon-issued 对应官方微信模板 H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc。thing1=券名，amount2=优惠券金额文案（如5折），time3=优惠券截止时间（实际发券实例 valid_end_at，领取后31天动态计算），thing4=温馨提示/适用说明，time6=获取时间（实际发券时间/issued_at）。调用方可省略 time3/time6 或传占位值，服务端会用实际券实例时间覆盖；不得写固定截止日期。字段名由 thirdparty Nacos allowlist 校验。",
                example = "{\"thing1\":{\"value\":\"单人门票5折券\"},\"amount2\":{\"value\":\"5折\"},\"time3\":{\"value\":\"<券实例实际截止时间>\"},\"thing4\":{\"value\":\"仅限单张工作日成人票可用\"},\"time6\":{\"value\":\"<本次实际发券时间>\"}}"
        )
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
