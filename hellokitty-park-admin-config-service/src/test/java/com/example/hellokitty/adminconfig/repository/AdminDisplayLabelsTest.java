package com.example.hellokitty.adminconfig.repository;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AdminDisplayLabelsTest {

    @Test
    void couponAndRefundReturnStatusesUseChineseLabels() {
        assertThat(AdminDisplayLabels.couponStatus("AVAILABLE")).isEqualTo("可用");
        assertThat(AdminDisplayLabels.couponStatus("LOCKED")).isEqualTo("已锁定");
        assertThat(AdminDisplayLabels.couponStatus("FROZEN")).isEqualTo("已冻结");
        assertThat(AdminDisplayLabels.couponStatus("USED")).isEqualTo("已核销");
        assertThat(AdminDisplayLabels.couponStatus("EXPIRED")).isEqualTo("已过期");
        assertThat(AdminDisplayLabels.couponStatus("VOIDED")).isEqualTo("已作废");
        assertThat(AdminDisplayLabels.couponStatus("RETURNED")).isEqualTo("已返还");

        assertThat(AdminDisplayLabels.refundReturnStatus("none")).isEqualTo("未返还");
        assertThat(AdminDisplayLabels.refundReturnStatus("pending")).isEqualTo("待返还");
        assertThat(AdminDisplayLabels.refundReturnStatus("pendingReview")).isEqualTo("待人工审核");
        assertThat(AdminDisplayLabels.refundReturnStatus("returned")).isEqualTo("已返还");
        assertThat(AdminDisplayLabels.refundReturnStatus("voided")).isEqualTo("已作废");
        assertThat(AdminDisplayLabels.fulfillmentType("MALL_DELIVERY")).isEqualTo("商城配送");
        assertThat(AdminDisplayLabels.fulfillmentType("TICKET_CODE")).isEqualTo("门票出票");
        assertThat(AdminDisplayLabels.fulfillmentType("TICKET_VOUCHER")).isEqualTo("票务凭证");
        assertThat(AdminDisplayLabels.fulfillmentType("LOCAL_FAST_PASS_VOUCHER")).isEqualTo("快速通凭证");
        assertThat(AdminDisplayLabels.orderStatusEventName("FULFILLMENT", "订单状态变更")).isEqualTo("票务出票");
        assertThat(AdminDisplayLabels.orderStatusEventName("PAYMENT_PAID", "订单状态变更")).isEqualTo("支付成功");
        assertThat(AdminDisplayLabels.orderStatusEventName("ZHIYOUBAO_TICKET_ISSUE_FAILED", "订单状态变更"))
                .isEqualTo("智游宝出票失败");
        assertThat(AdminDisplayLabels.orderStatusEventName("AUTO_REFUND_AFTER_TICKET_ISSUE_FAILED", "订单状态变更"))
                .isEqualTo("出票失败自动退款完成");
        assertThat(AdminDisplayLabels.operationRemark("ZHIYOUBAO_ISSUE_FAILED"))
                .isEqualTo("智游宝出票失败，系统已自动退款");
        assertThat(AdminDisplayLabels.refundStatus("SUCCESS")).isEqualTo("退款成功");
        assertThat(AdminDisplayLabels.operationStatus("PART_USED")).isEqualTo("部分核销");
        assertThat(AdminDisplayLabels.operationStatus("WAIT_USE")).isEqualTo("待核销");
        assertThat(AdminDisplayLabels.operationStatus("FULFILLED")).isEqualTo("已履约");
        assertThat(AdminDisplayLabels.operationStatus("USED")).isEqualTo("已核销");
        assertThat(AdminDisplayLabels.operationStatus("used")).isEqualTo("已核销");
        assertThat(AdminDisplayLabels.operationStatus("REFUNDING")).isEqualTo("退款中");
        assertThat(AdminDisplayLabels.operationStatus("refunding")).isEqualTo("退款中");
        assertThat(AdminDisplayLabels.orderStatus("partRefunded")).isEqualTo("部分退款");
        assertThat(AdminDisplayLabels.refundStatus("partRefunded")).isEqualTo("部分退款");
        assertThat(AdminDisplayLabels.operationStatus("pendingReview")).isEqualTo("待审核");
        assertThat(AdminDisplayLabels.aftersaleStatus("pendingReview")).isEqualTo("待审核");
        assertThat(AdminDisplayLabels.fulfillmentStatus("REFUNDED")).isEqualTo("已退款");
        assertThat(AdminDisplayLabels.fulfillmentStatus("refunded")).isEqualTo("已退款");
        assertThat(AdminDisplayLabels.orderStatusEventName("zhiyoubaoorderstatuscallback", "订单状态变更"))
                .isEqualTo("智游宝回调");
        assertThat(AdminDisplayLabels.orderStatusEventName("fulfillment", "订单状态变更")).isEqualTo("票务出票");
        assertThat(AdminDisplayLabels.fulfillmentStatus("WAIT_USE")).isEqualTo("待履约");
        assertThat(AdminDisplayLabels.packageItemStatus("REFUNDING")).isEqualTo("退款中");
        assertThat(AdminDisplayLabels.packageItemStatus("REFUNDED")).isEqualTo("已退款");
        assertThat(AdminDisplayLabels.packageItemStatus("UNUSED")).isEqualTo("待核销");
    }

    @Test
    void commonAdminEnumsUseChineseLabelsWithoutLosingUnknownValues() {
        assertThat(AdminDisplayLabels.businessType("ticket")).isEqualTo("门票");
        assertThat(AdminDisplayLabels.businessType("MALL")).isEqualTo("商城");
        assertThat(AdminDisplayLabels.paymentStatus("refunding")).isEqualTo("退款中");
        assertThat(AdminDisplayLabels.fulfillmentStatus("shipping")).isEqualTo("配送中");
        assertThat(AdminDisplayLabels.fulfillmentStatus("ticketReady")).isEqualTo("待核销");
        assertThat(AdminDisplayLabels.fulfillmentStatus("partlyUsed")).isEqualTo("部分核销");
        assertThat(AdminDisplayLabels.fulfillmentStatus("used")).isEqualTo("已核销");
        assertThat(AdminDisplayLabels.fulfillmentStatus("reserved")).isEqualTo("已预约");
        assertThat(AdminDisplayLabels.publishStatus("pendingReview")).isEqualTo("待审核");
        assertThat(AdminDisplayLabels.taskStatus("partiallyCompleted")).isEqualTo("部分完成");
        assertThat(AdminDisplayLabels.commonStatus("ENABLED")).isEqualTo("启用");
        assertThat(AdminDisplayLabels.operatorType("THIRDPARTY")).isEqualTo("三方系统");
        assertThat(AdminDisplayLabels.configType("OPTION_LIST")).isEqualTo("选项列表");
        assertThat(AdminDisplayLabels.controlType("select")).isEqualTo("下拉选择");
        assertThat(AdminDisplayLabels.couponStatus("UNKNOWN_STATUS")).isEqualTo("UNKNOWN_STATUS");
    }
}
