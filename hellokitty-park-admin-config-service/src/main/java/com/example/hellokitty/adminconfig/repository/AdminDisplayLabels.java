package com.example.hellokitty.adminconfig.repository;

import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Map;

/**
 * Centralized backend display labels for admin-config enum-like fields.
 */
final class AdminDisplayLabels {

    private AdminDisplayLabels() {
    }

    static void addDisplayFields(Map<String, Object> view, String... fieldNames) {
        if (view == null || fieldNames == null) {
            return;
        }
        for (String fieldName : fieldNames) {
            String rawValue = text(view.get(fieldName));
            if (!StringUtils.hasText(rawValue)) {
                continue;
            }
            String display = displayForField(fieldName, rawValue);
            view.putIfAbsent(fieldName + "Code", rawValue);
            view.put(fieldName + "Display", display);
        }
    }

    static String displayForField(String fieldName, String value) {
        return switch (fieldName) {
            case "couponStatus", "codeStatus", "beforeStatus", "afterStatus" -> couponStatus(value);
            case "refundReturnStatus" -> refundReturnStatus(value);
            case "businessType", "sceneType", "category", "bizType", "transactionType" -> businessType(value);
            case "todoType" -> todoType(value);
            case "paymentStatus" -> paymentStatus(value);
            case "pointsStatus" -> taskStatus(value);
            case "changeType" -> changeType(value);
            case "orderStatus", "frontendOrderStatus" -> orderStatus(value);
            case "fulfillmentStatus" -> fulfillmentStatus(value);
            case "fulfillmentType" -> fulfillmentType(value);
            case "refundStatus" -> refundStatus(value);
            case "riskStatus" -> riskStatus(value);
            case "reconciliationStatus" -> reconciliationStatus(value);
            case "entryType" -> entryType(value);
            case "aftersaleType" -> aftersaleType(value);
            case "aftersaleStatus" -> aftersaleStatus(value);
            case "logisticsStatus" -> logisticsStatus(value);
            case "reviewStatus" -> reviewStatus(value);
            case "verificationStatus" -> verificationStatus(value);
            case "stayStatus" -> stayStatus(value);
            case "publishStatus", "templateStatus" -> publishStatus(value);
            case "taskStatus", "syncStatus", "uploadStatus", "parseStatus", "batchStatus", "recipientStatus" ->
                    taskStatus(value);
            case "configType" -> configType(value);
            case "controlType" -> controlType(value);
            case "popupStatus" -> popupStatus(value);
            case "packageStatus", "schemeStatus" -> packageStatus(value);
            case "exportType", "importType", "adjustmentType", "cardType" -> objectType(value);
            case "type" -> operationType(value);
            case "couponType", "packageType", "giftType" -> couponType(value);
            case "memberType" -> memberType(value);
            case "platform" -> memberPlatform(value);
            case "gender" -> memberGender(value);
            case "sourceChannel" -> memberSourceChannel(value);
            case "memberTag" -> memberTag(value);
            case "memberProfileStatus" -> memberProfileStatus(value);
            case "source", "issueSource", "sourceType" -> source(value);
            case "paymentChannel", "payMethod" -> paymentChannel(value);
            case "channel", "relateChannel" -> channel(value);
            case "operationType", "eventType" -> operationType(value);
            case "operationStatus", "eventStatus", "transactionStatus" -> operationStatus(value);
            case "operatorType" -> operatorType(value);
            default -> fallback(value);
        };
    }

    static String commonStatus(String value) {
        return switch (key(value)) {
            case "enabled" -> "启用";
            case "disabled" -> "禁用";
            case "active" -> "生效";
            case "inactive" -> "停用";
            case "missing" -> "缺失";
            default -> fallback(value);
        };
    }

