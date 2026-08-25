package com.example.hellokitty.common.purchase;

/**
 * 套餐子项 / 兑换券明细的一行。
 */
public record PackageItemDetailLine(
        String name,
        Integer quantity,
        String unit,
        String text
) {
}
