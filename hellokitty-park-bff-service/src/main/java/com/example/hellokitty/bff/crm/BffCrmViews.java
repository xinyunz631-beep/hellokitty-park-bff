package com.example.hellokitty.bff.crm;

import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCodeView;
import com.example.hellokitty.common.crm.CrmMemberGrowthLevelView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRecordView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRuleSectionView;
import com.example.hellokitty.common.crm.CrmMemberGrowthView;
import com.example.hellokitty.common.crm.CrmMemberProfileView;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Maps internal CRM service DTOs to front-facing BFF DTOs.
 */
public final class BffCrmViews {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter GROWTH_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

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
                view.memberSchemeId(),
                view.memberSchemeName(),
                view.levelCode(),
                view.levelName(),
                view.levelNo(),
                view.badgeColor(),
                view.iconUrl(),
                view.growthValue(),
                view.nextLevelCode(),
                view.nextLevelName(),
                view.nextLevelGrowth(),
                view.pointsBalance(),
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

    public static BffCrmGrowthView growth(CrmMemberGrowthView view) {
        if (view == null) {
            return null;
        }
        return new BffCrmGrowthView(
                view.backgroundImageSrc(),
                view.avatarImageSrc(),
                new BffCrmGrowthMemberView(view.member().levelId(), view.member().growthValue()),
                growthLevels(view.levels()),
                view.levelRuleIntro(),
                growthRuleSections(view.growthRuleSections()),
                growthRecords(view.growthRecords())
        );
    }

    public static List<BffCrmGrowthRecordView> growthRecords(List<CrmMemberGrowthRecordView> views) {
        if (views == null) {
            return null;
        }
        return views.stream()
                .map(view -> new BffCrmGrowthRecordView(
                        view.id(),
                        view.title(),
                        view.value(),
                        view.occurredAt() == null ? null : view.occurredAt().atZoneSameInstant(DEFAULT_ZONE).format(GROWTH_TIME_FORMATTER)
                ))
                .toList();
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

    private static List<BffCrmGrowthLevelView> growthLevels(List<CrmMemberGrowthLevelView> views) {
        if (views == null) {
            return null;
        }
        return views.stream()
                .map(view -> new BffCrmGrowthLevelView(
                        view.id(),
                        view.levelNo(),
                        view.name(),
                        view.growthThreshold(),
                        view.themeColor()
                ))
                .toList();
    }

    private static List<BffCrmGrowthRuleSectionView> growthRuleSections(List<CrmMemberGrowthRuleSectionView> views) {
        if (views == null) {
            return null;
        }
        return views.stream()
                .map(view -> new BffCrmGrowthRuleSectionView(view.id(), view.title(), view.content()))
                .toList();
    }
}