    static String couponStatus(String value) {
        return switch (key(value)) {
            case "available", "claimed", "active" -> "可用";
            case "locked" -> "已锁定";
            case "frozen" -> "已冻结";
            case "used", "redeemed", "writeoff", "writtenoff" -> "已核销";
            case "expired" -> "已过期";
            case "void", "voided", "invalid" -> "已作废";
            case "returned", "refundreturned" -> "已返还";
            case "unused", "waituse", "pendinguse" -> "待使用";
            case "partused", "partlyused", "partiallyused" -> "部分使用";
            case "refunded" -> "已退款";
            case "pendingactivation" -> "待激活";
            default -> fallback(value);
        };
    }

    static String refundReturnStatus(String value) {
        return switch (key(value)) {
            case "none", "notreturned", "unreturned" -> "未返还";
            case "pending", "returning" -> "待返还";
            case "pendingreview" -> "待人工审核";
            case "returned", "refundreturned" -> "已返还";
            case "voided", "void" -> "已作废";
            default -> fallback(value);
        };
    }

    static String businessType(String value) {
        return switch (key(value)) {
            case "ticket", "tickets" -> "门票";
            case "ticketorder" -> "门票订单";
            case "fastpassorder", "fastpass" -> "快速通订单";
            case "mall" -> "商城";
            case "mallorder" -> "商城订单";
            case "hotel" -> "酒店";
            case "hotelorder" -> "酒店订单";
            case "dining", "food", "restaurant" -> "餐饮";
            case "coupon", "couponexchange" -> "优惠券";
            case "manualadjust", "manualadjustment" -> "人工调整";
            case "storedvalue" -> "储值";
            case "kcoin", "points" -> "K币";
            case "all" -> "全场景";
            default -> fallback(value);
        };
    }

    static String todoType(String value) {
        return switch (key(value)) {
            case "payment" -> "待支付";
            case "order" -> "订单跟进";
            case "aftersale" -> "售后退款";
            case "fulfillment" -> "履约处理";
            case "review" -> "评价审核";
            case "risk" -> "风险处理";
            default -> fallback(value);
        };
    }

    static String paymentStatus(String value) {
        return switch (key(value)) {
            case "pending", "pendingpayment", "unpaid", "paying" -> "未支付";
            case "paid", "success", "succeeded" -> "已支付";
            case "refunding" -> "退款中";
            case "refunded" -> "退款成功";
            case "closed", "cancelled", "canceled" -> "已关闭";
            case "failed" -> "支付失败";
            default -> fallback(value);
        };
    }

    static String orderStatus(String value) {
        return switch (key(value)) {
            case "pending", "pendingpayment", "unpaid", "paying" -> "待支付";
            case "paid" -> "已支付";
            case "fulfilling", "waituse", "shipping" -> "履约中";
            case "fulfilled", "completed", "received" -> "已履约";
            case "used" -> "已使用";
            case "partused", "partlyused" -> "部分使用";
            case "refunding" -> "退款中";
            case "partrefunded", "partiallyrefunded" -> "部分退款";
            case "refunded" -> "退款成功";
            case "cancelled", "canceled" -> "已取消";
            case "closed" -> "已关闭";
            default -> fallback(value);
        };
    }

    static String fulfillmentStatus(String value) {
        return switch (key(value)) {
            case "pending", "todo", "waituse" -> "待履约";
            case "ticketready" -> "待核销";
            case "fulfilling" -> "履约中";
            case "shipping", "intransit" -> "配送中";
            case "fulfilled", "completed", "received" -> "已完成";
            case "used" -> "已核销";
            case "partused", "partlyused" -> "部分核销";
            case "reserved" -> "已预约";
            case "unused", "issued" -> "待核销";
            case "failed", "fail" -> "失败";
            case "refunded", "refundsuccess" -> "已退款";
            case "exception" -> "履约异常";
            case "cancelled", "canceled", "closed" -> "已关闭";
            default -> fallback(value);
        };
    }

