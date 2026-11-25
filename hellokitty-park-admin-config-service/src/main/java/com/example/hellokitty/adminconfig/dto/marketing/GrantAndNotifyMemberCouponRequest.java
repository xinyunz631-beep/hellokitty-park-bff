package com.example.hellokitty.adminconfig.dto.marketing;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 管理端给会员发券并异步排队发送小程序订阅消息。
 * data 为兼容旧调用保留，发送内容以实际券实例和券模板为准。
 */
@Schema(description = "给会员发放一张优惠券，并异步排队发送 coupon-issued 订阅消息")
public record GrantAndNotifyMemberCouponRequest(
        @Schema(description = "优惠券模板编号", example = "5260818757605224")
        String couponTemplateId,

        @Schema(description = "请求幂等键；同 key 同参数只发券一次，并复用首次异步通知状态", example = "HKP-MKT-20261125-01")
        String idempotencyKey,

        @Schema(
                description = "为兼容已有调用保留。服务端根据实际会员券实例和模板生成 thing1/amount2/time3/thing4/time6；不会使用调用方传入的文案或固定时间。",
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
