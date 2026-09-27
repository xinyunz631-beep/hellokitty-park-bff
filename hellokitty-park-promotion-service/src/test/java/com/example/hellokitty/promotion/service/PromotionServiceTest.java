package com.example.hellokitty.promotion.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.promotion.OrderCouponFactView;
import com.example.hellokitty.promotion.domain.PromotionItemType;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.domain.PromotionSnapshotStatus;
import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.dto.PromotionConfirmRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponClaimRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponClaimResponse;
import com.example.hellokitty.promotion.dto.PromotionCouponExchangeRequest;
import com.example.hellokitty.promotion.dto.PromotionLockRequest;
import com.example.hellokitty.promotion.dto.PromotionLockResponse;
import com.example.hellokitty.promotion.dto.PromotionCouponRefundReturnRequest;
import com.example.hellokitty.promotion.dto.PromotionQuoteItem;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import com.example.hellokitty.promotion.dto.PromotionQuoteResponse;
import com.example.hellokitty.promotion.dto.PromotionMemberCouponsResponse;
import com.example.hellokitty.promotion.dto.PromotionReleaseRequest;
import com.example.hellokitty.promotion.dto.PromotionSnapshotResponse;
import com.example.hellokitty.promotion.mapper.PromotionSnapshotMapper;
import com.example.hellokitty.promotion.repository.MockPromotionDataRepository;
import com.example.hellokitty.promotion.repository.PromotionDataRepository;
import com.example.hellokitty.promotion.repository.NoopPromotionHolidayCache;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponClaimOperationRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponTemplateRecord;
import com.example.hellokitty.promotion.repository.model.PromotionRefundReturnOperationRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class PromotionServiceTest {

    private PromotionMockData mockData;

    private PromotionService promotionService;

    @BeforeEach
    void setUp() {
        mockData = new PromotionMockData();
        promotionService = new PromotionService(
                new MockPromotionRuleEngine(),
                new MockPromotionDataRepository(mockData),
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );
    }

    @Test
    void ticketQuoteShouldApplyPackageAndCoupon() {
        PromotionQuoteResponse response = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.TICKET,
                "USER10001",
                "VIP",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "TICKET_ADULT", PromotionItemType.TICKET, "成人票", "ADULT_TICKET", null, 19900, 1, Map.of("visitDate", "2026-05-01")),
                        new PromotionQuoteItem("L2", "TICKET_CHILD", PromotionItemType.TICKET, "儿童票", "CHILD_TICKET", null, 9900, 1, Map.of("visitDate", "2026-05-01"))
                ),
                0,
                List.of("CP_TICKET_BIRTHDAY_50"),
                Map.of("visitDate", "2026-05-01")
        ));

        assertThat(response.sceneType()).isEqualTo(PromotionSceneType.TICKET);
        assertThat(response.quoteSnapshotNo()).startsWith("QUOTE");
        assertThat(response.discountAmountCent()).isGreaterThan(0);
        assertThat(response.payableAmountCent()).isLessThan(response.originalAmountCent());
        assertThat(response.appliedDiscounts())
                .extracting("discountCode")
                .contains("ACT_TICKET_FAMILY_PACKAGE", "CP_TICKET_BIRTHDAY_50");
    }

    @Test
    void claimCouponShouldReturnSameCouponForSameIdempotentKey() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponTemplateRecord template = new PromotionCouponTemplateRecord();
        template.setTemplateNo("TPL_FREE");
        template.setTemplateName("免费领券");
        template.setSceneType("MALL");
        template.setCouponType("AMOUNT");
        template.setThresholdAmountCent(0L);
        template.setDiscountAmountCent(1000L);
        template.setValidityType("FIXED");
        template.setValidStartAt(OffsetDateTime.parse("2026-06-01T00:00:00+08:00"));
        template.setValidEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));
        repository.claimableTemplates = List.of(template);
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        PromotionCouponClaimResponse first = service.claimCoupon(new PromotionCouponClaimRequest(
                "USER10001",
                "TPL_FREE",
                "claim_activity_001",
                "免费领券活动",
                "mp-key-001"
        ));
        PromotionCouponClaimResponse second = service.claimCoupon(new PromotionCouponClaimRequest(
                "USER10001",
                "TPL_FREE",
                "claim_activity_001",
                "免费领券活动",
                "mp-key-001"
        ));

        assertThat(second.coupon().couponNo()).isEqualTo(first.coupon().couponNo());
        assertThat(repository.issueCount).isEqualTo(1);
    }

    @Test
    void exchangeCouponShouldNormalizeSubmittedExchangeCode() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponTemplateRecord template = new PromotionCouponTemplateRecord();
        template.setTemplateNo("TPL_EXCHANGE");
        template.setTemplateName("兑换券");
        template.setSceneType("MALL");
        template.setCouponType("AMOUNT");
        template.setThresholdAmountCent(0L);
        template.setDiscountAmountCent(1000L);
        template.setValidityType("FIXED");
        template.setValidStartAt(OffsetDateTime.parse("2026-06-01T00:00:00+08:00"));
        template.setValidEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));
        repository.exchangeTemplate = template;
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        PromotionCouponClaimResponse response = service.exchangeCoupon(new PromotionCouponExchangeRequest(
                "USER10001",
                " ab7k-q2mx "
        ));

        assertThat(response.coupon().templateNo()).isEqualTo("TPL_EXCHANGE");
        assertThat(repository.lastLockedExchangeCode).isEqualTo("AB7KQ2MX");
        assertThat(repository.lastMarkedExchangeCode).isEqualTo("AB7KQ2MX");
        assertThat(repository.lastMarkedExchangeUserId).isEqualTo("USER10001");
        assertThat(repository.lastMarkedExchangeCouponNo).isEqualTo(response.coupon().couponNo());
    }

    @Test
    void mallQuoteShouldApplyOrderDiscountCouponAndFreightDiscount() {
        PromotionQuoteResponse response = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                "VIP",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "SKU_KITTY_BAG", PromotionItemType.SKU, "HelloKitty 双肩包", "BAG", "HELLOKITTY", 15900, 1, Map.of()),
                        new PromotionQuoteItem("L2", "SKU_KITTY_CUP", PromotionItemType.SKU, "HelloKitty 水杯", "CUP", "HELLOKITTY", 6900, 1, Map.of())
                ),
                1200,
                List.of("CP_MALL_PLATFORM_20"),
                Map.of("province", "Shanghai")
        ));

        assertThat(response.discountAmountCent()).isEqualTo(6200);
        assertThat(response.freightDiscountCent()).isEqualTo(1200);
        assertThat(response.appliedDiscounts())
                .extracting("discountCode")
                .contains("ACT_MALL_ORDER_200_30", "ACT_MALL_FREE_FREIGHT", "CP_MALL_PLATFORM_20");
    }

    @Test
    void quoteShouldSkipMemberCouponsWhenMemberCheckoutIsFalse() {
        PromotionQuoteResponse response = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                null,
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "SKU_KITTY_BAG", PromotionItemType.SKU, "HelloKitty 双肩包", "BAG", "HELLOKITTY", 15900, 1, Map.of()),
                        new PromotionQuoteItem("L2", "SKU_KITTY_CUP", PromotionItemType.SKU, "HelloKitty 水杯", "CUP", "HELLOKITTY", 6900, 1, Map.of())
                ),
                1200,
                List.of("CP_MALL_PLATFORM_20"),
                Map.of("memberCheckout", "false")
        ));

        assertThat(response.availableCoupons()).isEmpty();
        assertThat(response.appliedDiscounts())
                .extracting("discountCode")
                .doesNotContain("CP_MALL_PLATFORM_20");
    }

    @Test
    void mallQuoteShouldApplyMemberLevelDiscountFromActivityPercent() {
        PromotionQuoteResponse response = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                "L1",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "H5MALL_PRODUCT_10707067101", PromotionItemType.SKU, "三丽鸥美乐蒂公仔泡泡枪", "TOY", "HELLOKITTY", 7900, 1, Map.of()),
                        new PromotionQuoteItem("L2", "H5MALL_PRODUCT_10906070700", PromotionItemType.SKU, "MM三丽鸥系列卡尼太空杯720ML", "CUP", "HELLOKITTY", 7900, 2, Map.of())
                ),
                1000,
                List.of(),
                Map.of("province", "Shanghai")
        ));

        assertThat(response.discountAmountCent()).isEqualTo(4474);
        assertThat(response.freightDiscountCent()).isEqualTo(1000);
        assertThat(response.payableAmountCent()).isEqualTo(20226);
        assertThat(response.appliedDiscounts())
                .extracting("discountCode", "discountAmountCent")
                .contains(
                        tuple("ACT_MALL_ORDER_200_30", 3000L),
                        tuple("ACT_MALL_MEMBER_L1_98", 474L),
                        tuple("ACT_MALL_FREE_FREIGHT", 1000L)
                );
    }

    @Test
    void diningQuoteShouldApplyItemPackageOrderCouponAndDeliveryDiscount() {
        PromotionQuoteResponse response = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.DINING,
                "USER10001",
                "NORMAL",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "DISH_BURGER", PromotionItemType.DISH, "主题汉堡", "MAIN", null, 6800, 1, Map.of("storeId", "STORE01")),
                        new PromotionQuoteItem("L2", "DISH_DRINK", PromotionItemType.DISH, "草莓饮品", "DRINK", null, 2800, 1, Map.of("storeId", "STORE01")),
                        new PromotionQuoteItem("L3", "DISH_FRIES", PromotionItemType.DISH, "薯条", "SNACK", null, 1800, 1, Map.of("storeId", "STORE01"))
                ),
                600,
                List.of("CP_DINING_10"),
                Map.of("deliveryType", "DELIVERY")
        ));

        assertThat(response.discountAmountCent()).isGreaterThanOrEqualTo(3100);
        assertThat(response.freightDiscountCent()).isEqualTo(600);
        assertThat(response.appliedDiscounts())
                .extracting("discountCode")
                .contains("ACT_DINING_AB_10_OFF", "ACT_DINING_ORDER_100_10", "CP_DINING_10")
                .doesNotContain("ACT_DINING_MAIN_5_OFF");
        assertThat(response.mutualExclusionMessages())
                .anyMatch(message -> message.contains("主食每份立减5元"));
    }

    @Test
    void quoteShouldExposeSelectedCouponTargetIds() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(new MemberCoupon(
                "CP_DINING_TARGET",
                "TPL_DINING_TARGET",
                "餐饮兑换券",
                "openid-1",
                PromotionSceneType.DINING,
                "gift",
                0,
                5000,
                "COUPON_DINING",
                "ITEM",
                List.of("20100066527"),
                false,
                true,
                OffsetDateTime.now().plusDays(1),
                CouponStatus.AVAILABLE
        ));
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.DINING,
                "openid-1",
                "NORMAL",
                "POS",
                List.of(new PromotionQuoteItem(
                        "1",
                        "20100066527",
                        PromotionItemType.DISH,
                        "餐饮兑换商品",
                        null,
                        null,
                        5000,
                        1,
                        Map.of()
                )),
                0,
                List.of("CP_DINING_TARGET"),
                Map.of()
        ));

        assertThat(response.availableCoupons()).singleElement().satisfies(coupon -> {
            assertThat(coupon.selected()).isTrue();
            assertThat(coupon.couponType()).isEqualTo("gift");
            assertThat(coupon.targetScope()).isEqualTo("ITEM");
            assertThat(coupon.targetIds()).containsExactly("20100066527");
        });
    }

    @Test
    void percentCouponShouldDiscountMatchingTicketByHalf() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(weekdayPercentCoupon("50.00", null));
        PromotionService service = promotionService(repository);

        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.TICKET,
                "openid-1",
                "NORMAL",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem(
                                "L1",
                                "10940",
                                PromotionItemType.TICKET,
                                "成人票（1日升级2日）",
                                "ADULT_TICKET",
                                null,
                                27000,
                                1,
                                Map.of("visitDate", "2026-08-19")
                        ),
                        new PromotionQuoteItem(
                                "L2",
                                "10943",
                                PromotionItemType.TICKET,
                                "当日成人票",
                                "ADULT_TICKET",
                                null,
                                29000,
                                1,
                                Map.of("visitDate", "2026-08-19")
                        )
                ),
                0,
                List.of("CP_TICKET_PERCENT_50"),
                Map.of("visitDate", "2026-08-19")
        ));

        assertThat(response.discountAmountCent()).isEqualTo(13500);
        assertThat(response.payableAmountCent()).isEqualTo(42500);
        assertThat(response.appliedDiscounts()).singleElement().satisfies(discount -> {
            assertThat(discount.discountType()).isEqualTo("COUPON_PERCENT");
            assertThat(discount.discountAmountCent()).isEqualTo(13500);
            assertThat(discount.affectedLineNos()).containsExactly("L1");
        });
        assertThat(response.availableCoupons()).singleElement().satisfies(coupon -> {
            assertThat(coupon.selected()).isTrue();
            assertThat(coupon.couponType()).isEqualTo("PERCENT");
            assertThat(coupon.discountPercent()).isEqualByComparingTo("50.00");
            assertThat(coupon.discountAmountCent()).isZero();
        });
    }

    @Test
    void percentCouponShouldDiscountOnlyOneUnitWhenBuyingMultipleTickets() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(weekdayPercentCoupon("50.00", null));
        PromotionService service = promotionService(repository);

        // 同一票种买 2 张（270×2=540），"单人门票5折券"只折一张：270×50%=135。
        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.TICKET,
                "openid-1",
                "NORMAL",
                "WECHAT",
                List.of(new PromotionQuoteItem(
                        "L1",
                        "10940",
                        PromotionItemType.TICKET,
                        "成人票（1日升级2日）",
                        "ADULT_TICKET",
                        null,
                        27000,
                        2,
                        Map.of("visitDate", "2026-08-19")
                )),
                0,
                List.of("CP_TICKET_PERCENT_50"),
                Map.of("visitDate", "2026-08-19")
        ));

        assertThat(response.discountAmountCent()).isEqualTo(13500);
        assertThat(response.payableAmountCent()).isEqualTo(40500);
    }

    @Test
    void percentCouponShouldPickHighestUnitPriceAcrossMatchedLines() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(weekdayPercentCoupon("50.00", null));
        PromotionService service = promotionService(repository);

        // 两行同票种不同价（当日票 290 与预约票 270）：折扣按最高单价一张 290 的一半计。
        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.TICKET,
                "openid-1",
                "NORMAL",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem(
                                "L1",
                                "10940",
                                PromotionItemType.TICKET,
                                "成人票（1日升级2日）",
                                "ADULT_TICKET",
                                null,
                                27000,
                                1,
                                Map.of("visitDate", "2026-08-19")
                        ),
                        new PromotionQuoteItem(
                                "L2",
                                "10940",
                                PromotionItemType.TICKET,
                                "当日成人票（1日升级2日）",
                                "ADULT_TICKET",
                                null,
                                29000,
                                3,
                                Map.of("visitDate", "2026-08-19")
                        )
                ),
                0,
                List.of("CP_TICKET_PERCENT_50"),
                Map.of("visitDate", "2026-08-19")
        ));

        assertThat(response.discountAmountCent()).isEqualTo(14500);
        assertThat(response.payableAmountCent()).isEqualTo(114000 - 14500);
    }

    @Test
    void percentCouponShouldCapDiscountByMaxAmount() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(weekdayPercentCoupon("5", 10000L));
        PromotionService service = promotionService(repository);

        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.TICKET,
                "openid-1",
                "NORMAL",
                "WECHAT",
                List.of(new PromotionQuoteItem(
                        "L1",
                        "10940",
                        PromotionItemType.TICKET,
                        "成人票（1日升级2日）",
                        "ADULT_TICKET",
                        null,
                        27000,
                        1,
                        Map.of()
                )),
                0,
                List.of("CP_TICKET_PERCENT_50"),
                Map.of()
        ));

        assertThat(response.discountAmountCent()).isEqualTo(10000);
        assertThat(response.payableAmountCent()).isEqualTo(17000);
    }

    @Test
    void availablePercentCouponShouldExposeDiscountPercent() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(weekdayPercentCoupon("50.00", null));
        PromotionService service = promotionService(repository);

        var response = service.availableCoupons(
                PromotionSceneType.TICKET,
                "openid-1",
                27000,
                List.of("10940"),
                List.of(),
                LocalDate.of(2026, 8, 19),
                null,
                null
        );

        assertThat(response.coupons()).singleElement().satisfies(coupon -> {
            assertThat(coupon.couponType()).isEqualTo("PERCENT");
            assertThat(coupon.discountPercent()).isEqualByComparingTo("50.00");
            assertThat(coupon.discountAmountCent()).isZero();
            assertThat(coupon.available()).isTrue();
        });
    }

    @Test
    void posQuoteShouldKeepOriginalPriceForRedeemableDiningItemWithoutCoupon() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.activities = List.of(new PromotionActivity(
                "ACT_DINING_MEMBER_L1_95",
                PromotionSceneType.DINING,
                "初级会员餐饮9.5折",
                "ORDER_PERCENT",
                "ORDER",
                "",
                0L, 0L, 95, 0L,
                "DINING_MEMBER",
                true, true, false, 50
        ));
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        // POS 退单/核销预览：城堡餐厅兑换商品不套会员折扣，直接显示原价 390。
        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.DINING,
                "openid-1",
                "L1",
                "POS",
                List.of(new PromotionQuoteItem(
                        "1", "20100073929", PromotionItemType.DISH, "餐饮家庭套餐（1088含）",
                        null, null, 39000, 1, Map.of("storeId", "001")
                )),
                0,
                List.of(),
                Map.of("source", "POS_LEGACY_MOBILEAPI")
        ));

        assertThat(response.discountAmountCent()).isZero();
        assertThat(response.payableAmountCent()).isEqualTo(39000L);
        assertThat(response.itemAllocations()).singleElement().satisfies(allocation ->
                assertThat(allocation.payableAmountCent()).isEqualTo(39000L));
    }

    @Test
    void posZeroValueGiftCouponShouldRedeemOneTargetItemAtOriginalPrice() {

        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(zeroValueGiftCoupon());
        repository.activities = List.of(memberDiscountActivity());
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "openid-1",
                "L1",
                "POS",
                List.of(
                        new PromotionQuoteItem(
                                "1",
                                "10701039786",
                                PromotionItemType.SKU,
                                "KT城堡酒店公主系列20CM公仔",
                                null,
                                null,
                                15900,
                                1,
                                Map.of()
                        ),
                        new PromotionQuoteItem(
                                "2",
                                "10906070700",
                                PromotionItemType.SKU,
                                "MM三丽鸥系列卡尼太空杯720ML",
                                null,
                                null,
                                6900,
                                1,
                                Map.of()
                        )
                ),
                0,
                List.of("6260709277451645"),
                Map.of("source", "POS_LEGACY_MOBILEAPI")
        ));

        assertThat(response.originalAmountCent()).isEqualTo(22800L);
        // 兑换券按原价全额兑换、不与会员折扣叠加：目标行只有 COUPON_GIFT 一条 15900，
        // 会员 9.8 折只作用于未兑换的第 2 行。
        assertThat(response.discountAmountCent()).isEqualTo(16038L);
        assertThat(response.payableAmountCent()).isEqualTo(6762L);
        assertThat(response.appliedDiscounts())
                .extracting("discountCode", "discountAmountCent")
                .containsExactly(
                        tuple("ACT_MALL_MEMBER_L1_98", 138L),
                        tuple("6260709277451645", 15900L)
                );
        assertThat(response.itemAllocations()).satisfiesExactly(
                allocation -> {
                    assertThat(allocation.originalAmountCent()).isEqualTo(15900L);
                    assertThat(allocation.discountAmountCent()).isEqualTo(15900L);
                    assertThat(allocation.payableAmountCent()).isZero();
                },
                allocation -> {
                    assertThat(allocation.originalAmountCent()).isEqualTo(6900L);
                    assertThat(allocation.discountAmountCent()).isEqualTo(138L);
                    assertThat(allocation.payableAmountCent()).isEqualTo(6762L);
                }
        );

        PromotionLockResponse lock = service.lock(new PromotionLockRequest(
                "openid-1",
                response.quoteSnapshotNo(),
                "WXS_DN0001_20260713102823_GIFT"
        ));
        service.confirm(new PromotionConfirmRequest(
                "openid-1",
                lock.promotionSnapshotNo(),
                "WXS_DN0001_20260713102823_GIFT",
                "PAY_GIFT"
        ));
        assertThat(repository.lastLockedCouponNo).isEqualTo("6260709277451645");
        assertThat(repository.lastUsedCouponNo).isEqualTo("6260709277451645");
    }

    @Test
    void nonPosZeroValueGiftCouponShouldKeepConfiguredZeroDiscount() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.coupons = List.of(zeroValueGiftCoupon());
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "openid-1",
                "L1",
                "WECHAT",
                List.of(new PromotionQuoteItem(
                        "1",
                        "10701039786",
                        PromotionItemType.SKU,
                        "KT城堡酒店公主系列20CM公仔",
                        null,
                        null,
                        15900,
                        1,
                        Map.of()
                )),
                0,
                List.of("6260709277451645"),
                Map.of()
        ));

        assertThat(response.discountAmountCent()).isZero();
        assertThat(response.payableAmountCent()).isEqualTo(15900L);
    }

    @Test
    void posOrderScopedGiftAndOrdinaryZeroCouponShouldKeepConfiguredZeroDiscount() {
        for (MemberCoupon coupon : List.of(
                zeroValueCoupon("GIFT", "ORDER"),
                zeroValueCoupon("AMOUNT", "ITEM")
        )) {
            TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
            repository.coupons = List.of(coupon);
            PromotionService service = new PromotionService(
                    new MockPromotionRuleEngine(),
                    repository,
                    new NoopPromotionHolidayCache(),
                    new PromotionOptimizer(),
                    new NoopPromotionSnapshotMapper(),
                    new ObjectMapper()
            );

            PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                    PromotionSceneType.MALL,
                    "openid-1",
                    "L1",
                    "POS",
                    List.of(new PromotionQuoteItem(
                            "1",
                            "10701039786",
                            PromotionItemType.SKU,
                            "KT城堡酒店公主系列20CM公仔",
                            null,
                            null,
                            15900,
                            1,
                            Map.of()
                    )),
                    0,
                    List.of("6260709277451645"),
                    Map.of()
            ));

            assertThat(response.discountAmountCent()).isZero();
            assertThat(response.payableAmountCent()).isEqualTo(15900L);
        }
    }

    @Test
    void posGiftRedemptionShouldHonorStackAndMutualGroupConfiguration() {
        for (MemberCoupon coupon : List.of(
                zeroValueCoupon("GIFT", "ITEM", false, "NEW_USER_GIFT"),
                zeroValueCoupon("GIFT", "ITEM", true, "MALL_MEMBER")
        )) {
            TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
            repository.coupons = List.of(coupon);
            repository.activities = List.of(memberDiscountActivity());
            PromotionService service = new PromotionService(
                    new MockPromotionRuleEngine(),
                    repository,
                    new NoopPromotionHolidayCache(),
                    new PromotionOptimizer(),
                    new NoopPromotionSnapshotMapper(),
                    new ObjectMapper()
            );

            PromotionQuoteResponse response = service.quote(new PromotionQuoteRequest(
                    PromotionSceneType.MALL,
                    "openid-1",
                    "L1",
                    "POS",
                    List.of(
                            new PromotionQuoteItem(
                                    "1", "10701039786", PromotionItemType.SKU, "兑换商品",
                                    null, null, 15900, 1, Map.of()
                            ),
                            new PromotionQuoteItem(
                                    "2", "10906070700", PromotionItemType.SKU, "普通商品",
                                    null, null, 6900, 1, Map.of()
                            )
                    ),
                    0,
                    List.of("6260709277451645"),
                    Map.of()
            ));

            assertThat(response.discountAmountCent()).isEqualTo(15900L);
            assertThat(response.payableAmountCent()).isEqualTo(6900L);
            assertThat(response.appliedDiscounts())
                    .extracting("discountCode")
                    .containsExactly("6260709277451645");
        }
    }

    @Test
    void lockAndConfirmShouldMoveSnapshotToUsed() {
        PromotionQuoteResponse quote = promotionService.quote(mallRequest());
        PromotionLockResponse lock = promotionService.lock(new PromotionLockRequest(
                "USER10001",
                quote.quoteSnapshotNo(),
                "ORDER_PROMO_001"
        ));

        assertThat(lock.snapshotStatus()).isEqualTo(PromotionSnapshotStatus.LOCKED);
        assertThat(lock.promotionSnapshotNo()).startsWith("PROMO");

        PromotionSnapshotResponse confirm = promotionService.confirm(new PromotionConfirmRequest(
                "USER10001",
                lock.promotionSnapshotNo(),
                "ORDER_PROMO_001",
                "PAY_PROMO_001"
        ));

        assertThat(confirm.snapshotStatus()).isEqualTo(PromotionSnapshotStatus.USED);
    }

    @Test
    void confirmShouldBeIdempotentWhenSnapshotAlreadyUsed() {
        PromotionQuoteResponse quote = promotionService.quote(mallRequest());
        PromotionLockResponse lock = promotionService.lock(new PromotionLockRequest(
                "USER10001",
                quote.quoteSnapshotNo(),
                "ORDER_PROMO_IDEMPOTENT"
        ));

        PromotionSnapshotResponse first = promotionService.confirm(new PromotionConfirmRequest(
                "USER10001",
                lock.promotionSnapshotNo(),
                "ORDER_PROMO_IDEMPOTENT",
                "PAY_PROMO_IDEMPOTENT"
        ));
        PromotionSnapshotResponse second = promotionService.confirm(new PromotionConfirmRequest(
                "USER10001",
                lock.promotionSnapshotNo(),
                "ORDER_PROMO_IDEMPOTENT",
                "PAY_PROMO_IDEMPOTENT"
        ));

        assertThat(first.snapshotStatus()).isEqualTo(PromotionSnapshotStatus.USED);
        assertThat(second.snapshotStatus()).isEqualTo(PromotionSnapshotStatus.USED);
        assertThat(second.promotionSnapshotNo()).isEqualTo(lock.promotionSnapshotNo());
    }

    @Test
    void releaseShouldMoveSnapshotToReleased() {
        PromotionQuoteResponse quote = promotionService.quote(mallRequest());
        PromotionLockResponse lock = promotionService.lock(new PromotionLockRequest(
                "USER10001",
                quote.quoteSnapshotNo(),
                "ORDER_PROMO_002"
        ));

        PromotionSnapshotResponse release = promotionService.release(new PromotionReleaseRequest(
                "USER10001",
                lock.promotionSnapshotNo(),
                "ORDER_PROMO_002",
                "支付超时"
        ));

        assertThat(release.snapshotStatus()).isEqualTo(PromotionSnapshotStatus.RELEASED);
    }

    @Test
    void orderCouponFactsShouldExposeAppliedCouponsFromUsedSnapshot() {
        PromotionQuoteResponse quote = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                "VIP",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "SKU_KITTY_BAG", PromotionItemType.SKU, "HelloKitty 双肩包", "BAG", "HELLOKITTY", 15900, 1, Map.of()),
                        new PromotionQuoteItem("L2", "SKU_KITTY_CUP", PromotionItemType.SKU, "HelloKitty 水杯", "CUP", "HELLOKITTY", 6900, 1, Map.of())
                ),
                1200,
                List.of("CP_MALL_PLATFORM_20"),
                Map.of("province", "Shanghai")
        ));
        PromotionLockResponse lock = promotionService.lock(new PromotionLockRequest(
                "USER10001",
                quote.quoteSnapshotNo(),
                "ORDER-COUPON-FACT-001"
        ));
        promotionService.confirm(new PromotionConfirmRequest(
                "USER10001",
                lock.promotionSnapshotNo(),
                "ORDER-COUPON-FACT-001",
                "PAY-COUPON-FACT-001"
        ));

        var facts = promotionService.orderCouponFacts("USER10001", "ORDER-COUPON-FACT-001", lock.promotionSnapshotNo());

        assertThat(facts.appliedCouponNos()).containsExactly("CP_MALL_PLATFORM_20");
        assertThat(facts.appliedCoupons())
                .extracting(OrderCouponFactView::couponNo, OrderCouponFactView::displayName)
                .containsExactly(tuple("CP_MALL_PLATFORM_20", "商城平台券20元"));
        assertThat(facts.lockedCouponNos()).isEmpty();
        assertThat(facts.releasedCouponNos()).isEmpty();
        assertThat(facts.refundReturnedCouponNos()).isEmpty();
        assertThat(facts.rejectedCoupons()).isEmpty();
    }

    @Test
    void orderCouponFactsShouldExposeRefundReturnFollowUps() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );
        repository.usedCoupons = List.of(
                usedCouponRecord("CP-RETURN-001", "TPL-RETURN-001", "RETURN_ON_FULL_REFUND"),
                usedCouponRecord("CP-REVIEW-001", "TPL-REVIEW-001", "MANUAL_REVIEW"),
                usedCouponRecord("CP-NOTRETURN-001", "TPL-NOTRETURN-001", "NO_RETURN_AFTER_REDEEM")
        );

        PromotionQuoteResponse quote = service.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER-REFUND",
                "VIP",
                "WECHAT",
                List.of(new PromotionQuoteItem("L1", "SKU_KITTY_BAG", PromotionItemType.SKU, "HelloKitty 双肩包", "BAG", "HELLOKITTY", 15900, 1, Map.of())),
                0,
                List.of(),
                Map.of()
        ));
        PromotionLockResponse lock = service.lock(new PromotionLockRequest(
                "USER-REFUND",
                quote.quoteSnapshotNo(),
                "ORDER-REFUND-001"
        ));
        service.confirm(new PromotionConfirmRequest(
                "USER-REFUND",
                lock.promotionSnapshotNo(),
                "ORDER-REFUND-001",
                "PAY-REFUND-001"
        ));
        service.refundReturnCoupons(new PromotionCouponRefundReturnRequest(
                "USER-REFUND",
                "ORDER-REFUND-001",
                "REFUND-001",
                null,
                null,
                "FULL",
                "idem-refund-001",
                null
        ));

        var facts = service.orderCouponFacts("USER-REFUND", "ORDER-REFUND-001", lock.promotionSnapshotNo());

        assertThat(facts.refundReturnedCouponNos()).containsExactly("CP-RETURN-001");
        assertThat(facts.rejectedCoupons())
                .extracting("couponNo", "status")
                .containsExactlyInAnyOrder(
                        tuple("CP-REVIEW-001", "pendingReview"),
                        tuple("CP-NOTRETURN-001", "notReturned")
                );
    }

    @Test
    void snapshotOperationShouldRejectDifferentUser() {
        PromotionQuoteResponse quote = promotionService.quote(mallRequest());

        assertThatThrownBy(() -> promotionService.lock(new PromotionLockRequest(
                "USER20002",
                quote.quoteSnapshotNo(),
                "ORDER_PROMO_003"
        )))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("PROMOTION_SNAPSHOT_USER_NOT_MATCH");
    }

    @Test
    void selectedUnavailableCouponShouldFail() {
        PromotionQuoteRequest request = new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                "VIP",
                "WECHAT",
                List.of(new PromotionQuoteItem("L1", "SKU_KITTY_CUP", PromotionItemType.SKU, "HelloKitty 水杯", "CUP", "HELLOKITTY", 6900, 1, Map.of())),
                0,
                List.of("CP_NOT_EXISTS"),
                Map.of()
        );

        assertThatThrownBy(() -> promotionService.quote(request))
                .isInstanceOf(BizException.class)
                .hasMessage("选择的优惠券不可用");
    }

    @Test
    void quoteWithoutSelectedCouponShouldNotAutoApplyAvailableCoupons() {
        PromotionQuoteResponse response = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                "VIP",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "SKU_KITTY_BAG", PromotionItemType.SKU, "HelloKitty 双肩包", "BAG", "HELLOKITTY", 15900, 1, Map.of()),
                        new PromotionQuoteItem("L2", "SKU_KITTY_CUP", PromotionItemType.SKU, "HelloKitty 水杯", "CUP", "HELLOKITTY", 6900, 1, Map.of())
                ),
                1200,
                null,
                Map.of("province", "Shanghai")
        ));

        assertThat(response.appliedDiscounts())
                .extracting("discountCode")
                .contains("ACT_MALL_ORDER_200_30", "ACT_MALL_FREE_FREIGHT")
                .doesNotContain("CP_MALL_PLATFORM_20");
        assertThat(response.discountAmountCent()).isEqualTo(4200);
        assertThat(response.payableAmountCent()).isEqualTo(19800);
    }

    @Test
    void mallFreeFreightShouldApplyWhenFreightAmountIsZero() {
        PromotionQuoteResponse response = promotionService.quote(new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                "VIP",
                "WECHAT",
                List.of(new PromotionQuoteItem(
                        "L1",
                        "SKU_KITTY_COMBO",
                        PromotionItemType.SKU,
                        "HelloKitty 礼盒",
                        "GIFT",
                        "HELLOKITTY",
                        20000,
                        1,
                        Map.of()
                )),
                0,
                null,
                Map.of("province", "Shanghai")
        ));

        assertThat(response.freightAmountCent()).isZero();
        assertThat(response.freightDiscountCent()).isZero();
        assertThat(response.appliedDiscounts())
                .extracting("discountCode")
                .contains("ACT_MALL_FREE_FREIGHT");
    }

    @Test
    void holidayUnavailableShouldRejectPromotionQuote() {
        PromotionQuoteRequest request = new PromotionQuoteRequest(
                PromotionSceneType.DINING,
                "USER10001",
                "NORMAL",
                "WECHAT",
                List.of(new PromotionQuoteItem("L1", "DISH_BURGER", PromotionItemType.DISH, "主题汉堡", "MAIN", null, 6800, 1, Map.of())),
                0,
                List.of(),
                Map.of("bizDate", "2026-05-05")
        );

        assertThatThrownBy(() -> promotionService.quote(request))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("当前日期不允许使用促销");
    }

    @Test
    void memberCouponsShouldBackfillMissingCrmCouponsBeforeRead() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        service.memberCoupons(PromotionSceneType.MALL, null, "USER-BACKFILL", 1, 20);

        assertThat(repository.backfillCount).isEqualTo(1);
        assertThat(repository.lastBackfillUserId).isEqualTo("USER-BACKFILL");
        assertThat(repository.lastBackfillSceneType).isEqualTo(PromotionSceneType.MALL);
    }

    @Test
    void memberCouponShouldBackfillBeforeSingleCouponRead() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponAssetRecord record = couponRecord("CP-DETAIL-001", null, null, null, "LOCKED");
        record.setUserId("USER-DETAIL");
        repository.issuedCoupons.put("CP-DETAIL-001", record);
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.memberCoupon("USER-DETAIL", "CP-DETAIL-001");

        assertThat(repository.backfillCount).isEqualTo(1);
        assertThat(repository.lastBackfillUserId).isEqualTo("USER-DETAIL");
        assertThat(repository.lastBackfillSceneType).isNull();
        assertThat(response.couponNo()).isEqualTo("CP-DETAIL-001");
        assertThat(response.status()).isEqualTo(CouponStatus.LOCKED);
        assertThat(response.lockedOrderNo()).isNull();
    }

    @Test
    void memberCouponShouldReturnNullWhenCouponDoesNotBelongToUser() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponAssetRecord record = couponRecord("CP-OTHER-001", null, null, null, "AVAILABLE");
        record.setUserId("USER-OWNER");
        repository.issuedCoupons.put("CP-OTHER-001", record);
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.memberCoupon("USER-DETAIL", "CP-OTHER-001");

        assertThat(response).isNull();
        assertThat(repository.backfillCount).isEqualTo(1);
        assertThat(repository.lastBackfillUserId).isEqualTo("USER-DETAIL");
    }

    @Test
    void availableCouponsShouldBackfillMissingCrmCouponsBeforeRead() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        service.availableCoupons(PromotionSceneType.MALL, "USER-BACKFILL", 100, List.of(), List.of(), null, null, null);

        assertThat(repository.backfillCount).isEqualTo(1);
        assertThat(repository.lastBackfillUserId).isEqualTo("USER-BACKFILL");
        assertThat(repository.lastBackfillSceneType).isEqualTo(PromotionSceneType.MALL);
    }

    @Test
    void refundReturnCouponsShouldRespectTemplatePolicyAndReuseIdempotentResult() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.usedCoupons = List.of(
                usedCouponRecord("CP-RETURN-001", "TPL-RETURN", "RETURN_ON_FULL_REFUND"),
                usedCouponRecord("CP-MANUAL-001", "TPL-MANUAL", "MANUAL_REVIEW"),
                usedCouponRecord("CP-NO-001", "TPL-NO", "NO_RETURN_AFTER_REDEEM"),
                usedCouponRecord("CP-PARTIAL-001", "TPL-PARTIAL", "PARTIAL_RETURN")
        );
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var request = new com.example.hellokitty.promotion.dto.PromotionCouponRefundReturnRequest(
                "USER-REFUND",
                "ORDER-REFUND-001",
                "REFUND-001",
                null,
                1000L,
                "FULL",
                "idem-refund-001",
                "整单退款"
        );

        var response = service.refundReturnCoupons(request);
        var replay = service.refundReturnCoupons(request);

        assertThat(response.returnedCount()).isEqualTo(2);
        assertThat(response.returnedCouponNos()).containsExactly("CP-RETURN-001", "CP-PARTIAL-001");
        assertThat(response.pendingReviewCount()).isEqualTo(1);
        assertThat(response.pendingReviewCouponNos()).containsExactly("CP-MANUAL-001");
        assertThat(response.notReturnedCount()).isEqualTo(1);
        assertThat(response.notReturnedCouponNos()).containsExactly("CP-NO-001");
        assertThat(replay).isEqualTo(response);
        assertThat(repository.refundReturnInvocationCount).isEqualTo(1);
        assertThat(repository.lastRefundReturnedCouponNos).containsExactly("CP-RETURN-001", "CP-PARTIAL-001");
        assertThat(repository.lastPendingReviewCouponNos).containsExactly("CP-MANUAL-001");
        assertThat(repository.lastNotReturnedCouponNos).containsExactly("CP-NO-001");
        assertThat(repository.decreasedTemplateUsedCounts)
                .containsEntry("TPL-RETURN", 1L)
                .containsEntry("TPL-PARTIAL", 1L);
    }

    @Test
    void partialRefundShouldNotReturnFullRefundOnlyCoupons() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.usedCoupons = List.of(
                usedCouponRecord("CP-RETURN-002", "TPL-RETURN", "RETURN_ON_FULL_REFUND"),
                usedCouponRecord("CP-PARTIAL-002", "TPL-PARTIAL", "PARTIAL_RETURN")
        );
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.refundReturnCoupons(new com.example.hellokitty.promotion.dto.PromotionCouponRefundReturnRequest(
                "USER-REFUND",
                "ORDER-REFUND-002",
                "REFUND-002",
                null,
                500L,
                "PARTIAL",
                null,
                "部分退款"
        ));

        assertThat(response.returnedCount()).isEqualTo(1);
        assertThat(response.returnedCouponNos()).containsExactly("CP-PARTIAL-002");
        assertThat(response.pendingReviewCount()).isZero();
        assertThat(response.notReturnedCount()).isEqualTo(1);
        assertThat(response.notReturnedCouponNos()).containsExactly("CP-RETURN-002");
    }

    @Test
    void shendaUploadFailureRefundShouldReturnManualReviewCouponsImmediately() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.usedCoupons = List.of(
                usedCouponRecord("CP-SHENDA-001", "TPL-MANUAL", "MANUAL_REVIEW")
        );
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.refundReturnCoupons(new PromotionCouponRefundReturnRequest(
                "USER-REFUND",
                "ORDER-REFUND-001",
                "RF2026070121591298885222W",
                null,
                15984L,
                "FULL",
                "order-refund-return-RF2026070121591298885222W",
                "SHENDA_ORDER_UPLOAD_FAILED"
        ));

        assertThat(response.returnedCount()).isEqualTo(1);
        assertThat(response.returnedCouponNos()).containsExactly("CP-SHENDA-001");
        assertThat(response.pendingReviewCount()).isZero();
        assertThat(response.pendingReviewCouponNos()).isEmpty();
        assertThat(repository.lastRefundReturnedCouponNos).containsExactly("CP-SHENDA-001");
        assertThat(repository.lastPendingReviewCouponNos).isEmpty();
    }

    @Test
    void posShendaGiftFullReturnShouldReturnManualReviewCouponImmediately() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.usedCoupons = List.of(
                usedCouponRecord("HKPPOSGIFT260713001", "TPL-POS-GIFT", "MANUAL_REVIEW")
        );
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.refundReturnCoupons(new PromotionCouponRefundReturnRequest(
                "HKP-USER-POS-GIFT",
                "HKP-POS-GIFT-ORDER-001",
                "HKP-POS-GIFT-RETURN-001",
                List.of("HKPPOSGIFT260713001"),
                0L,
                "FULL",
                "HKP-POS-GIFT-RETURN-IDEM-001",
                "POS_SHENDA_GIFT_FULL_RETURN"
        ));

        assertThat(response.returnedCount()).isEqualTo(1);
        assertThat(response.returnedCouponNos()).containsExactly("HKPPOSGIFT260713001");
        assertThat(response.pendingReviewCount()).isZero();
        assertThat(repository.lastRefundReturnedCouponNos).containsExactly("HKPPOSGIFT260713001");
    }

    @Test
    void posShendaGiftPartialReturnShouldKeepManualReviewPolicy() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.usedCoupons = List.of(
                usedCouponRecord("HKPPOSGIFT260713002", "TPL-POS-GIFT", "MANUAL_REVIEW")
        );
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.refundReturnCoupons(new PromotionCouponRefundReturnRequest(
                "HKP-USER-POS-GIFT",
                "HKP-POS-GIFT-ORDER-002",
                "HKP-POS-GIFT-RETURN-002",
                List.of("HKPPOSGIFT260713002"),
                100L,
                "PARTIAL",
                "HKP-POS-GIFT-RETURN-IDEM-002",
                "POS_SHENDA_GIFT_FULL_RETURN"
        ));

        assertThat(response.returnedCount()).isZero();
        assertThat(response.pendingReviewCount()).isEqualTo(1);
        assertThat(response.pendingReviewCouponNos()).containsExactly("HKPPOSGIFT260713002");
        assertThat(repository.lastRefundReturnedCouponNos).isEmpty();
    }

    @Test
    void posFullReturnShouldReturnManualReviewCouponImmediately() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.usedCoupons = List.of(
                usedCouponRecord("HKPPOSDINING260714001", "TPL-POS-DINING", "MANUAL_REVIEW")
        );
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.refundReturnCoupons(new PromotionCouponRefundReturnRequest(
                "HKP-USER-POS-DINING",
                "CYPOS-2026071403395369",
                "HKP-POS-DINING-RETURN-001",
                null,
                5960L,
                "FULL",
                "HKP-POS-DINING-RETURN-IDEM-001",
                "POS_FULL_RETURN"
        ));

        assertThat(response.returnedCount()).isEqualTo(1);
        assertThat(response.returnedCouponNos()).containsExactly("HKPPOSDINING260714001");
        assertThat(response.pendingReviewCount()).isZero();
        assertThat(repository.lastRefundReturnedCouponNos).containsExactly("HKPPOSDINING260714001");
    }

    @Test
    void couponPackagesShouldReturnOwnedPackageInstances() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponAssetRecord first = couponRecord("CP-PKG-001", "PKG-001", "pkg_template_001", "亲子券包", "AVAILABLE");
        PromotionCouponAssetRecord second = couponRecord("CP-PKG-002", "PKG-001", "pkg_template_001", "亲子券包", "USED");
        repository.memberCoupons = List.of(first, second);
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.couponPackages(PromotionSceneType.MALL, "USER-PKG");

        assertThat(response.packages()).hasSize(1);
        assertThat(response.packages().get(0).packageNo()).isEqualTo("PKG-001");
        assertThat(response.packages().get(0).packageId()).isEqualTo("pkg_template_001");
        assertThat(response.packages().get(0).packageStatus()).isEqualTo("partiallyAvailable");
        assertThat(response.packages().get(0).packageItems())
                .extracting("couponNo")
                .containsExactly("CP-PKG-001", "CP-PKG-002");
        assertThat(repository.backfillCount).isEqualTo(1);
    }

    @Test
    void couponPackagesShouldShowClaimedWhenUserLimitReached() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponTemplateRecord template = new PromotionCouponTemplateRecord();
        template.setTemplateNo("TPL_DINING_10");
        template.setTemplateName("餐饮券10元");
        template.setSceneType("DINING");
        template.setCouponType("AMOUNT");
        template.setThresholdAmountCent(5000L);
        template.setDiscountAmountCent(1000L);
        template.setIssueStartAt(OffsetDateTime.parse("2026-05-19T13:21:49+08:00"));
        template.setIssueEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));
        template.setValidStartAt(OffsetDateTime.parse("2026-05-19T13:21:49+08:00"));
        template.setValidEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));
        template.setTotalStock(10000);
        template.setIssuedStock(3);
        template.setPerUserLimit(1);
        template.setClaimedCount(1L);
        repository.claimableTemplates = List.of(template);
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.couponPackages(PromotionSceneType.DINING, "USER-CLAIMED");

        assertThat(response.claimablePackages()).hasSize(1);
        assertThat(response.claimablePackages().get(0).claimable()).isFalse();
        assertThat(response.claimablePackages().get(0).reason()).isEqualTo("已领取");
        assertThat(response.claimablePackages().get(0).coupons().get(0).reason()).isEqualTo("已领取");
    }

    @Test
    void claimCouponShouldForwardActivityIdentityToRepository() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponTemplateRecord template = new PromotionCouponTemplateRecord();
        template.setTemplateNo("TPL_ACTIVITY");
        template.setTemplateName("活动券");
        template.setSceneType("MALL");
        template.setCouponType("AMOUNT");
        template.setThresholdAmountCent(0L);
        template.setDiscountAmountCent(1000L);
        template.setValidityType("FIXED");
        template.setValidStartAt(OffsetDateTime.parse("2026-06-01T00:00:00+08:00"));
        template.setValidEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));
        repository.claimableTemplates = List.of(template);
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        var response = service.claimCoupon(new com.example.hellokitty.promotion.dto.PromotionCouponClaimRequest(
                "USER-CLAIM",
                "TPL_ACTIVITY",
                "claim_activity_001",
                "618 领券活动",
                null
        ));

        assertThat(response.coupon().couponNo()).startsWith("CP");
        assertThat(repository.lastIssuedUserId).isEqualTo("USER-CLAIM");
        assertThat(repository.lastIssuedTemplateNo).isEqualTo("TPL_ACTIVITY");
        assertThat(repository.lastIssuedSource).isEqualTo("claimActivity");
        assertThat(repository.lastIssuedSourceName).isEqualTo("618 领券活动");
        assertThat(repository.lastIssuedActivityId).isEqualTo("claim_activity_001");
        assertThat(repository.lastIssuedActivityName).isEqualTo("618 领券活动");
    }

    @Test
    void hotelQuoteShouldRejectWhenAnyStayDateIsPromotionUnavailable() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        repository.holidays = Map.of(
                LocalDate.parse("2026-07-02"),
                new PromotionHolidayInfo(PromotionSceneType.HOTEL, LocalDate.parse("2026-07-02"), "酒店满房日", "BLACKOUT_DAY", false, 1)
        );
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        PromotionQuoteRequest request = new PromotionQuoteRequest(
                PromotionSceneType.HOTEL,
                "USER-HOTEL",
                "NORMAL",
                "WECHAT",
                List.of(new PromotionQuoteItem("L1", "hotel_kitty", PromotionItemType.SKU, "主题房", null, null, 10000, 1, Map.of(
                        "checkInDate", "2026-07-01",
                        "checkOutDate", "2026-07-03"
                ))),
                0,
                List.of(),
                Map.of("checkInDate", "2026-07-01", "checkOutDate", "2026-07-03")
        );

        assertThatThrownBy(() -> service.quote(request))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("酒店满房日");
    }

    private PromotionQuoteRequest mallRequest() {
        return new PromotionQuoteRequest(
                PromotionSceneType.MALL,
                "USER10001",
                "VIP",
                "WECHAT",
                List.of(
                        new PromotionQuoteItem("L1", "SKU_KITTY_BAG", PromotionItemType.SKU, "HelloKitty 双肩包", "BAG", "HELLOKITTY", 15900, 1, Map.of()),
                        new PromotionQuoteItem("L2", "SKU_KITTY_CUP", PromotionItemType.SKU, "HelloKitty 水杯", "CUP", "HELLOKITTY", 6900, 1, Map.of())
                ),
                1200,
                List.of(),
                Map.of("province", "Shanghai")
        );
    }

    private PromotionCouponAssetRecord couponRecord(
            String couponNo,
            String packageNo,
            String packageId,
            String packageName,
            String status
    ) {
        PromotionCouponAssetRecord record = new PromotionCouponAssetRecord();
        record.setCouponNo(couponNo);
        record.setTemplateNo("TPL-" + couponNo);
        record.setCouponName("测试券");
        record.setUserId("USER-PKG");
        record.setSceneType("MALL");
        record.setCouponType("amount");
        record.setThresholdAmountCent(0L);
        record.setDiscountAmountCent(100L);
        record.setCouponStatus(status);
        record.setIssuedAt(OffsetDateTime.parse("2026-06-22T10:00:00+08:00"));
        record.setValidStartAt(OffsetDateTime.parse("2026-06-22T10:00:00+08:00"));
        record.setValidEndAt(OffsetDateTime.parse("2026-07-22T10:00:00+08:00"));
        record.setSource("PACKAGE_GRANT");
        record.setSourceName("后台赠送券包");
        record.setPackageNo(packageNo);
        record.setPackageId(packageId);
        record.setPackageName(packageName);
        record.setRefundReturnStatus("none");
        return record;
    }

    private PromotionCouponAssetRecord usedCouponRecord(String couponNo, String templateNo, String refundReturnPolicy) {
        PromotionCouponAssetRecord record = couponRecord(couponNo, null, null, null, "USED");
        record.setUserId("USER-REFUND");
        record.setTemplateNo(templateNo);
        record.setUsedOrderNo("ORDER-REFUND-001");
        record.setUsedAt(OffsetDateTime.parse("2026-06-22T10:30:00+08:00"));
        record.setRefundReturnPolicy(refundReturnPolicy);
        return record;
    }

    private MemberCoupon weekdayPercentCoupon(String discountPercent, Long maxDiscountCent) {
        return new MemberCoupon(
                "CP_TICKET_PERCENT_50",
                "TPL_TICKET_PERCENT_50",
                "仅工作日5折券",
                "openid-1",
                PromotionSceneType.TICKET,
                "PERCENT",
                0L,
                0L,
                new BigDecimal(discountPercent),
                maxDiscountCent,
                "mutex_default",
                "ITEM",
                List.of("10940"),
                false,
                false,
                OffsetDateTime.now().plusDays(30),
                CouponStatus.AVAILABLE
        );
    }

    private PromotionService promotionService(TrackingPromotionDataRepository repository) {
        return new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );
    }

    private MemberCoupon zeroValueGiftCoupon() {
        return zeroValueCoupon("GIFT", "ITEM");
    }

    private MemberCoupon zeroValueCoupon(String couponType, String targetScope) {
        return zeroValueCoupon(couponType, targetScope, true, "NEW_USER_GIFT");
    }

    private MemberCoupon zeroValueCoupon(
            String couponType,
            String targetScope,
            boolean stackable,
            String mutualGroupCode
    ) {
        return new MemberCoupon(
                "6260709277451645",
                "5260701050000394",
                "新人礼-小礼物",
                "openid-1",
                PromotionSceneType.MALL,
                couponType,
                0L,
                0L,
                mutualGroupCode,
                targetScope,
                List.of("10701039786"),
                stackable,
                true,
                OffsetDateTime.now().plusDays(1),
                CouponStatus.AVAILABLE
        );
    }

    private PromotionActivity memberDiscountActivity() {
        return new PromotionActivity(
                "ACT_MALL_MEMBER_L1_98",
                PromotionSceneType.MALL,
                "初级会员购物9.8折",
                "ORDER_PERCENT",
                "ORDER",
                "",
                0L,
                0L,
                98,
                0L,
                "MALL_MEMBER",
                true,
                true,
                false,
                50
        );
    }

    private static class NoopPromotionSnapshotMapper implements PromotionSnapshotMapper {

        @Override
        public int insertSnapshot(
                String snapshotNo,
                String quoteSnapshotNo,
                String orderNo,
                String userId,
                String sceneType,
                String snapshotStatus,
                long originalAmountCent,
                long freightAmountCent,
                long discountAmountCent,
                long freightDiscountCent,
                long payableAmountCent,
                String selectedCouponNos,
                String appliedDiscounts,
                String itemAllocations,
                String mutualExclusionPayload,
                String requestPayload,
                String responsePayload,
                OffsetDateTime expiresAt,
                OffsetDateTime lockedAt
        ) {
            return 1;
        }

        @Override
        public SnapshotRow findBySnapshotNo(String snapshotNo) {
            return null;
        }

        @Override
        public SnapshotRow findBySnapshotNoForUpdate(String snapshotNo) {
            return null;
        }

        @Override
        public int updateStatus(
                String snapshotNo,
                String orderNo,
                String fromStatus,
                String toStatus,
                String releaseReason
        ) {
            return 1;
        }
    }

    @Test
    void memberCouponsShouldExposeValidityInShanghaiCalendarDay() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponAssetRecord record = new PromotionCouponAssetRecord();
        record.setCouponNo("CP_DISPLAY_001");
        record.setTemplateNo("HKP-PKG-1088-MALL-60");
        record.setCouponName("商品抵扣券60元（满300可用）");
        record.setUserId("USER10001");
        record.setSceneType("MALL");
        record.setCouponType("AMOUNT");
        record.setThresholdAmountCent(30000L);
        record.setDiscountAmountCent(6000L);
        record.setCouponStatus("AVAILABLE");
        record.setIssuedAt(OffsetDateTime.parse("2026-08-26T13:06:40+08:00"));
        record.setValidStartAt(OffsetDateTime.parse("2026-08-26T16:00:00Z"));
        record.setValidEndAt(OffsetDateTime.parse("2026-08-27T15:59:59Z"));
        record.setSource("PACKAGE_GRANT");
        record.setSourceName("套餐发放");
        repository.memberCoupons = List.of(record);
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        PromotionMemberCouponsResponse response = service.memberCoupons(PromotionSceneType.MALL, null, "USER10001", 1, 20);

        assertThat(response.coupons()).hasSize(1);
        assertThat(response.coupons().get(0).validStartAt()).isEqualTo(OffsetDateTime.parse("2026-08-27T00:00:00+08:00"));
        assertThat(response.coupons().get(0).validEndAt()).isEqualTo(OffsetDateTime.parse("2026-08-27T23:59:59+08:00"));
    }

    @Test
    void issuePackageCouponsShouldStayValidThroughVisitDayAndNextDay() {
        TrackingPromotionDataRepository repository = new TrackingPromotionDataRepository();
        PromotionCouponTemplateRecord template = new PromotionCouponTemplateRecord();
        template.setTemplateNo("HKP-PKG-1088-MALL-60");
        template.setTemplateName("商品抵扣券60元（满300可用）");
        template.setSceneType("MALL");
        template.setCouponType("AMOUNT");
        template.setThresholdAmountCent(30000L);
        template.setDiscountAmountCent(6000L);
        template.setValidityType("FIXED");
        template.setValidStartAt(OffsetDateTime.parse("2026-08-19T00:00:00+08:00"));
        template.setValidEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));
        repository.exchangeTemplate = template;
        PromotionService service = new PromotionService(
                new MockPromotionRuleEngine(),
                repository,
                new NoopPromotionHolidayCache(),
                new PromotionOptimizer(),
                new NoopPromotionSnapshotMapper(),
                new ObjectMapper()
        );

        Map<String, Object> response = service.issuePackageCoupons(Map.of(
                "userId", "USER10001",
                "orderNo", "TKT20260826120000001S7222A",
                "visitDate", "2026-08-28",
                "items", List.of(Map.of(
                        "templateNo", "HKP-PKG-1088-MALL-60",
                        "quantity", 1,
                        "itemNo", "PKG_ITEM_MALL_COUPON_7"
                ))
        ));

        assertThat(((List<?>) response.get("couponNos"))).hasSize(1);
        assertThat(repository.issueCount).isEqualTo(1);
        assertThat(repository.lastIssuedValidStartAt).isEqualTo(OffsetDateTime.parse("2026-08-28T00:00:00+08:00"));
        assertThat(repository.lastIssuedValidEndAt).isEqualTo(OffsetDateTime.parse("2026-08-29T23:59:59+08:00"));
    }

    private static class TrackingPromotionDataRepository implements PromotionDataRepository {

        private int backfillCount;
        private String lastBackfillUserId;
        private PromotionSceneType lastBackfillSceneType;
        private List<PromotionCouponAssetRecord> memberCoupons = List.of();
        private List<PromotionCouponTemplateRecord> claimableTemplates = List.of();
        private PromotionCouponTemplateRecord exchangeTemplate;
        private List<MemberCoupon> coupons = List.of();
        private List<PromotionActivity> activities = List.of();
        private Map<LocalDate, PromotionHolidayInfo> holidays = Map.of();
        private List<PromotionCouponAssetRecord> usedCoupons = List.of();
        private List<String> lastRefundReturnedCouponNos = List.of();
        private List<String> lastPendingReviewCouponNos = List.of();
        private List<String> lastNotReturnedCouponNos = List.of();
        private int refundReturnInvocationCount;
        private final Map<String, Long> decreasedTemplateUsedCounts = new java.util.LinkedHashMap<>();
        private final Map<String, PromotionCouponClaimOperationRecord> couponClaimOperations = new java.util.LinkedHashMap<>();
        private final Map<String, PromotionRefundReturnOperationRecord> refundReturnOperations = new java.util.LinkedHashMap<>();
        private final Map<String, PromotionCouponAssetRecord> issuedCoupons = new LinkedHashMap<>();
        private int issueCount;
        private OffsetDateTime lastIssuedValidStartAt;
        private OffsetDateTime lastIssuedValidEndAt;
        private String lastIssuedUserId;
        private String lastIssuedTemplateNo;
        private String lastIssuedSource;
        private String lastIssuedSourceName;
        private String lastIssuedActivityId;
        private String lastIssuedActivityName;
        private String lastLockedExchangeCode;
        private String lastMarkedExchangeCode;
        private String lastMarkedExchangeUserId;
        private String lastMarkedExchangeCouponNo;
        private String lastLockedCouponNo;
        private String lastUsedCouponNo;

        @Override
        public List<PromotionActivity> findActivities(PromotionSceneType sceneType, OffsetDateTime bizTime, boolean holidayMode) {
            return activities;
        }

        @Override
        public List<MemberCoupon> findCoupons(
                String userId,
                PromotionSceneType sceneType,
                long orderAmountCent,
                OffsetDateTime bizTime,
                boolean holidayMode,
                List<String> targetIds
        ) {
            return coupons;
        }

        @Override
        public int backfillMemberCoupons(String userId, PromotionSceneType sceneType) {
            backfillCount++;
            lastBackfillUserId = userId;
            lastBackfillSceneType = sceneType;
            return 1;
        }

        @Override
        public List<PromotionCouponAssetRecord> findMemberCoupons(
                String userId,
                PromotionSceneType sceneType,
                CouponStatus status,
                OffsetDateTime bizTime
        ) {
            return memberCoupons;
        }

        @Override
        public PromotionCouponAssetRecord findMemberCoupon(String userId, String couponNo, OffsetDateTime bizTime) {
            PromotionCouponAssetRecord record = issuedCoupons.get(couponNo);
            if (record == null || !userId.equals(record.getUserId())) {
                return null;
            }
            return record;
        }

        @Override
        public List<PromotionCouponTemplateRecord> findClaimableTemplates(
                String userId,
                PromotionSceneType sceneType,
                OffsetDateTime bizTime
        ) {
            return claimableTemplates;
        }

        @Override
        public PromotionCouponTemplateRecord lockClaimableTemplate(String userId, String templateNo, OffsetDateTime bizTime) {
            return claimableTemplates.stream()
                    .filter(template -> templateNo.equals(template.getTemplateNo()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public PromotionCouponTemplateRecord lockExchangeTemplate(String userId, String exchangeCode, OffsetDateTime bizTime) {
            lastLockedExchangeCode = exchangeCode;
            return exchangeTemplate;
        }

        @Override
        public PromotionCouponTemplateRecord lockTemplateForPackageGrant(String templateNo) {
            return exchangeTemplate;
        }

        @Override
        public void issueCoupon(
                String couponNo,
                PromotionCouponTemplateRecord template,
                String userId,
                String source,
                String sourceName,
                String activityId,
                String activityName,
                String giftId,
                String giftObjectId,
                String batchId,
                OffsetDateTime validStartAt,
                OffsetDateTime validEndAt
        ) {
            issueCount++;
            lastIssuedUserId = userId;
            lastIssuedTemplateNo = template == null ? null : template.getTemplateNo();
            lastIssuedSource = source;
            lastIssuedSourceName = sourceName;
            lastIssuedActivityId = activityId;
            lastIssuedActivityName = activityName;
            lastIssuedValidStartAt = validStartAt;
            lastIssuedValidEndAt = validEndAt;
            PromotionCouponAssetRecord record = new PromotionCouponAssetRecord();
            record.setCouponNo(couponNo);
            record.setTemplateNo(template == null ? null : template.getTemplateNo());
            record.setCouponName(template == null ? null : template.getTemplateName());
            record.setUserId(userId);
            record.setSceneType(template == null ? "MALL" : template.getSceneType());
            record.setCouponType(template == null ? "AMOUNT" : template.getCouponType());
            record.setThresholdAmountCent(template == null ? 0L : template.getThresholdAmountCent());
            record.setDiscountAmountCent(template == null ? 0L : template.getDiscountAmountCent());
            record.setCouponStatus("AVAILABLE");
            record.setIssuedAt(OffsetDateTime.now());
            record.setValidStartAt(validStartAt != null ? validStartAt : (template == null ? null : template.getValidStartAt()));
            record.setValidEndAt(validEndAt != null ? validEndAt : (template == null ? null : template.getValidEndAt()));
            record.setSource(source);
            record.setSourceName(sourceName);
            issuedCoupons.put(couponNo, record);
        }

        @Override
        public void markExchangeCodeUsed(String exchangeCode, String userId, String couponNo) {
            lastMarkedExchangeCode = exchangeCode;
            lastMarkedExchangeUserId = userId;
            lastMarkedExchangeCouponNo = couponNo;
        }

        @Override
        public PromotionCouponClaimOperationRecord findCouponClaimOperation(String userId, String idempotencyKey) {
            return couponClaimOperations.get(userId + ":" + idempotencyKey);
        }

        @Override
        public boolean createCouponClaimOperation(
                String userId,
                String idempotencyKey,
                String templateNo,
                String activityId,
                String requestHash
        ) {
            String key = userId + ":" + idempotencyKey;
            if (couponClaimOperations.containsKey(key)) {
                return false;
            }
            PromotionCouponClaimOperationRecord record = new PromotionCouponClaimOperationRecord();
            record.setUserId(userId);
            record.setIdempotencyKey(idempotencyKey);
            record.setTemplateNo(templateNo);
            record.setActivityId(activityId);
            record.setRequestHash(requestHash);
            record.setStatus("processing");
            couponClaimOperations.put(key, record);
            return true;
        }

        @Override
        public void completeCouponClaimOperation(
                String userId,
                String idempotencyKey,
                String couponNo,
                String responsePayload,
                OffsetDateTime operatedAt
        ) {
            PromotionCouponClaimOperationRecord record = couponClaimOperations.get(userId + ":" + idempotencyKey);
            if (record == null) {
                return;
            }
            record.setStatus("completed");
            record.setCouponNo(couponNo);
            record.setResponsePayload(responsePayload);
            record.setOperatedAt(operatedAt);
        }

        @Override
        public Optional<PromotionHolidayInfo> findHoliday(PromotionSceneType sceneType, LocalDate holidayDate) {
            return Optional.ofNullable(holidays.get(holidayDate));
        }

        @Override
        public void lockCoupon(String couponNo, String promotionSnapshotNo, String orderNo) {
            lastLockedCouponNo = couponNo;
        }

        @Override
        public void useCoupon(String couponNo, String orderNo) {
            lastUsedCouponNo = couponNo;
        }

        @Override
        public void releaseCoupon(String couponNo) {
        }

        @Override
        public List<PromotionCouponAssetRecord> findUsedCouponsForRefund(String userId, String orderNo, OffsetDateTime bizTime) {
            return usedCoupons;
        }

        @Override
        public int refundReturnCoupons(String userId, String orderNo, List<String> couponNos) {
            refundReturnInvocationCount++;
            lastRefundReturnedCouponNos = List.copyOf(couponNos);
            return couponNos.size();
        }

        @Override
        public int markRefundReturnStatus(String userId, String orderNo, List<String> couponNos, String refundReturnStatus) {
            if ("pendingReview".equals(refundReturnStatus)) {
                lastPendingReviewCouponNos = List.copyOf(couponNos);
            }
            if ("notReturned".equals(refundReturnStatus)) {
                lastNotReturnedCouponNos = List.copyOf(couponNos);
            }
            return couponNos.size();
        }

        @Override
        public PromotionRefundReturnOperationRecord findRefundReturnOperation(String userId, String idempotencyKey) {
            return refundReturnOperations.get(userId + ":" + idempotencyKey);
        }

        @Override
        public List<PromotionRefundReturnOperationRecord> findRefundReturnOperationsByOrderNo(String userId, String orderNo) {
            return refundReturnOperations.values().stream()
                    .filter(record -> userId.equals(record.getUserId()))
                    .filter(record -> orderNo.equals(record.getOrderNo()))
                    .toList();
        }

        @Override
        public boolean createRefundReturnOperation(
                String userId,
                String idempotencyKey,
                String orderNo,
                String refundNo,
                String requestCouponNos
        ) {
            String key = userId + ":" + idempotencyKey;
            if (refundReturnOperations.containsKey(key)) {
                return false;
            }
            PromotionRefundReturnOperationRecord record = new PromotionRefundReturnOperationRecord();
            record.setUserId(userId);
            record.setIdempotencyKey(idempotencyKey);
            record.setOrderNo(orderNo);
            record.setRefundNo(refundNo);
            record.setRequestCouponNos(requestCouponNos);
            record.setStatus("processing");
            refundReturnOperations.put(key, record);
            return true;
        }

        @Override
        public void completeRefundReturnOperation(
                String userId,
                String idempotencyKey,
                int returnedCount,
                String returnedCouponNos,
                int pendingReviewCount,
                String pendingReviewCouponNos,
                int notReturnedCount,
                String notReturnedCouponNos,
                OffsetDateTime operatedAt
        ) {
            PromotionRefundReturnOperationRecord record = refundReturnOperations.get(userId + ":" + idempotencyKey);
            if (record == null) {
                return;
            }
            record.setStatus("completed");
            record.setReturnedCount(returnedCount);
            record.setReturnedCouponNos(returnedCouponNos);
            record.setPendingReviewCount(pendingReviewCount);
            record.setPendingReviewCouponNos(pendingReviewCouponNos);
            record.setNotReturnedCount(notReturnedCount);
            record.setNotReturnedCouponNos(notReturnedCouponNos);
            record.setOperatedAt(operatedAt);
        }

        @Override
        public void decreaseTemplateUsedStock(String templateNo, long count) {
            decreasedTemplateUsedCounts.merge(templateNo, count, Long::sum);
        }

        @Override
        public Map<String, Object> voidPackageGrantCoupons(String userId, String orderNo) {
            return Map.of(
                    "orderNo", orderNo,
                    "couponNos", List.of(),
                    "crmVoidedCount", 0,
                    "promotionVoidedCount", 0
            );
        }

        @Override
        public Map<String, Object> restorePackageGrantCoupons(String userId, String orderNo) {
            return Map.of(
                    "orderNo", orderNo,
                    "couponNos", List.of(),
                    "crmRestoredCount", 0,
                    "promotionRestoredCount", 0
            );
        }
    }
}