    static String refundStatus(String value) {
        return switch (key(value)) {
            case "none", "norefund" -> "无退款";
            case "pending" -> "待提交";
            case "processing", "refunding" -> "退款中";
            case "partrefunded", "partiallyrefunded" -> "部分退款";
            case "success", "succeeded", "refunded" -> "退款成功";
            case "failed" -> "退款失败";
            default -> fallback(value);
        };
    }

    static String reconciliationStatus(String value) {
        return switch (key(value)) {
            case "matched", "balanced", "success" -> "已平账";
            case "pending", "waiting" -> "待对账";
            case "refund" -> "有退款";
            case "exception", "mismatch", "failed" -> "异常";
            default -> fallback(value);
        };
    }

    static String entryType(String value) {
        return switch (key(value)) {
            case "payment", "pay", "income" -> "收款";
            case "refund", "expense" -> "退款";
            default -> fallback(value);
        };
    }

    static String riskStatus(String value) {
        return switch (key(value)) {
            case "pending", "open", "unhandled" -> "待处理";
            case "processing" -> "处理中";
            case "resolved", "closed" -> "已处理";
            case "ignored" -> "已忽略";
            default -> fallback(value);
        };
    }

    static String aftersaleType(String value) {
        return switch (key(value)) {
            case "refund" -> "退款";
            case "return", "returnrefund" -> "退货退款";
            case "exchange" -> "换货";
            default -> fallback(value);
        };
    }

    static String aftersaleStatus(String value) {
        return switch (key(value)) {
            case "pending", "pendingreview", "waiting" -> "待审核";
            case "approved" -> "已同意";
            case "rejected" -> "已拒绝";
            case "processing" -> "处理中";
            case "completed", "finished" -> "已完成";
            case "cancelled", "canceled", "closed" -> "已关闭";
            default -> fallback(value);
        };
    }

    static String logisticsStatus(String value) {
        return switch (key(value)) {
            case "pendingshipment", "pending", "waiting" -> "待发货";
            case "intransit", "shipping" -> "运输中";
            case "delivered", "received", "completed" -> "已签收";
            case "exception" -> "物流异常";
            default -> fallback(value);
        };
    }

    static String reviewStatus(String value) {
        return switch (key(value)) {
            case "pending", "pendingreview" -> "待审核";
            case "approved", "published" -> "已通过";
            case "rejected" -> "已拒绝";
            case "hidden", "offline" -> "已隐藏";
            default -> fallback(value);
        };
    }

    static String verificationStatus(String value) {
        return switch (key(value)) {
            case "success", "succeeded" -> "核销成功";
            case "failed", "fail" -> "核销失败";
            case "processing", "pending" -> "处理中";
            default -> fallback(value);
        };
    }

    static String stayStatus(String value) {
        return switch (key(value)) {
            case "reserved", "pending" -> "待入住";
            case "checkedin", "inhouse" -> "入住中";
            case "checkedout", "completed" -> "已离店";
            case "cancelled", "canceled" -> "已取消";
            default -> fallback(value);
        };
    }

    static String publishStatus(String value) {
        return switch (key(value)) {
            case "draft" -> "草稿";
            case "pendingreview", "waitingreview" -> "待审核";
            case "published", "active", "enabled" -> "已发布";
            case "offline", "disabled" -> "已下线";
            case "archived" -> "已归档";
            case "paused" -> "已暂停";
            default -> fallback(value);
        };
    }

    static String taskStatus(String value) {
        return switch (key(value)) {
            case "queued", "waiting", "pending" -> "排队中";
            case "processing", "running" -> "处理中";
            case "completed", "finished", "success", "succeeded" -> "已完成";
            case "partiallycompleted", "partialfailed" -> "部分完成";
            case "failed" -> "失败";
            case "canceled", "cancelled" -> "已取消";
            case "draft" -> "草稿";
            case "active" -> "启用";
            default -> fallback(value);
        };
    }

    static String popupStatus(String value) {
        return switch (key(value)) {
            case "pending" -> "待展示";
            case "shown" -> "已展示";
            case "confirmed" -> "已确认";
            case "skipped" -> "已跳过";
            default -> fallback(value);
        };
    }

