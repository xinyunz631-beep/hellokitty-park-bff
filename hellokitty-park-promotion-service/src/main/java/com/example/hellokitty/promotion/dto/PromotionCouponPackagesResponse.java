package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.util.List;

/**
 * 小程序可领取券包列表响应。
 */
public record PromotionCouponPackagesResponse(
        PromotionSceneType sceneType,
        List<PromotionMemberCouponPackageView> packages,
        List<PromotionCouponPackageView> claimablePackages
) {
}
