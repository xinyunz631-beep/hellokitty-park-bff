package com.example.hellokitty.promotion.runtime.marketing;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理后台营销中心通用记录。
 */
public final class MarketingRuntimeRecords {

    private MarketingRuntimeRecords() {
    }

    @Schema(description = "营销中心配置记录。字段按前端 Marketing* 类型原样展开。")
    public static final class MarketingRecord extends LinkedHashMap<String, Object> {

        public MarketingRecord() {
            super();
        }

        public MarketingRecord(Map<String, Object> fields) {
            super(fields == null ? Map.of() : fields);
        }
    }
}