    static String configType(String value) {
        return switch (key(value)) {
            case "optionlist" -> "选项列表";
            case "singlevalue" -> "单值配置";
            default -> fallback(value);
        };
    }

    static String controlType(String value) {
        return switch (key(value)) {
            case "select" -> "下拉选择";
            case "radio" -> "单选";
            case "checkbox" -> "多选";
            case "switch" -> "开关";
            case "input", "text" -> "文本输入";
            case "textarea" -> "多行文本";
            case "number" -> "数字输入";
            default -> fallback(value);
        };
    }

    static String packageStatus(String value) {
        return switch (key(value)) {
            case "available", "active", "enabled" -> "可用";
            case "partiallyused", "partlyused" -> "部分使用";
            case "used", "redeemed" -> "已核销";
            case "expired" -> "已过期";
            case "voided", "void" -> "已作废";
            case "disabled" -> "停用";
            default -> fallback(value);
        };
    }

    static String objectType(String value) {
        return switch (key(value)) {
            case "profile", "profiles" -> "会员档案";
            case "address" -> "地址";
            case "code" -> "会员码";
            case "change" -> "变更记录";
            case "blacklist" -> "黑名单";
            case "asset", "assetadjustment" -> "资产调整";
            case "storedvalue" -> "储值资产";
            case "points" -> "积分";
            case "couponinstances" -> "优惠券实例";
            default -> fallback(value);
        };
    }

    static String couponType(String value) {
        return switch (key(value)) {
            case "amount", "cash", "voucher" -> "代金券";
            case "discount" -> "折扣券";
            case "exchange" -> "兑换券";
            case "ticket" -> "门票券";
            case "gift" -> "礼品券";
            default -> fallback(value);
        };
    }

    static String memberType(String value) {
        return switch (key(value)) {
            case "visitor" -> "普通游客";
            case "member" -> "会员";
            case "paidmember" -> "付费会员";
            default -> fallback(value);
        };
    }

    static String memberPlatform(String value) {
        return switch (key(value)) {
            case "wechat", "weixin" -> "微信";
            case "wechatminiprogram", "miniprogram" -> "微信小程序";
            case "h5" -> "H5";
            case "offline" -> "线下";
            default -> fallback(value);
        };
    }

    static String memberGender(String value) {
        return switch (key(value)) {
            case "male", "m" -> "男";
            case "female", "f" -> "女";
            case "unknown" -> "未知";
            default -> fallback(value);
        };
    }

    static String memberSourceChannel(String value) {
        return switch (key(value)) {
            case "miniprogram", "wechatminiprogram" -> "微信小程序";
            case "admin" -> "管理端";
            case "wechat", "weixin" -> "微信生态";
            case "ota" -> "OTA 渠道";
            case "offline" -> "线下场景";
            case "offlinemanual", "manual" -> "线下手工补录";
            case "import", "groupimport" -> "批量导入";
            case "legacyimport" -> "老会员导入";
            case "corporate" -> "企业客户";
            case "merchantservice" -> "商户服务";
            default -> fallback(value);
        };
    }

    static String memberTag(String value) {
        return switch (key(value)) {
            case "legacyimport" -> "老会员导入";
            case "groupimport" -> "批量导入";
            case "offlinemanual" -> "线下手工补录";
            case "miniprogram", "wechatminiprogram" -> "微信小程序";
            case "wechat", "weixin" -> "微信生态";
            case "corporate" -> "企业客户";
            case "merchantservice" -> "商户服务";
            default -> fallback(value);
        };
    }

    static String memberProfileStatus(String value) {
        return switch (key(value)) {
            case "active", "enabled", "normal" -> "正常";
            case "silent" -> "沉默";
            case "disabled", "disable", "inactive" -> "停用";
            default -> fallback(value);
        };
    }

