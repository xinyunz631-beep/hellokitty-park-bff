package com.example.hellokitty.bff.crm;

import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCodeView;
import com.example.hellokitty.common.crm.CrmMemberProfileView;

import java.util.List;

/**
 * Maps internal CRM service DTOs to front-facing BFF DTOs.
 */
public final class BffCrmViews {

    private BffCrmViews() {
    }

    public static BffCrmMemberProfileView profile(CrmMemberProfileView view) {
        return profile(view, null);
    }

    public static BffCrmMemberProfileView profile(CrmMemberProfileView view, Integer favoriteCountOverride) {
        if (view == null) {
            return null;
        }
        return new BffCrmMemberProfileView(
                view.nickName(),
                view.avatarUrl(),
                view.phone(),
                view.idCardNo(),
                view.birthday(),
                view.gender(),
                view.regionCode(),
                view.regionName(),
                view.carPlateNo(),
                view.onlineStoreUrl(),
                view.levelCode(),
                view.levelName(),
                view.levelNo(),
                view.badgeColor(),
                view.iconUrl(),
                view.growthValue(),
                view.nextLevelCode(),
                view.nextLevelName(),
                view.nextLevelGrowth(),
                view.couponCount(),
                favoriteCountOverride == null ? view.favoriteCount() : favoriteCountOverride,
                view.distributionAmountCent(),
                view.status(),
                view.createdAt(),
                view.updatedAt()
        );
    }

    public static BffCrmMemberCenterView center(CrmMemberCenterView view) {
        return center(view, null);
    }

    public static BffCrmMemberCenterView center(CrmMemberCenterView view, Integer favoriteCountOverride) {
        if (view == null) {
            return null;
        }
        return new BffCrmMemberCenterView(profile(view.profile(), favoriteCountOverride), view.levels(), view.benefits());
    }

    public static BffCrmMemberAddressView address(CrmMemberAddressView view) {
        if (view == null) {
            return null;
        }
        return new BffCrmMemberAddressView(
                view.addressNo(),
                view.contactName(),
                view.phone(),
                view.provinceCode(),
                view.provinceName(),
                view.cityCode(),
                view.cityName(),
                view.districtCode(),
                view.districtName(),
                view.detailAddress(),
                view.defaultAddress(),
                view.status(),
                view.createdAt(),
                view.updatedAt()
        );
    }

    public static List<BffCrmMemberAddressView> addresses(List<CrmMemberAddressView> views) {
        if (views == null) {
            return null;
        }
        return views.stream().map(BffCrmViews::address).toList();
    }

    public static BffCrmMemberCodeView memberCode(CrmMemberCodeView view) {
        if (view == null) {
            return null;
        }
        return new BffCrmMemberCodeView(view.qrContent(), view.legacyBound(), view.updatedAt());
    }

    public static BffCrmLegacyMemberBindView legacyBind(CrmLegacyMemberBindView view) {
        if (view == null) {
            return null;
        }
        return new BffCrmLegacyMemberBindView(view.phone(), view.bound(), view.message(), view.updatedAt());
    }
}
