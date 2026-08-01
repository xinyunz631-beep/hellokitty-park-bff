package com.example.hellokitty.adminconfig.client.kimi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

/**
 * Kimi 对自然语言调价指令的结构化解析结果。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record KimiPriceChangeParse(
        Boolean supported,
        String summary,
        String reason,
        String intent,
        String queryTargetName,
        String queryDate,
        List<KimiPriceChangeOperation> operations
) {

    public KimiPriceChangeParse(
            Boolean supported,
            String summary,
            String reason,
            List<KimiPriceChangeOperation> operations
    ) {
        this(supported, summary, reason, null, null, null, operations);
    }

    public List<KimiPriceChangeOperation> safeOperations() {
        return operations == null ? List.of() : operations;
    }

    /**
     * 纯查询意图，缺省按 PRICE_CHANGE 处理。
     */
    public boolean queryIntent() {
        return "QUERY".equalsIgnoreCase(intent);
    }

    /**
     * 单条调价操作，金额为元。
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record KimiPriceChangeOperation(
            String domain,
            String targetName,
            String productName,
            String skuName,
            String hotelName,
            String roomTypeName,
            String ratePlanName,
            String startDate,
            String endDate,
            List<Integer> weekdays,
            BigDecimal priceYuan
    ) {
    }
}
