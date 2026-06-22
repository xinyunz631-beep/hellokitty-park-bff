package com.example.hellokitty.bff.crm;

/**
 * 小程序成长值流水。
 */
public record BffCrmGrowthRecordView(
        String id,
        String title,
        long value,
        String time
) {
}
