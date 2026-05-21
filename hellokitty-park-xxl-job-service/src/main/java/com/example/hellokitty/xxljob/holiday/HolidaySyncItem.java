package com.example.hellokitty.xxljob.holiday;

import java.time.LocalDate;

/**
 * 从外部接口解析后的节假日数据。
 *
 * @param holidayDate        日期
 * @param holidayName        日期名称
 * @param holidayType        日期类型
 * @param promotionAvailable 当天是否允许促销
 * @param sourceCode         外部接口原始编码
 * @param description        同步说明
 */
public record HolidaySyncItem(
        LocalDate holidayDate,
        String holidayName,
        String holidayType,
        boolean promotionAvailable,
        String sourceCode,
        String description
) {
}
