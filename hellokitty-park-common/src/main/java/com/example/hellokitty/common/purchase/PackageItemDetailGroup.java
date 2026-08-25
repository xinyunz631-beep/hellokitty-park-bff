package com.example.hellokitty.common.purchase;

import java.util.List;

/**
 * 套餐子项 / 兑换券明细分组。餐饮按饮品、主食等分类；电子券可只分一组。
 */
public record PackageItemDetailGroup(
        String category,
        List<PackageItemDetailLine> items
) {
}
