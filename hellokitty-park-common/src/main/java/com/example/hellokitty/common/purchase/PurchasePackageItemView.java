package com.example.hellokitty.common.purchase;

/**
 * 购票菜单/详情里的套餐子项，给小程序展示结算价和赠品标识。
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
        String giftText
) {
}
