package com.example.hellokitty.common.purchase;

import java.util.List;

/**
 * 购票菜单/详情里的套餐子项，给小程序展示结算价、赠品标识和套餐/券明细。
 */
public record PurchasePackageItemView(
        String itemNo,
        String itemType,
        String itemTypeText,
        String itemName,
        int quantity,
        Long unitOriginalPriceCent,
        Long unitSettlePriceCent,
        boolean gift,
        String giftText,
        List<String> includes,
        List<PackageItemDetailGroup> itemDetails
) {
    public PurchasePackageItemView(
            String itemNo,
            String itemType,
            String itemTypeText,
            String itemName,
            int quantity,
            Long unitOriginalPriceCent,
            Long unitSettlePriceCent,
            boolean gift,
            String giftText
    ) {
        this(
                itemNo,
                itemType,
                itemTypeText,
                itemName,
                quantity,
                unitOriginalPriceCent,
                unitSettlePriceCent,
                gift,
                giftText,
                List.of(),
                List.of()
        );
    }
}
