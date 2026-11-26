package com.example.hellokitty.common.crm;

import java.util.List;

/**
 * 当前用户按模板查询或累加后的订阅消息次数响应。
 *
 * @param templateId     仅查询/累加单个模板时返回该模板 ID，多个模板时为 null
 * @param hasQuota       所有请求的模板是否均有可用次数（remainingCount > 0）
 * @param remainingCount 单个模板时为该模板剩余次数；多个模板时为所有请求模板的最小剩余次数
 * @param items          按请求顺序返回的各模板明细
 */
public record CrmMemberSubscribeQuotaView(
        String templateId,
        boolean hasQuota,
        int remainingCount,
        List<CrmMemberSubscribeQuotaItemView> items
) {
}