    static String source(String value) {
        return switch (key(value)) {
            case "claim" -> "领券";
            case "exchange" -> "兑换";
            case "manual" -> "人工发放";
            case "batch" -> "批量发放";
            case "api" -> "API";
            case "miniprogram", "wechatminiprogram" -> "微信小程序";
            case "newusergift" -> "新人注册礼";
            case "ticketorder" -> "门票订单";
            case "mallorder" -> "商城订单";
            case "hotelorder" -> "酒店订单";
            case "manualadjust", "manualadjustment" -> "人工调整";
            case "merchantadmin", "admin" -> "商家后台";
            case "legacybinduat", "legacybind" -> "老会员绑定";
            case "wechat" -> "微信";
            default -> fallback(value);
        };
    }

    static String channel(String value) {
        return switch (key(value)) {
            case "wechat", "weixin" -> "微信";
            case "wechatpay" -> "微信支付";
            case "alipay" -> "支付宝";
            case "miniprogram", "wechatminiprogram" -> "微信小程序";
            case "offline" -> "线下";
            case "admin", "merchantadmin" -> "后台";
            case "ota" -> "OTA";
            default -> fallback(value);
        };
    }

    static String paymentChannel(String value) {
        return switch (key(value)) {
            case "wechat", "weixin", "wechatpay" -> "微信支付";
            case "alipay", "alipaypay" -> "支付宝";
            case "cash" -> "现金";
            case "bankcard", "card" -> "银行卡";
            case "balance", "storedvalue" -> "余额支付";
            case "kcoin", "points" -> "K币支付";
            case "actcoin", "activitycoin" -> "活动币支付";
            case "pos" -> "POS支付";
            default -> fallback(value);
        };
    }

    static String changeType(String value) {
        return switch (key(value)) {
            case "increase", "add", "plus" -> "增加";
            case "decrease", "deduct", "minus" -> "扣减";
            case "adjust", "manualadjust", "manualadjustment" -> "调整";
            case "freeze" -> "冻结";
            case "unfreeze" -> "解冻";
            default -> fallback(value);
        };
    }

    static String operationType(String value) {
        return switch (key(value)) {
            case "verify", "writeoff" -> "核销";
            case "void" -> "作废";
            case "resend" -> "补发";
            case "adjustasset" -> "资产调整";
            case "balanceclear" -> "余额清零";
            case "freezeasset" -> "冻结资产";
            case "unfreezeasset" -> "解冻资产";
            case "losscard" -> "挂失卡";
            case "unlosscard" -> "解挂卡";
            case "voidcard" -> "作废卡";
            case "changebindingstore" -> "变更归属门店";
            case "refundreturn" -> "退款返还";
            case "extend" -> "延期";
            case "freeze" -> "冻结";
            case "unfreeze" -> "解冻";
            case "unlock" -> "解锁";
            case "payment", "paid" -> "支付";
            case "refund" -> "退款";
            case "fulfillment" -> "履约";
            case "malldelivery" -> "商城配送";
            case "ticketvoucher" -> "票务凭证";
            case "annualcardasset" -> "年卡资产";
            case "localfastpassvoucher" -> "快速通凭证";
            case "manualadjust", "manualadjustment" -> "人工调整";
            default -> fallback(value);
        };
    }

    static String fulfillmentType(String value) {
        return switch (key(value)) {
            case "malldelivery" -> "商城配送";
            case "ticketvoucher" -> "票务凭证";
            case "ticketcode" -> "门票出票";
            case "annualcardasset" -> "年卡资产";
            case "localfastpassvoucher" -> "快速通凭证";
            case "mallpickup" -> "商城自提";
            case "hotelexchange" -> "酒店兑换";
            default -> fallback(value);
        };
    }

