package com.example.hellokitty.adminconfig.dto.marketing;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理后台三方券库存记录。
 */
public final class ThirdPartyCouponRecords {

    private ThirdPartyCouponRecords() {
    }

    @Schema(description = "三方券模板、批次、上传记录、码库存或导出任务记录。")
    public static final class ThirdPartyCouponRecord extends LinkedHashMap<String, Object> {

        public ThirdPartyCouponRecord() {
            super();
        }

        public ThirdPartyCouponRecord(Map<String, Object> fields) {
            super(fields == null ? Map.of() : fields);
        }
    }
}