    static String orderStatusEventName(String eventType, String fallbackName) {
        return switch (key(eventType)) {
            case "create" -> "订单创建";
            case "paymentstarted" -> "发起支付";
            case "paymentpaid", "payment", "pay" -> "支付成功";
            case "fulfillment" -> "票务出票";
            case "fulfillmentfailed" -> "履约失败";
            case "zhiyoubaoticketissuefailed", "orderzhiyoubaoissuefailed" -> "智游宝出票失败";
            case "autorefundafterticketissueprocessing" -> "出票失败自动退款中";
            case "autorefundafterticketissuefailed" -> "出票失败自动退款完成";
            case "autorefundafterhotelpackageticketissueprocessing" -> "酒店套餐出票失败自动退款中";
            case "autorefundafterhotelpackageticketissuefailed" -> "酒店套餐出票失败自动退款完成";
            case "autorefundaftershendauploadprocessing" -> "深大上传失败自动退款中";
            case "autorefundaftershendauploadfailed" -> "深大上传失败自动退款完成";
            case "zhiyoubaoorderstatuscallback" -> "智游宝回调";
            case "zhiyoubaoorderstatuscallbackignored" -> "智游宝回调已忽略";
            case "cancel", "canceled", "cancelled" -> "订单取消";
            case "refund", "refunded" -> "退款处理";
            default -> StringUtils.hasText(fallbackName) ? fallbackName : "订单状态变更";
        };
    }

    /**
     * Translate known operation/refund reason codes shown on order timeline remarks.
     */
    static String operationRemark(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String trimmed = value.trim();
        return switch (key(trimmed)) {
            case "zhiyoubaoissuefailed", "orderzhiyoubaoissuefailed" -> "智游宝出票失败，系统已自动退款";
            case "zhiyoubaoissuefailedpaymentbypassed" -> "智游宝出票失败（支付旁路）";
            case "autorefundafterticketissuefailed" -> "出票失败自动退款完成";
            case "autorefundafterticketissueprocessing" -> "出票失败自动退款处理中";
            default -> trimmed;
        };
    }

    static String operationStatus(String value) {
        return switch (key(value)) {
            case "success", "succeeded", "completed" -> "成功";
            case "failed", "fail" -> "失败";
            case "pending", "processing" -> "处理中";
            case "pendingreview", "waitingreview" -> "待审核";
            case "approved" -> "已同意";
            case "rejected" -> "已拒绝";
            case "refunding", "refundpending", "refundprocessing" -> "退款中";
            case "refunded", "refundsuccess" -> "退款成功";
            case "partrefunded", "partiallyrefunded" -> "部分退款";
            case "fulfilling" -> "履约中";
            case "waituse", "ticketready", "unused", "issued" -> "待核销";
            case "partused", "partlyused", "partial" -> "部分核销";
            case "used" -> "已核销";
            case "fulfilled", "received" -> "已履约";
            case "paid" -> "已支付";
            case "pendingpayment", "paying" -> "待支付";
            case "cancelled", "canceled" -> "已取消";
            case "closed" -> "已关闭";
            default -> fallback(value);
        };
    }

    static String packageItemStatus(String value) {
        return switch (key(value)) {
            case "used" -> "已核销";
            case "partial", "partused", "partlyused" -> "部分核销";
            case "failed", "fail" -> "失败";
            case "issued" -> "已发券";
            case "unused", "waituse", "ticketready" -> "待核销";
            case "refunding", "refundpending", "refundprocessing" -> "退款中";
            case "refunded", "refundsuccess" -> "已退款";
            default -> fallback(value);
        };
    }

    static String operatorType(String value) {
        return switch (key(value)) {
            case "admin", "operator" -> "后台操作";
            case "system" -> "系统";
            case "user", "member" -> "用户";
            case "device" -> "设备";
            case "thirdparty", "thirdpartysystem" -> "三方系统";
            default -> fallback(value);
        };
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String key(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return value.trim()
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "")
                .toLowerCase(Locale.ROOT);
    }

    private static String fallback(String value) {
        return StringUtils.hasText(value) ? value.trim() : "-";
    }
}
