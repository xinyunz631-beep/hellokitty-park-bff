package com.example.hellokitty.thirdparty.service.pos;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveRequest;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionRequest;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionView;
import com.example.hellokitty.common.order.PosReturnConfirmedMessage;
import com.example.hellokitty.common.order.PosSaleConfirmedMessage;
import com.example.hellokitty.thirdparty.client.shenda.ShendaMobileApiClient;
import com.example.hellokitty.thirdparty.client.member.PosMemberClient;
import com.example.hellokitty.thirdparty.client.promotion.PosPromotionClient;
import com.example.hellokitty.thirdparty.config.pos.PosMobileApiProperties;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.thirdparty.mq.PosOrderSyncPublisher;
import com.example.hellokitty.thirdparty.repository.PosGoodsCatalogRepository;
import com.example.hellokitty.thirdparty.repository.PosMobileApiSessionRepository;
import com.example.hellokitty.thirdparty.repository.PosMobileOrderRecord;
import com.example.hellokitty.thirdparty.repository.PosMobileOrderRepository;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundStage;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundTask;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundTaskRepository;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundTaskStatus;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PosMobileApiServiceTest {

    private final PosOrderSyncPublisher posOrderSyncPublisher = mock(PosOrderSyncPublisher.class);

    @Test
    void confirmOrderIdempotentResponseShouldHideInternalShendaSnapshots() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("POS-INTERNAL-1")).thenReturn(Optional.of(new PosMobileOrderRecord(
                "POS-INTERNAL-1",
                "MBR_1",
                "openid-1",
                "MEMBER_CODE_TOKEN:abc",
                "001007",
                "retail",
                "QUOTE-1",
                "PROMO-1",
                "10701039786,1,159.00",
                Map.of(),
                Map.of(
                        "_EVENT_MESSAGE_", "下单成功",
                        "shendaBillUploaded", true,
                        "shendaBillPayload", Map.of("billNo", "POS-INTERNAL-1"),
                        "shendaGiftCouponNo", "GIFT-1",
                        "shendaGiftRefundTask", Map.of("status", "PENDING")
                )
        )));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                mock(PosMemberClient.class), mock(PosPromotionClient.class));
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("billNum", "POS-INTERNAL-1");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response)
                .containsEntry("_EVENT_MESSAGE_", "下单成功")
                .containsEntry("shendaBillUploaded", true)
                .doesNotContainKeys("shendaBillPayload", "shendaGiftCouponNo", "shendaGiftRefundTask");
    }

    @Test
    void loginShouldReturnLegacyExternalLoginKeyAndPersistTokenHash() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                mock(PosMemberClient.class), mock(PosPromotionClient.class));
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("USERNAME", "system");
        form.add("PASSWORD", "choicelean");

        Map<String, Object> response = service.login(form);

        assertThat(response.get("_LOGIN_PASSED_")).isEqualTo("TRUE");
        assertThat(String.valueOf(response.get("externalLoginKey"))).startsWith("EL");
        ArgumentCaptor<String> tokenHashCaptor = ArgumentCaptor.forClass(String.class);
        verify(sessionRepository).save(tokenHashCaptor.capture(), eq("system"), any(OffsetDateTime.class));
        assertThat(tokenHashCaptor.getValue()).isNotEqualTo(response.get("externalLoginKey"));
    }

    @Test
    void tryCalcOrderShouldReturnLegacyAmountFieldsAndPaymentMethods() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of(
                        "availablePoints", 999L,
                        "availableCardCoinCent", 10000L,
                        "availableActivityCoinCent", 500L
                )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any()))
                .thenReturn(ApiResponse.ok(quote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);

        Map<String, Object> response = service.tryCalcOrder(orderForm("675M9FKD"));

        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo("100.00");
        assertThat((BigDecimal) response.get("favorable")).isEqualByComparingTo("0.00");
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("40.00");
        assertThat((BigDecimal) response.get("availCardCoin")).isEqualByComparingTo("100.00");
        assertThat((BigDecimal) response.get("availActCoin")).isEqualByComparingTo("5.00");
        assertThat((BigDecimal) response.get("canUseKCoin")).isEqualByComparingTo("40.00");
        assertThat((BigDecimal) response.get("yetCardCoin")).isEqualByComparingTo("0.00");
        assertThat(response.get("checkOutPaymentId")).isEqualTo("CASH");
        @SuppressWarnings("unchecked")
        Map<String, Object> paymentMethod = (Map<String, Object>) response.get("paymentMethod");
        assertThat(paymentMethod)
                .containsEntry("paymentMethodId", "CASH")
                .containsEntry("description", "现金");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> paymentMethodList = (List<Map<String, Object>>) response.get("paymentMethodList");
        assertThat(paymentMethodList)
                .hasSize(3)
                .anySatisfy(method -> assertThat(method)
                        .containsEntry("paymentMethodTypeId", "CASH")
                        .containsEntry("description", "现金"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectedCoupons =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(selectedCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("productPromoRuleId")).isEqualTo("00001");
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("50.00");
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("50.00");
            assertThat(coupon).doesNotContainKey("price");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availableCoupons =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availableCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("50.00");
            assertThat(coupon).doesNotContainKey("amount");
            assertThat(coupon).doesNotContainKey("price");
        });
        @SuppressWarnings("unchecked")
        Map<String, Object> partyMessage = (Map<String, Object>) response.get("partyMessage");
        assertThat(partyMessage)
                .containsEntry("partyId", "MBR_1")
                .containsEntry("memberNo", "MBR_1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat(item.get("shendaRowNo")).isEqualTo("1");
            assertThat((BigDecimal) item.get("price")).isEqualByComparingTo("50.00");
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("90.00");
        });
    }

    @Test
    void tryCalcOrderShouldNotDeductSelectedCouponTwiceOnPaymentPage() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any())).thenReturn(ApiResponse.ok(Map.of(
                "availableCardCoinCent", 0L,
                "availableActivityCoinCent", 0L
        )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(retailSelectedCouponQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("6260709277451686");
        form.set("productInfo", "10701039786,1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo("159.00");
        assertThat((BigDecimal) response.get("favorable")).isEqualByComparingTo("0.00");
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("150.82");
        assertThat(response).doesNotContainKey("_couponPaymentAllocations");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat((BigDecimal) item.get("price")).isEqualByComparingTo("159.00");
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("155.82");
        });
        assertThat((List<?>) response.get("usePromoList")).isEmpty();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectedCoupons =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(selectedCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("productPromoCodeId")).isEqualTo("6260709277451686");
            assertThat(coupon.get("productPromoRuleId")).isEqualTo("00001");
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("5.00");
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("5.00");
            assertThat(coupon).doesNotContainKey("price");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availableCoupons =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availableCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("5.00");
            assertThat(coupon).doesNotContainKeys("amount", "price");
        });
    }

    @Test
    void tryCalcOrderShouldExposeAmountCouponValueForPosSelection() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any())).thenReturn(ApiResponse.ok(Map.of(
                "availableCardCoinCent", 0L,
                "availableActivityCoinCent", 0L
        )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(retailAvailableCouponQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("productInfo", "10701039786,1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("155.82");
        assertThat((List<?>) response.get("productPromoCode")).isEmpty();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availableCoupons =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availableCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("5.00");
            assertThat(coupon).doesNotContainKeys("amount", "price");
        });
    }

    @Test
    void tryCalcOrderShouldCapCouponPaymentAtRemainingItemAmount() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any())).thenReturn(ApiResponse.ok(Map.of(
                "availableCardCoinCent", 0L,
                "availableActivityCoinCent", 0L
        )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(cappedSelectedCouponQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("HKPPOSCAP5000");
        form.set("productInfo", "10701049157,1,40.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("0.00");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectedCoupons =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(selectedCoupons).singleElement().satisfies(coupon ->
                assertThat(coupon)
                        .satisfies(item -> assertThat((BigDecimal) item.get("amount"))
                                .isEqualByComparingTo("40.00"))
                        .satisfies(item -> assertThat((BigDecimal) item.get("value"))
                                .isEqualByComparingTo("40.00")));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("40.00"));
    }

    @Test
    void diningScanShouldUseSixtyYuanPosPriceForMemberDiscount() {
        assertDiningPosPrice(false, false);
    }

    @Test
    void diningScanShouldUseSixtyYuanPosPriceWithFiveYuanCoupon() {
        assertDiningPosPrice(true, false);
    }

    @Test
    void diningReturnCalculationShouldKeepPosPriceAndNegativeAmounts() {
        assertDiningPosPrice(false, true);
    }

    private void assertDiningPosPrice(boolean withCoupon, boolean refund) {
        PosMobileApiSessionRepository sessions = mock(PosMobileApiSessionRepository.class);
        when(sessions.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orders = mock(PosMobileOrderRepository.class);
        PosMemberClient members = mock(PosMemberClient.class);
        when(members.resolveMemberCode(any())).thenReturn(ApiResponse.ok(member()));
        when(members.kcoinBalance(any())).thenReturn(ApiResponse.ok(Map.of(
                "availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosGoodsCatalogRepository catalog = mock(PosGoodsCatalogRepository.class);
        when(catalog.findSellPriceCent("00012555")).thenReturn(1000L);
        when(catalog.findSellPriceCent("20100066527")).thenReturn(5800L);
        PosPromotionClient promotion = mock(PosPromotionClient.class);
        String couponNo = "HKP-DINING-PRICE-COUPON-005";
        when(promotion.quote(any())).thenAnswer(invocation -> {
            Map<String, Object> payload = invocation.getArgument(0);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) payload.get("items");
            assertThat(items).hasSize(2);
            assertThat(items.get(0)).containsEntry("unitPriceCent", 1000L).containsEntry("quantity", 1);
            assertThat(items.get(1)).containsEntry("unitPriceCent", 5000L).containsEntry("quantity", 1);
            assertThat(payload.get("selectedCouponNos")).isEqualTo(withCoupon ? List.of(couponNo) : List.of());
            long couponDiscount = withCoupon ? 500L : 0L;
            return ApiResponse.ok(Map.of(
                    "quoteSnapshotNo", "HKP-DINING-PRICE-QUOTE-001",
                    "originalAmountCent", 6000L, "discountAmountCent", 300L + couponDiscount,
                    "payableAmountCent", 5700L - couponDiscount,
                    "itemAllocations", List.of(
                            Map.of("lineNo", "1", "itemId", "00012555", "originalAmountCent", 1000L,
                                    "discountAmountCent", 50L, "payableAmountCent", 950L),
                            Map.of("lineNo", "2", "itemId", "20100066527", "originalAmountCent", 5000L,
                                    "discountAmountCent", 250L + couponDiscount, "payableAmountCent", 4750L - couponDiscount)),
                    "availableCoupons", withCoupon ? List.of(Map.of(
                            "couponNo", couponNo, "couponType", "AMOUNT", "couponName", "满60减5",
                            "discountAmountCent", 500L, "available", true, "selected", true)) : List.of(),
                    "appliedDiscounts", withCoupon ? List.of(Map.of(
                            "discountCode", couponNo, "couponNo", couponNo, "discountAmountCent", 500L,
                            "affectedLineNos", List.of("2"))) : List.of()));
        });
        when(promotion.lock(any())).thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "HKP-DINING-PRICE-LOCK-001")));
        when(promotion.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        PosMobileApiService service = service(sessions, orders, members, promotion,
                mock(ShendaMobileApiClient.class), catalog);
        MultiValueMap<String, String> form = orderForm(withCoupon ? couponNo : "");
        form.set("productInfo", refund ? "00012555,-1,10.00,1@@20100066527,-1,50.00,2@@"
                : "00012555,1,10.00,1@@20100066527,1,50.00,2@@");
        form.set("storeType", "dinRoom");
        form.set("billNum", "HKP-DINING-PRICE-ORDER-001");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo(refund ? "-60.00" : "60.00");
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo(refund ? "-57.00" : withCoupon ? "52.00" : "57.00");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        BigDecimal lineTotal = productList.stream().map(item -> (BigDecimal) item.get("itemAmount"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(lineTotal).isEqualByComparingTo(refund ? "-57.00" : "57.00");
        if (withCoupon) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> coupons = (List<Map<String, Object>>) response.get("productPromoCode");
            assertThat(coupons).singleElement().satisfies(coupon ->
                    assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("5.00"));
        }
        if (!refund) {
            Map<String, Object> confirmed = service.confirmOrder(form);
            assertThat(confirmed).containsEntry("_EVENT_MESSAGE_", "下单成功");
            ArgumentCaptor<PosMobileOrderRecord> saved = ArgumentCaptor.forClass(PosMobileOrderRecord.class);
            verify(orders).saveOrder(saved.capture());
            assertThat((BigDecimal) saved.getValue().quoteResponse().get("amount"))
                    .isEqualByComparingTo(withCoupon ? "52.00" : "57.00");
        }
        verify(catalog, never()).findSellPriceCent(anyString());
    }

    @Test
    void tryCalcOrderShouldReturnDiningNetAmountWithoutReceiptDiscountFields() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any())).thenReturn(ApiResponse.ok(Map.of(
                "availableCardCoinCent", 0L,
                "availableActivityCoinCent", 0L
        )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(diningMemberCouponQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("HKPPOSDINING260714001");
        form.set("productInfo", "20100053289,1,68.00");
        form.set("productStoreId", "001");
        form.set("storeType", "dinRoom");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo("68.00");
        assertThat((BigDecimal) response.get("favorable")).isEqualByComparingTo("0.00");
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("59.60");
        assertThat((List<?>) response.get("usePromoList")).isEmpty();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("64.60"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectedCoupons =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(selectedCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("5.00");
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("5.00");
        });
    }

    @Test
    void tryCalcOrderShouldNormalizeLegacyReturnQuantityForMemberBenefits() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of(
                        "availableCardCoinCent", 0L,
                        "availableActivityCoinCent", 0L
                )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any()))
                .thenReturn(ApiResponse.ok(retailMemberQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("productInfo", "10701049157,-1,79.00");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        ArgumentCaptor<Map<String, Object>> quoteRequestCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).quote(quoteRequestCaptor.capture());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) quoteRequestCaptor.getValue().get("items");
        assertThat(items).singleElement().satisfies(item -> {
            assertThat(item.get("itemId")).isEqualTo("10701049157");
            assertThat(item.get("quantity")).isEqualTo(1);
            assertThat(item.get("unitPriceCent")).isEqualTo(7900L);
        });
        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo("-79.00");
        assertThat((BigDecimal) response.get("favorable")).isEqualByComparingTo("-1.58");
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("-77.42");
        assertThat(response.get("checkOutPaymentId")).isEqualTo("CASH");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat(item.get("quantity")).isEqualTo(-1);
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("-77.42");
            assertThat((BigDecimal) item.get("price")).isEqualByComparingTo("79.00");
        });
    }

    @Test
    void tryCalcOrderShouldReuseOriginalOrderCouponSnapshotForLegacyReturn() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001007", "retail"))
                .thenReturn(List.of(retailCouponOrderRecord()));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("productInfo", "10701039786,-1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo("-159.00");
        assertThat((BigDecimal) response.get("favorable")).isEqualByComparingTo("-14.00");
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("-145.00");
        assertThat(response.get("checkOutPaymentId")).isEqualTo("CASH");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productPromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(productPromoCodes).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("productPromoCodeId")).isEqualTo("6260704000002013");
            assertThat(coupon.get("productPromoRuleId")).isEqualTo("00001");
            assertThat(coupon.get("promoCodeType")).isEqualTo(2);
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("0.00");
            assertThat(coupon).doesNotContainKey("amount");
            assertThat(coupon).doesNotContainKey("price");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availablePromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availablePromoCodes).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("productPromoRuleId")).isEqualTo("00001");
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("0.00");
            assertThat(coupon).doesNotContainKey("amount");
            assertThat(coupon).doesNotContainKey("price");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat(item.get("quantity")).isEqualTo(-1);
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("-145.00");
            assertThat((BigDecimal) item.get("price")).isEqualByComparingTo("159.00");
        });
        verifyNoInteractions(promotionClient);
    }

    @Test
    void tryCalcOrderShouldKeepZeroItemAmountForGiftCouponLegacyReturn() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001019", "retail"))
                .thenReturn(List.of(retailGiftCouponOrderRecord()));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("productInfo", "10816033345,-1,10.00");
        form.set("productStoreId", "001019");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("0.00");
        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo("-10.00");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat(item.get("quantity")).isEqualTo(-1);
            // 对齐历史成功礼品券退单：itemAmount=0，不能把券额加回成 -9.80
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("0.00");
            assertThat((BigDecimal) item.get("price")).isEqualByComparingTo("10.00");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productPromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(productPromoCodes).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(4);
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("0.00");
            assertThat(coupon).doesNotContainKey("amount");
        });
        verifyNoInteractions(promotionClient);
    }

    @Test
    void tryCalcOrderShouldReuseSelectedCouponPaymentWithNegativeSignForNewSnapshotReturn() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001007", "retail"))
                .thenReturn(List.of(retailCouponPaymentOrderRecord()));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, mock(PosPromotionClient.class));
        MultiValueMap<String, String> form = orderForm("");
        form.set("productInfo", "10701039786,-1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("-150.82");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productPromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(productPromoCodes).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("-5.00");
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("-5.00");
            assertThat(coupon).doesNotContainKey("price");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availablePromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availablePromoCodes).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(1);
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("-5.00");
            assertThat(coupon).doesNotContainKeys("amount", "price");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("-155.82"));
        BigDecimal posSettlementAmount = ((BigDecimal) productList.getFirst().get("itemAmount"))
                .subtract((BigDecimal) availablePromoCodes.getFirst().get("value"));
        assertThat(posSettlementAmount).isEqualByComparingTo("-150.82");
    }

    @Test
    void tryCalcOrderShouldExposeNegativeCouponPaymentWhenOriginalSnapshotIsMissing() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any())).thenReturn(ApiResponse.ok(Map.of(
                "availableCardCoinCent", 0L,
                "availableActivityCoinCent", 0L
        )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(retailSelectedCouponQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("6260709277451686");
        form.set("productInfo", "10701039786,-1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("-150.82");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productPromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(productPromoCodes).singleElement().satisfies(coupon -> {
            assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("-5.00");
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("-5.00");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availablePromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availablePromoCodes).singleElement().satisfies(coupon -> {
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("-5.00");
            assertThat(coupon).doesNotContainKeys("amount", "price");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("-155.82"));
    }

    @Test
    void tryCalcOrderShouldKeepNormalizedHistoricalSnapshotWithoutInventingCouponPayment() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001007", "retail"))
                .thenReturn(List.of(retailNormalizedCouponOrderRecord()));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, mock(PosPromotionClient.class));
        MultiValueMap<String, String> form = orderForm("");
        form.set("productInfo", "10701039786,-1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("-150.82");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productPromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(productPromoCodes).singleElement().satisfies(coupon -> {
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("0.00");
            assertThat(coupon).doesNotContainKey("amount");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availablePromoCodes =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availablePromoCodes).singleElement().satisfies(coupon ->
                assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("0.00"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("-150.82"));
    }

    @Test
    void tryCalcReturnGoodsShouldKeepNormalSnapshotRefundAmountWithoutLegacyCouponPrice() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_5"))
                .thenReturn(Optional.of(retailNormalizedCouponOrderRecord()));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                mock(PosMemberClient.class), mock(PosPromotionClient.class));
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "WXS_DN0001_20260713102823_5");
        form.add("productInfo", "10701039786,1,1");

        Map<String, Object> response = service.tryCalcReturnGoods(form);

        assertThat((BigDecimal) response.get("nowReturnAmount")).isEqualByComparingTo("150.82");
        assertThat((BigDecimal) response.get("totalAmount")).isEqualByComparingTo("150.82");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refundList = (List<Map<String, Object>>) response.get("refundList");
        assertThat(refundList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("amount")).isEqualByComparingTo("150.82"));
    }

    @Test
    void tryCalcOrderShouldApplySelectedCardCoinAmount() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 10000L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any()))
                .thenReturn(ApiResponse.ok(quote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("675M9FKD");
        form.add("cardCoin", "15.00");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("25.00");
        assertThat((BigDecimal) response.get("yetCardCoin")).isEqualByComparingTo("15.00");
        assertThat((BigDecimal) response.get("KCoinOffsetAmount")).isEqualByComparingTo("15.00");
        @SuppressWarnings("unchecked")
        Map<String, Object> paymentMethod = (Map<String, Object>) response.get("paymentMethod");
        assertThat(paymentMethod.get("paymentMethodId")).isEqualTo("CARDCOIN_PAY");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectedCoupons =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(selectedCoupons).singleElement().satisfies(coupon ->
                assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("50.00"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("90.00"));
    }

    @Test
    void tryCalcOrderShouldApplySelectedActivityCoinAmount() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of(
                        "availableCardCoinCent", 0L,
                        "availableActivityCoinCent", 2000L
                )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any()))
                .thenReturn(ApiResponse.ok(quote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("675M9FKD");
        form.add("actCoin", "15.00");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("25.00");
        assertThat((BigDecimal) response.get("availActCoin")).isEqualByComparingTo("20.00");
        assertThat((BigDecimal) response.get("yetActCoin")).isEqualByComparingTo("15.00");
        @SuppressWarnings("unchecked")
        Map<String, Object> paymentMethod = (Map<String, Object>) response.get("paymentMethod");
        assertThat(paymentMethod.get("paymentMethodId")).isEqualTo("ACTCOIN_PAY");
    }

    @Test
    void confirmReturnGoodsShouldBeIdempotentAndReturnCoupons() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        when(orderRepository.findOrder("CYPOS-1")).thenReturn(Optional.of(orderRecord()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("675M9FKD"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                mock(PosMemberClient.class), promotionClient);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "CYPOS-1");
        form.add("productInfo", "20300015905,1,1");

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response.get("_EVENT_MESSAGE_")).isEqualTo("退货成功！");
        assertThat(response.get("isFull")).isEqualTo("Y");
        assertThat(response.get("coupon")).isEqualTo(1);
        assertThat(response.get("couponReturnStatus")).isEqualTo("returned");
        assertThat(response.get("returnedCouponNos")).isEqualTo(List.of("675M9FKD"));
        verify(promotionClient).refundReturnCoupons(any());
        verify(orderRepository).saveReturn(anyString(), eq("CYPOS-1"), anyString(), eq("20300015905,1,1"), any());
    }

    @Test
    void confirmOrderShouldRouteLegacyNegativeQuantityToOriginalOrderReturn() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_1"))
                .thenReturn(Optional.of(new PosMobileOrderRecord(
                        "WXS_DN0001_20260713102823_1",
                        "MBR_1",
                        "openid-1",
                        "MEMBER_CODE_TOKEN:abc",
                        "001007",
                        "retail",
                        "QUOTE-1",
                        "PROMO-1",
                        "10701049157,1,79.00",
                        Map.of("productList", List.of(Map.of(
                                "shendaRowNo", "1",
                                "productId", "10701049157",
                                "quantity", 1,
                                "itemAmount", "77.42"
                        ))),
                        Map.of("_EVENT_MESSAGE_", "下单成功")
                )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 0,
                "pendingReviewCount", 1,
                "pendingReviewCouponNos", List.of("6260704000001973"),
                "notReturnedCount", 0
        )));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("partyId", "MEMBER_CODE_TOKEN:abc");
        form.add("billNum", "WXS_DN0001_20260713102823_2");
        form.add("productInfo", "10701049157,-1,79.00");
        form.add("productStoreId", "001007");
        form.add("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("_EVENT_MESSAGE_")).isEqualTo("退货成功！");
        assertThat(response.get("orderId")).isEqualTo("WXS_DN0001_20260713102823_1");
        assertThat((BigDecimal) response.get("nowReturnAmount")).isEqualByComparingTo("77.42");
        assertThat(response.get("isFull")).isEqualTo("Y");
        assertThat(response.get("couponReturnStatus")).isEqualTo("pendingReview");
        ArgumentCaptor<Map<String, Object>> refundRequestCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).refundReturnCoupons(refundRequestCaptor.capture());
        assertThat(refundRequestCaptor.getValue())
                .containsEntry("orderNo", "WXS_DN0001_20260713102823_1")
                .containsEntry("refundAmountCent", 7742L)
                .containsEntry("refundType", "FULL")
                .containsEntry("reason", "POS_FULL_RETURN");
        verify(orderRepository).saveReturn(
                anyString(),
                eq("WXS_DN0001_20260713102823_1"),
                anyString(),
                eq("10701049157,-1,79.00"),
                any()
        );
    }

    @Test
    void confirmOrderShouldRefundLatestMatchingOrderIncludingOriginalCoupon() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = retailCouponOrderRecord();
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_5")).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001007", "retail"))
                .thenReturn(List.of(originalOrder));
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_3"))
                .thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("6260704000002013"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("partyId", "MEMBER_CODE_TOKEN:abc");
        form.add("billNum", "WXS_DN0001_20260713102823_5");
        form.add("productInfo", "10701039786,-1,159.00");
        form.add("productStoreId", "001007");
        form.add("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("orderId")).isEqualTo("WXS_DN0001_20260713102823_3");
        assertThat((BigDecimal) response.get("nowReturnAmount")).isEqualByComparingTo("145.00");
        assertThat(response.get("couponReturnStatus")).isEqualTo("returned");
        assertThat(response.get("returnedCouponNos")).isEqualTo(List.of("6260704000002013"));
        ArgumentCaptor<Map<String, Object>> refundRequestCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).refundReturnCoupons(refundRequestCaptor.capture());
        assertThat(refundRequestCaptor.getValue())
                .containsEntry("orderNo", "WXS_DN0001_20260713102823_3")
                .containsEntry("refundAmountCent", 14500L)
                .containsEntry("refundType", "FULL")
                .containsEntry("reason", "POS_FULL_RETURN");
        verify(orderRepository).saveReturn(
                anyString(),
                eq("WXS_DN0001_20260713102823_3"),
                anyString(),
                eq("10701039786,-1,159.00"),
                any()
        );
    }

    @Test
    void confirmOrderShouldTreatPositiveQuantityCyposBillAsFullReturn() {
        String originalOrderNo = "CYPOS-2026071403395313";
        String returnBillNo = "CYPOS-2026071403395315";
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = cyposCouponOrderRecord(originalOrderNo);
        when(orderRepository.findOrder(returnBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findOrder(originalOrderNo)).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponseBySourceReturnBillNo(returnBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders(
                eq("openid-1"),
                eq("001007"),
                eq("retail"),
                eq(Duration.ofMinutes(5))
        )).thenReturn(List.of(originalOrder));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("6260709277451686"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("6260713268912359");
        form.set("billNum", returnBillNo);
        form.set("productInfo", "10701039786,1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response)
                .containsEntry("_EVENT_MESSAGE_", "退货成功！")
                .containsEntry("orderId", originalOrderNo)
                .containsEntry("sourceReturnBillNo", returnBillNo)
                .containsEntry("couponReturnStatus", "returned");
        assertThat((BigDecimal) response.get("nowReturnAmount")).isEqualByComparingTo("150.82");
        ArgumentCaptor<Map<String, Object>> refundRequestCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).refundReturnCoupons(refundRequestCaptor.capture());
        assertThat(refundRequestCaptor.getValue())
                .containsEntry("orderNo", originalOrderNo)
                .containsEntry("refundType", "FULL")
                .containsEntry("refundAmountCent", 15082L)
                .containsEntry("reason", "POS_FULL_RETURN");
        verify(promotionClient, never()).quote(any());
        verify(promotionClient, never()).lock(any());
        verify(promotionClient, never()).confirm(any());
        ArgumentCaptor<Map<String, Object>> savedResponseCaptor = ArgumentCaptor.forClass(Map.class);
        verify(orderRepository).saveReturn(
                anyString(),
                eq(originalOrderNo),
                anyString(),
                eq("10701039786,1,159.00"),
                savedResponseCaptor.capture()
        );
        assertThat(savedResponseCaptor.getValue()).containsEntry("sourceReturnBillNo", returnBillNo);
        verify(orderRepository, never()).saveOrder(any());
        verify(orderRepository).recordReturnAttempt(
                eq(returnBillNo), eq(originalOrderNo), eq("openid-1"), eq("001007"), eq("retail"),
                eq("10701039786,1,159.00"), eq("ADJACENT"));
        verify(orderRepository).completeReturnAttempt(returnBillNo, originalOrderNo);
        verify(orderRepository, never()).failReturnAttempt(anyString(), anyString(), any(), any());
    }

    @Test
    void confirmOrderShouldMatchRetriedPositiveQuantityReturnAfterFailedAttempt() {
        // 生产案例：…8118 退单三次失败，17 分钟后收银员以 …8120 重试，已超出 5 分钟窗口和序号间隔 2。
        String originalOrderNo = "CYPOS-2026090403418117";
        String retryBillNo = "CYPOS-2026090403418120";
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = cyposCouponOrderRecord(originalOrderNo);
        when(orderRepository.findOrder(retryBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findOrder(originalOrderNo)).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponseBySourceReturnBillNo(retryBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders(
                eq("openid-1"),
                eq("001007"),
                eq("retail"),
                eq(Duration.ofMinutes(5))
        )).thenReturn(List.of());
        when(orderRepository.findRecentUnreturnedOrders(
                eq("openid-1"),
                eq("001007"),
                eq("retail"),
                eq(Duration.ofHours(24))
        )).thenReturn(List.of(originalOrder));
        when(orderRepository.hasUncompletedReturnAttempt(originalOrderNo)).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("6260709277451686"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("billNum", retryBillNo);
        form.set("productInfo", "10701039786,1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response)
                .containsEntry("_EVENT_MESSAGE_", "退货成功！")
                .containsEntry("orderId", originalOrderNo)
                .containsEntry("sourceReturnBillNo", retryBillNo);
        verify(promotionClient).refundReturnCoupons(any());
        verify(promotionClient, never()).quote(any());
        verify(promotionClient, never()).lock(any());
        verify(promotionClient, never()).confirm(any());
        verify(orderRepository, never()).saveOrder(any());
        verify(orderRepository).recordReturnAttempt(
                eq(retryBillNo), eq(originalOrderNo), eq("openid-1"), eq("001007"), eq("retail"),
                eq("10701039786,1,159.00"), eq("RETRY"));
        verify(orderRepository).completeReturnAttempt(retryBillNo, originalOrderNo);
    }

    @Test
    void confirmOrderShouldNotMatchRetryWindowWithoutFailedAttempt() {
        // 重试窗口内有同商品原单但从未被识别为退单目标：仍按新销售处理，避免误退。
        String originalOrderNo = "CYPOS-2026090403418069";
        String saleBillNo = "CYPOS-2026090403418107";
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder(saleBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findReturnResponseBySourceReturnBillNo(saleBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders(
                eq("openid-1"),
                eq("001007"),
                eq("retail"),
                eq(Duration.ofHours(24))
        )).thenReturn(List.of(cyposCouponOrderRecord(originalOrderNo)));
        when(orderRepository.hasUncompletedReturnAttempt(originalOrderNo)).thenReturn(false);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(retailSelectedCouponQuote()));
        when(promotionClient.lock(any()))
                .thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-CYPOS-SALE-2")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("6260709277451686");
        form.set("billNum", saleBillNo);
        form.set("productInfo", "10701039786,1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response)
                .containsEntry("_EVENT_MESSAGE_", "下单成功")
                .containsEntry("orderId", saleBillNo);
        verify(orderRepository).saveOrder(any());
        verify(promotionClient, never()).refundReturnCoupons(any());
        verify(orderRepository, never()).recordReturnAttempt(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirmOrderShouldRecordFailedPositiveQuantityReturnAttempt() {
        String originalOrderNo = "CYPOS-2026071403395313";
        String returnBillNo = "CYPOS-2026071403395315";
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = cyposCouponOrderRecord(originalOrderNo);
        when(orderRepository.findOrder(returnBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findOrder(originalOrderNo)).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponseBySourceReturnBillNo(returnBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders(
                eq("openid-1"),
                eq("001007"),
                eq("retail"),
                eq(Duration.ofMinutes(5))
        )).thenReturn(List.of(originalOrder));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any()))
                .thenReturn(ApiResponse.<Map<String, Object>>failure("PROMOTION_REFUND_FAILED", "券退回失败"));
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("billNum", returnBillNo);
        form.set("productInfo", "10701039786,1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        assertThatThrownBy(() -> service.confirmOrder(form)).isInstanceOf(BizException.class);

        verify(orderRepository).recordReturnAttempt(
                eq(returnBillNo), eq(originalOrderNo), eq("openid-1"), eq("001007"), eq("retail"),
                eq("10701039786,1,159.00"), eq("ADJACENT"));
        verify(orderRepository).failReturnAttempt(eq(returnBillNo), eq(originalOrderNo), anyString(), any());
        verify(orderRepository, never()).completeReturnAttempt(anyString(), anyString());
        verify(orderRepository, never()).saveOrder(any());
    }

    @Test
    void confirmOrderShouldReuseCompletedPositiveQuantityReturnByReturnBillNo() {
        String returnBillNo = "CYPOS-2026071403395314";
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder(returnBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findReturnResponseBySourceReturnBillNo(returnBillNo)).thenReturn(Optional.of(Map.of(
                "_EVENT_MESSAGE_", "退货成功！",
                "orderId", "CYPOS-2026071403395313",
                "sourceReturnBillNo", returnBillNo,
                "isFull", "Y"
        )));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("6260713268912359");
        form.set("billNum", returnBillNo);

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response)
                .containsEntry("_EVENT_MESSAGE_", "退货成功！")
                .containsEntry("orderId", "CYPOS-2026071403395313")
                .containsEntry("sourceReturnBillNo", returnBillNo);
        verifyNoInteractions(memberClient, promotionClient);
        verify(orderRepository, never()).saveOrder(any());
        verify(orderRepository, never()).saveReturn(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void confirmOrderShouldKeepPositiveQuantityBillOutsideSequenceGapAsSale() {
        String originalOrderNo = "CYPOS-2026071403395313";
        String saleBillNo = "CYPOS-2026071403395316";
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder(saleBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findReturnResponseBySourceReturnBillNo(saleBillNo)).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders(
                eq("openid-1"),
                eq("001007"),
                eq("retail"),
                eq(Duration.ofMinutes(5))
        )).thenReturn(List.of(cyposCouponOrderRecord(originalOrderNo)));
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(retailSelectedCouponQuote()));
        when(promotionClient.lock(any()))
                .thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-CYPOS-SALE-1")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("6260709277451686");
        form.set("billNum", saleBillNo);
        form.set("productInfo", "10701039786,1,159.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response)
                .containsEntry("_EVENT_MESSAGE_", "下单成功")
                .containsEntry("orderId", saleBillNo);
        ArgumentCaptor<PosMobileOrderRecord> orderCaptor = ArgumentCaptor.forClass(PosMobileOrderRecord.class);
        verify(orderRepository).saveOrder(orderCaptor.capture());
        Map<String, Object> savedQuote = orderCaptor.getValue().quoteResponse();
        assertThat((BigDecimal) savedQuote.get("amount")).isEqualByComparingTo("150.82");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> savedProducts =
                (List<Map<String, Object>>) savedQuote.get("productList");
        assertThat(savedProducts).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("150.82"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> savedCoupons =
                (List<Map<String, Object>>) savedQuote.get("productPromoCode");
        assertThat(savedCoupons).singleElement().satisfies(coupon -> {
            assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("5.00");
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("5.00");
        });
        @SuppressWarnings("unchecked")
        Map<String, Object> savedCouponAllocations =
                (Map<String, Object>) savedQuote.get("_couponPaymentAllocations");
        assertThat((BigDecimal) savedCouponAllocations.get("1")).isEqualByComparingTo("5.00");
        verify(orderRepository, never()).saveReturn(anyString(), anyString(), anyString(), anyString(), any());
        verify(promotionClient, never()).refundReturnCoupons(any());
    }

    @Test
    void legacyGiftReturnShouldUploadNegativeShendaBillBeforeReturningCouponAndSavingReturn() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = shendaGiftOrderRecord("HKP_POS_RETAIL_260713_11", true);
        when(orderRepository.findOrder("HKP_POS_RETAIL_260713_12")).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001007", "retail"))
                .thenReturn(List.of(originalOrder));
        when(orderRepository.findOrder("HKP_POS_RETAIL_260713_11")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("HKPPOSGIFT260713011"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        when(shendaClient.uploadBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        PosShendaRefundTaskRepository taskRepository =
                statefulShendaTaskRepository(PosShendaRefundStage.PENDING);
        String sourceReturnBillNo = "HKP_POS_RETAIL_260713_12";
        when(callLogRepository.findSuccessfulShendaBillPayload(sourceReturnBillNo))
                .thenReturn(Optional.empty());
        PosMobileApiService service = service(sessionRepository, orderRepository, taskRepository, memberClient,
                promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("partyId", "MEMBER_CODE_TOKEN:abc");
        form.add("billNum", sourceReturnBillNo);
        form.add("productInfo", "10701039786,-1,159.00");
        form.add("productStoreId", "001007");
        form.add("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("shendaRefundBillUploaded")).isEqualTo(true);
        assertThat(response.get("shendaRefundBillNo")).isEqualTo(sourceReturnBillNo);
        assertThat(response.get("sourceReturnBillNo")).isEqualTo(sourceReturnBillNo);
        ArgumentCaptor<ShendaBillUploadRequest> shendaCaptor =
                ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(shendaClient).uploadBill(shendaCaptor.capture());
        ShendaBillUploadRequest refundBill = shendaCaptor.getValue();
        assertThat(refundBill.billNo()).isEqualTo(sourceReturnBillNo);
        assertThat(refundBill.locationCode()).isEqualTo("001007");
        assertThat(refundBill.storageCode()).isEqualTo("001007");
        assertThat(refundBill.goodsInfo()).singleElement().satisfies(goods -> {
            assertThat(goods.get("goodscode")).isEqualTo("10701039786");
            assertThat(goods.get("GoodsCount")).isEqualTo(-1);
            assertThat(goods.get("sellprice")).isEqualTo("159.00");
            assertThat(goods.get("PaySum")).isEqualTo("-159.00");
        });
        assertThat(refundBill.payInfo()).singleElement().satisfies(pay -> {
            assertThat(pay.get("PayTypeCode")).isEqualTo("25");
            assertThat(pay.get("PaySum")).isEqualTo("-159.00");
        });
        ArgumentCaptor<Map<String, Object>> refundCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).refundReturnCoupons(refundCaptor.capture());
        assertThat(refundCaptor.getValue())
                .containsEntry("couponNos", List.of("HKPPOSGIFT260713011"))
                .containsEntry("reason", "POS_SHENDA_GIFT_FULL_RETURN")
                .containsEntry("refundType", "FULL");
        InOrder inOrder = inOrder(shendaClient, promotionClient, taskRepository);
        inOrder.verify(shendaClient).uploadBill(any());
        inOrder.verify(promotionClient).refundReturnCoupons(any());
        inOrder.verify(taskRepository).saveReturnAndComplete(
                eq("HKP_POS_RETAIL_260713_11"), anyString(), any());
    }

    @Test
    void pendingDiningRefundShouldReturnCouponWithoutUploadingJxcBill() {
        PosMobileOrderRecord retailOrder = shendaGiftOrderRecord("HKP-POS-DINING-RETRY-001", true);
        PosMobileOrderRecord order = new PosMobileOrderRecord(
                retailOrder.orderId(), retailOrder.memberNo(), retailOrder.userId(), retailOrder.partyId(),
                retailOrder.productStoreId(), "dinRoom", retailOrder.quoteSnapshotNo(),
                retailOrder.promotionSnapshotNo(), retailOrder.productInfo(),
                retailOrder.quoteResponse(), retailOrder.confirmResponse());
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder(order.orderId())).thenReturn(Optional.of(order));
        PosShendaRefundTaskRepository tasks = statefulShendaTaskRepository(PosShendaRefundStage.PENDING_COMPENSATION);
        tasks.prepare(new PosShendaRefundTask.Draft(
                order.orderId(), order.orderId(), "HKP-POS-DINING-REFUND-001", "HKP-DINING-HASH",
                "HKP-DINING-RETURN-001", "HKP-PAYLOAD-HASH",
                Map.of(PosShendaRefundTask.CONTEXT_PRODUCT_INFO, order.productInfo(),
                        PosShendaRefundTask.CONTEXT_RETURN_RESPONSE, Map.of("nowReturnAmount", "0.00"),
                        PosShendaRefundTask.CONTEXT_COUPON_NOS, List.of("HKPPOSGIFT260713011")),
                shendaBillPayload("HKP-POS-DINING-REFUND-001", -1, "-159.00"), 8));
        PosShendaRefundTask claimed = tasks.claimByOrderId(order.orderId(), "HKP-WORKER", Duration.ofMinutes(2)).orElseThrow();
        when(tasks.claimDue(anyString(), any(Integer.class), any())).thenReturn(List.of(claimed));
        PosPromotionClient promotion = mock(PosPromotionClient.class);
        when(promotion.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1, "returnedCouponNos", List.of("HKPPOSGIFT260713011"))));
        ShendaMobileApiClient shenda = mock(ShendaMobileApiClient.class);
        ThirdPartyApiCallLogRepository callLogs = mock(ThirdPartyApiCallLogRepository.class);
        PosMobileApiService service = service(mock(PosMobileApiSessionRepository.class), orderRepository,
                tasks, mock(PosMemberClient.class), promotion, shenda, callLogs);

        service.retryPendingShendaGiftRefunds();

        verifyNoInteractions(shenda, callLogs);
        verify(promotion).refundReturnCoupons(any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> result = ArgumentCaptor.forClass(Map.class);
        verify(tasks).saveReturnAndComplete(eq(order.orderId()), anyString(), result.capture());
        assertThat(result.getValue()).containsEntry("_EVENT_MESSAGE_", "退货成功！")
                .doesNotContainKeys("shendaRefundBillUploaded", "shendaRefundBillNo");
    }

    @Test
    void diningReturnShouldSkipShendaWithSavedSnapshot() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord retailOrder = shendaGiftOrderRecord("HKP-POS-HISTORY-GIFT-001", true);
        PosMobileOrderRecord originalOrder = new PosMobileOrderRecord(
                retailOrder.orderId(), retailOrder.memberNo(), retailOrder.userId(), retailOrder.partyId(),
                retailOrder.productStoreId(), "dinRoom", retailOrder.quoteSnapshotNo(),
                retailOrder.promotionSnapshotNo(), retailOrder.productInfo(),
                retailOrder.quoteResponse(), retailOrder.confirmResponse());
        when(orderRepository.findOrder("HKP-POS-HISTORY-GIFT-001")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("HKPPOSGIFT260713011"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        when(shendaClient.uploadBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        when(callLogRepository.findSuccessfulShendaBillPayload("HKP-POS-HISTORY-GIFT-001"))
                .thenReturn(Optional.of(shendaBillPayload("HKP-POS-HISTORY-GIFT-001", 1, "159.00")));
        PosMobileApiService service = service(sessionRepository, orderRepository, mock(PosMemberClient.class),
                promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "HKP-POS-HISTORY-GIFT-001");
        form.add("productInfo", "10701039786,1,1");
        String expectedRefundBillNo = shendaRefundBillNo("HKP-POS-HISTORY-GIFT-001");
        when(callLogRepository.findSuccessfulShendaBillPayload(expectedRefundBillNo))
                .thenReturn(Optional.empty());

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response).containsEntry("_EVENT_MESSAGE_", "退货成功！");
        assertThat(response).doesNotContainKey("shendaRefundBillNo");
        verifyNoInteractions(shendaClient, callLogRepository);
        verify(promotionClient).refundReturnCoupons(any());
        verify(orderRepository).saveReturn(anyString(), eq(originalOrder.orderId()), anyString(), anyString(), any());
    }

    @Test
    void diningReturnShouldSkipShendaWithHistoricalLog() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord retailOrder = shendaGiftOrderRecord("HKP-POS-HISTORY-GIFT-001", false);
        PosMobileOrderRecord originalOrder = new PosMobileOrderRecord(
                retailOrder.orderId(), retailOrder.memberNo(), retailOrder.userId(), retailOrder.partyId(),
                retailOrder.productStoreId(), "dinRoom", retailOrder.quoteSnapshotNo(),
                retailOrder.promotionSnapshotNo(), retailOrder.productInfo(),
                retailOrder.quoteResponse(), retailOrder.confirmResponse());
        when(orderRepository.findOrder("HKP-POS-HISTORY-GIFT-001")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("HKPPOSGIFT260713011"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        when(shendaClient.uploadBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        when(callLogRepository.findSuccessfulShendaBillPayload("HKP-POS-HISTORY-GIFT-001"))
                .thenReturn(Optional.of(shendaBillPayload("HKP-POS-HISTORY-GIFT-001", 1, "159.00")));
        PosMobileApiService service = service(sessionRepository, orderRepository, mock(PosMemberClient.class),
                promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "HKP-POS-HISTORY-GIFT-001");
        form.add("productInfo", "10701039786,1,1");
        String expectedRefundBillNo = shendaRefundBillNo("HKP-POS-HISTORY-GIFT-001");
        when(callLogRepository.findSuccessfulShendaBillPayload(expectedRefundBillNo))
                .thenReturn(Optional.empty());

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response).containsEntry("_EVENT_MESSAGE_", "退货成功！");
        assertThat(response).doesNotContainKey("shendaRefundBillNo");
        verifyNoInteractions(shendaClient, callLogRepository);
        verify(promotionClient).refundReturnCoupons(any());
        verify(orderRepository).saveReturn(anyString(), eq(originalOrder.orderId()), anyString(), anyString(), any());
    }

    @Test
    void confirmReturnGoodsShouldUseHistoricalShendaLogAndStableRefundBillNo() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = shendaGiftOrderRecord("HKP-POS-HISTORY-GIFT-001", false);
        when(orderRepository.findOrder("HKP-POS-HISTORY-GIFT-001")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("HKPPOSGIFT260713011"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        when(shendaClient.uploadBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        when(callLogRepository.findSuccessfulShendaBillPayload("HKP-POS-HISTORY-GIFT-001"))
                .thenReturn(Optional.of(shendaBillPayload("HKP-POS-HISTORY-GIFT-001", 1, "159.00")));
        PosMobileApiService service = service(sessionRepository, orderRepository, mock(PosMemberClient.class),
                promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "HKP-POS-HISTORY-GIFT-001");
        form.add("productInfo", "10701039786,1,1");
        String expectedRefundBillNo = shendaRefundBillNo("HKP-POS-HISTORY-GIFT-001");
        when(callLogRepository.findSuccessfulShendaBillPayload(expectedRefundBillNo))
                .thenReturn(Optional.empty());

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response.get("shendaRefundBillNo")).isEqualTo(expectedRefundBillNo);
        ArgumentCaptor<ShendaBillUploadRequest> requestCaptor =
                ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(shendaClient).uploadBill(requestCaptor.capture());
        assertThat(requestCaptor.getValue().billNo()).isEqualTo(expectedRefundBillNo);
    }

    @Test
    void successfulLocalShendaRefundLogShouldSkipDuplicateVendorUpload() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = shendaGiftOrderRecord("HKP-POS-GIFT-IDEMPOTENT-001", true);
        when(orderRepository.findOrder("HKP-POS-GIFT-IDEMPOTENT-001")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("HKPPOSGIFT260713011"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        PosShendaRefundTaskRepository taskRepository =
                statefulShendaTaskRepository(PosShendaRefundStage.PENDING);
        String productInfo = "10701039786,1,1";
        String refundBillNo = shendaRefundBillNo("HKP-POS-GIFT-IDEMPOTENT-001");
        when(callLogRepository.findSuccessfulShendaBillPayload(refundBillNo))
                .thenReturn(Optional.of(shendaBillPayload(refundBillNo, -1, "-159.00")));
        PosMobileApiService service = service(sessionRepository, orderRepository, taskRepository,
                mock(PosMemberClient.class), promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "HKP-POS-GIFT-IDEMPOTENT-001");
        form.add("productInfo", productInfo);

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response.get("shendaRefundBillNo")).isEqualTo(refundBillNo);
        verifyNoInteractions(shendaClient);
        verify(promotionClient).refundReturnCoupons(any());
        verify(taskRepository).saveReturnAndComplete(
                eq("HKP-POS-GIFT-IDEMPOTENT-001"), anyString(), any());
    }

    @Test
    void couponReturnedTaskShouldResumeWithoutReturningCouponTwice() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = shendaGiftOrderRecord("HKP-POS-GIFT-RESUME-001", true);
        when(orderRepository.findOrder("HKP-POS-GIFT-RESUME-001")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        PosShendaRefundTaskRepository taskRepository =
                statefulShendaTaskRepository(PosShendaRefundStage.COUPON_RETURNED);
        PosMobileApiService service = service(sessionRepository, orderRepository, taskRepository,
                mock(PosMemberClient.class), promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "HKP-POS-GIFT-RESUME-001");
        form.add("productInfo", "10701039786,1,1");

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response.get("coupon")).isEqualTo(1);
        assertThat(response.get("couponReturnStatus")).isEqualTo("returned");
        verifyNoInteractions(shendaClient, promotionClient);
        verify(taskRepository).saveReturnAndComplete(
                eq("HKP-POS-GIFT-RESUME-001"), anyString(), any());
    }

    @Test
    void completedFullReturnShouldBeReusedAcrossReturnEntryPoints() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = shendaGiftOrderRecord("HKP-POS-GIFT-COMPLETE-001", true);
        when(orderRepository.findOrder("HKP-POS-GIFT-COMPLETE-001")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        when(orderRepository.findFullReturnResponse("HKP-POS-GIFT-COMPLETE-001")).thenReturn(Optional.of(Map.of(
                "returnId", "RET-COMPLETE-001",
                "isFull", "Y",
                "coupon", 1,
                "couponReturnStatus", "returned"
        )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        PosMobileApiService service = service(sessionRepository, orderRepository, mock(PosMemberClient.class),
                promotionClient, shendaClient, mock(ThirdPartyApiCallLogRepository.class));
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "HKP-POS-GIFT-COMPLETE-001");
        form.add("productInfo", "10701039786,1,1");

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response.get("returnId")).isEqualTo("RET-COMPLETE-001");
        verifyNoInteractions(shendaClient, promotionClient);
        verify(orderRepository, never()).saveReturn(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void duplicateNamespacedShendaRefundShouldResumeFromDurableTask() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        PosMobileOrderRecord originalOrder = shendaGiftOrderRecord("HKP_POS_RETAIL_260713_11", true);
        when(orderRepository.findOrder("HKP_POS_RETAIL_260713_12")).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001007", "retail"))
                .thenReturn(List.of(originalOrder));
        when(orderRepository.findOrder("HKP_POS_RETAIL_260713_11")).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("HKPPOSGIFT260713011"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        when(shendaClient.uploadBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "errCode", "1",
                "msg", "单号已存在，请勿重复上送"
        )));
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        String sourceReturnBillNo = "HKP_POS_RETAIL_260713_12";
        when(callLogRepository.findSuccessfulShendaBillPayload(sourceReturnBillNo))
                .thenReturn(Optional.empty());
        PosShendaRefundTaskRepository taskRepository =
                statefulShendaTaskRepository(PosShendaRefundStage.PENDING);
        PosMobileApiService service = service(sessionRepository, orderRepository, taskRepository,
                memberClient, promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("partyId", "MEMBER_CODE_TOKEN:abc");
        form.add("billNum", sourceReturnBillNo);
        form.add("productInfo", "10701039786,-1,159.00");
        form.add("productStoreId", "001007");
        form.add("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("shendaRefundBillUploaded")).isEqualTo(true);
        assertThat(response.get("shendaRefundBillNo")).isEqualTo(sourceReturnBillNo);
        assertThat(response.get("sourceReturnBillNo")).isEqualTo(sourceReturnBillNo);
        verify(promotionClient).refundReturnCoupons(any());
        verify(taskRepository).saveReturnAndComplete(eq("HKP_POS_RETAIL_260713_11"), anyString(), any());
    }

    @Test
    void confirmDiningOrderShouldConfirmCouponAndSaveWithoutShendaUpload() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("CYPOS-DINING-1")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any()))
                .thenReturn(ApiResponse.ok(diningCouponQuote()));
        when(promotionClient.lock(any()))
                .thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-DINING-1")));
        when(promotionClient.confirm(any()))
                .thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        ShendaMobileApiClient shendaMobileApiClient = mock(ShendaMobileApiClient.class);
        when(shendaMobileApiClient.uploadBill(any()))
                .thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient, shendaMobileApiClient);
        MultiValueMap<String, String> form = orderForm("675M9FKD");
        form.add("billNum", "CYPOS-DINING-1");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("_EVENT_MESSAGE_")).isEqualTo("下单成功");
        assertThat(response).doesNotContainKey("shendaBillUploaded");
        assertThat(response).doesNotContainKeys(
                "shendaGiftCouponNo",
                "shendaBillPayload",
                "shendaGiftRefundTask"
        );
        ArgumentCaptor<PosMobileOrderRecord> savedOrderCaptor =
                ArgumentCaptor.forClass(PosMobileOrderRecord.class);
        verify(orderRepository).saveOrder(savedOrderCaptor.capture());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> savedProductList =
                (List<Map<String, Object>>) savedOrderCaptor.getValue().quoteResponse().get("productList");
        assertThat(savedProductList).singleElement().satisfies(item ->
                assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("50.00"));
        Map<String, Object> persistedResponse = savedOrderCaptor.getValue().confirmResponse();
        assertThat(persistedResponse).doesNotContainKeys("shendaBillUploaded", "shendaBillPayload", "shendaGiftCouponNo");
        verifyNoInteractions(shendaMobileApiClient);
        verify(promotionClient).confirm(any());
        verify(posOrderSyncPublisher).publishSale(any());
    }

    @Test
    void confirmOrderShouldUploadZeroValueGiftCouponWithProductOriginalPriceToShenda() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_1")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(zeroValueGiftCouponQuote()));
        when(promotionClient.lock(any()))
                .thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-GIFT-ZERO-1")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        ShendaMobileApiClient shendaMobileApiClient = mock(ShendaMobileApiClient.class);
        when(shendaMobileApiClient.uploadBill(any()))
                .thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient, shendaMobileApiClient);
        MultiValueMap<String, String> form = orderForm("6260704000001973");
        form.set("productInfo", "10701049157,1,79.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");
        form.add("billNum", "WXS_DN0001_20260713102823_1");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("_EVENT_MESSAGE_")).isEqualTo("下单成功");
        ArgumentCaptor<ShendaBillUploadRequest> requestCaptor =
                ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(shendaMobileApiClient).uploadBill(requestCaptor.capture());
        ShendaBillUploadRequest request = requestCaptor.getValue();
        assertThat(request.billNo()).isEqualTo("WXS_DN0001_20260713102823_1");
        assertThat(request.locationCode()).isEqualTo("001007");
        assertThat(request.goodsInfo()).singleElement().satisfies(goods -> {
            assertThat(goods.get("goodscode")).isEqualTo("10701049157");
            assertThat(goods.get("GoodsCount")).isEqualTo(1);
            assertThat(goods.get("sellprice")).isEqualTo("79.00");
            assertThat(goods.get("PaySum")).isEqualTo("79.00");
        });
        assertThat(request.payInfo()).singleElement().satisfies(pay ->
                assertThat(pay.get("PaySum")).isEqualTo("79.00"));
        ArgumentCaptor<PosSaleConfirmedMessage> saleCaptor = ArgumentCaptor.forClass(PosSaleConfirmedMessage.class);
        verify(posOrderSyncPublisher).publishSale(saleCaptor.capture());
        assertThat(saleCaptor.getValue().payableAmountCent()).isEqualTo(0L);
        assertThat(saleCaptor.getValue().items()).singleElement().satisfies(item -> {
            assertThat(item.itemId()).isEqualTo("10701049157");
            assertThat(item.unitPriceCent()).isEqualTo(7900L);
            // itemAmount=0 时同步仍带原价，避免 park_order_item 被跳过导致管理端无商品
            assertThat(item.amountCent()).isEqualTo(7900L);
            assertThat(item.quantity()).isEqualTo(1);
        });
    }

    @Test
    void confirmDiningOrderShouldKeepPosPriceWithoutShendaUpload() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("CYPOS-DINING-CATALOG-1")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(diningCouponQuote()));
        when(promotionClient.lock(any())).thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-DINING-CATALOG-1")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        ShendaMobileApiClient shendaMobileApiClient = mock(ShendaMobileApiClient.class);
        when(shendaMobileApiClient.uploadBill(any()))
                .thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        PosGoodsCatalogRepository catalogRepository = mock(PosGoodsCatalogRepository.class);
        when(catalogRepository.findSellPriceCent("20100066527")).thenReturn(39000L);
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient, shendaMobileApiClient, catalogRepository);
        MultiValueMap<String, String> form = orderForm("675M9FKD");
        form.set("productInfo", "20100066527,1,1.00");
        form.add("billNum", "CYPOS-DINING-CATALOG-1");

        service.confirmOrder(form);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> quoteCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).quote(quoteCaptor.capture());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> quoteItems = (List<Map<String, Object>>) quoteCaptor.getValue().get("items");
        assertThat(quoteItems.getFirst()).containsEntry("unitPriceCent", 100L);
        verifyNoInteractions(shendaMobileApiClient);
        verify(orderRepository).saveOrder(any());
        verify(promotionClient).confirm(any());
    }

    @Test
    void confirmRetailOrderShouldKeepCatalogPricing() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("CYPOS-DINING-CATALOG-1")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(diningCouponQuote()));
        when(promotionClient.lock(any())).thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-DINING-CATALOG-1")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        ShendaMobileApiClient shendaMobileApiClient = mock(ShendaMobileApiClient.class);
        when(shendaMobileApiClient.uploadBill(any()))
                .thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        PosGoodsCatalogRepository catalogRepository = mock(PosGoodsCatalogRepository.class);
        when(catalogRepository.findSellPriceCent("20100066527")).thenReturn(39000L);
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient, shendaMobileApiClient, catalogRepository);
        MultiValueMap<String, String> form = orderForm("675M9FKD");
        form.set("productInfo", "20100066527,1,1.00");
        form.set("storeType", "retail");
        form.add("billNum", "CYPOS-DINING-CATALOG-1");

        service.confirmOrder(form);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> quoteCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).quote(quoteCaptor.capture());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> quoteItems = (List<Map<String, Object>>) quoteCaptor.getValue().get("items");
        assertThat(quoteItems.getFirst()).containsEntry("unitPriceCent", 39000L);
        verify(shendaMobileApiClient).uploadBill(any());
        verify(orderRepository).saveOrder(any());
        verify(promotionClient).confirm(any());
    }

    @Test
    void confirmDiningOrderShouldSkipShendaEvenWithLocationMapping() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("CYPOS-DINING-CASTLE-1")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(diningCouponQuote()));
        when(promotionClient.lock(any())).thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-DINING-CASTLE-1")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        ShendaMobileApiClient shendaMobileApiClient = mock(ShendaMobileApiClient.class);
        when(shendaMobileApiClient.uploadBill(any()))
                .thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        PosGoodsCatalogRepository catalogRepository = mock(PosGoodsCatalogRepository.class);
        when(catalogRepository.findSellPriceCent("20100073929")).thenReturn(39000L);
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient, shendaMobileApiClient, catalogRepository);
        MultiValueMap<String, String> form = orderForm("675M9FKD");
        form.set("productInfo", "20100073929,1,1.00");
        form.set("productStoreId", "001003");
        form.add("billNum", "CYPOS-DINING-CASTLE-1");

        service.confirmOrder(form);

        verifyNoInteractions(shendaMobileApiClient);
        verify(orderRepository).saveOrder(any());
        verify(promotionClient).confirm(any());
    }

    @Test
    void confirmOrderShouldUsePromotionSnapshotForEachShendaFailureCompensation() {

        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_1")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(zeroValueGiftCouponQuote()));
        when(promotionClient.lock(any())).thenReturn(
                ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-GIFT-ATTEMPT-1")),
                ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-GIFT-ATTEMPT-2"))
        );
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("6260704000001973")
        )));
        ShendaMobileApiClient shendaMobileApiClient = mock(ShendaMobileApiClient.class);
        when(shendaMobileApiClient.uploadBill(any()))
                .thenThrow(new IllegalStateException("connection refused"));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                memberClient, promotionClient, shendaMobileApiClient);
        MultiValueMap<String, String> form = orderForm("6260704000001973");
        form.set("productInfo", "10701049157,1,79.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");
        form.add("billNum", "WXS_DN0001_20260713102823_1");

        assertThatThrownBy(() -> service.confirmOrder(form))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("connection refused");
        assertThatThrownBy(() -> service.confirmOrder(form))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("connection refused");

        ArgumentCaptor<Map<String, Object>> refundCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient, org.mockito.Mockito.times(2)).refundReturnCoupons(refundCaptor.capture());
        assertThat(refundCaptor.getAllValues())
                .extracting(request -> request.get("idempotencyKey"))
                .containsExactly(
                        "wxs_dn0001_20260713102823_1-promo-gift-attempt-1-shenda-failed",
                        "wxs_dn0001_20260713102823_1-promo-gift-attempt-2-shenda-failed"
                );
    }

    @Test
    void confirmOrderShouldFallbackShendaSaleBillNoWhenPosBillNoWasOccupied() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_13")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 1000000L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(zeroValueGiftCouponQuote()));
        when(promotionClient.lock(any()))
                .thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-GIFT-ZERO-13")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        ShendaMobileApiClient shendaMobileApiClient = mock(ShendaMobileApiClient.class);
        when(shendaMobileApiClient.uploadBill(any()))
                .thenReturn(new ShendaMobileApiResponse(Map.of(
                        "errCode", "1",
                        "msg", "单号：WXS_DN0001_20260713102823_13 已存在,请勿重复上送"
                )))
                .thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        when(callLogRepository.findSuccessfulShendaBillPayload("WXS_DN0001_20260713102823_13"))
                .thenReturn(Optional.empty());
        PosMobileApiService service = service(sessionRepository, orderRepository, statefulShendaTaskRepository(
                PosShendaRefundStage.PENDING), memberClient, promotionClient, shendaMobileApiClient, callLogRepository);
        MultiValueMap<String, String> form = orderForm("6260704000001973");
        form.set("productInfo", "10701049157,1,79.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");
        form.add("billNum", "WXS_DN0001_20260713102823_13");
        form.add("cardCoin", "10000.00");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("_EVENT_MESSAGE_")).isEqualTo("下单成功");
        verify(memberClient, never()).debitPosKcoin(any(CrmPosKcoinTransactionRequest.class));
        ArgumentCaptor<ShendaBillUploadRequest> requestCaptor =
                ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(shendaMobileApiClient, org.mockito.Mockito.times(2)).uploadBill(requestCaptor.capture());
        assertThat(requestCaptor.getAllValues().get(0).billNo()).isEqualTo("WXS_DN0001_20260713102823_13");
        String fallbackBillNo = "POSP"
                + PosMobileHash.sha256("WXS_DN0001_20260713102823_13").substring(0, 28).toUpperCase(Locale.ROOT);
        ShendaBillUploadRequest fallbackRequest = requestCaptor.getAllValues().get(1);
        assertThat(fallbackRequest.billNo()).isEqualTo(fallbackBillNo);
        assertThat(fallbackRequest.goodsInfo()).singleElement().satisfies(goods -> {
            assertThat(goods.get("goodscode")).isEqualTo("10701049157");
            assertThat(goods.get("GoodsCount")).isEqualTo(1);
            assertThat(goods.get("sellprice")).isEqualTo("79.00");
            assertThat(goods.get("PaySum")).isEqualTo("79.00");
        });
        ArgumentCaptor<PosMobileOrderRecord> savedOrderCaptor =
                ArgumentCaptor.forClass(PosMobileOrderRecord.class);
        verify(orderRepository).saveOrder(savedOrderCaptor.capture());
        @SuppressWarnings("unchecked")
        Map<String, Object> savedPayload =
                (Map<String, Object>) savedOrderCaptor.getValue().confirmResponse().get("shendaBillPayload");
        assertThat(savedPayload.get("billNo")).isEqualTo(fallbackBillNo);
    }

    @Test
    void legacyGiftReturnShouldUseFallbackShendaSaleBillNoForRefund() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        String originalOrderNo = "WXS_DN0001_20260713102823_13";
        String fallbackBillNo = "POSP"
                + PosMobileHash.sha256(originalOrderNo).substring(0, 28).toUpperCase(Locale.ROOT);
        PosMobileOrderRecord originalOrder = shendaGiftOrderRecord(originalOrderNo, true, fallbackBillNo);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("WXS_DN0001_20260713102823_14")).thenReturn(Optional.empty());
        when(orderRepository.findRecentUnreturnedOrders("openid-1", "001007", "retail"))
                .thenReturn(List.of(originalOrder));
        when(orderRepository.findOrder(originalOrderNo)).thenReturn(Optional.of(originalOrder));
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("HKPPOSGIFT260713011"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        ShendaMobileApiClient shendaClient = mock(ShendaMobileApiClient.class);
        when(shendaClient.uploadBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        String sourceReturnBillNo = "WXS_DN0001_20260713102823_14";
        when(callLogRepository.findSuccessfulShendaBillPayload(sourceReturnBillNo))
                .thenReturn(Optional.empty());
        PosShendaRefundTaskRepository taskRepository =
                statefulShendaTaskRepository(PosShendaRefundStage.PENDING);
        PosMobileApiService service = service(sessionRepository, orderRepository, taskRepository,
                memberClient, promotionClient, shendaClient, callLogRepository);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("partyId", "MEMBER_CODE_TOKEN:abc");
        form.add("billNum", sourceReturnBillNo);
        form.add("productInfo", "10701039786,-1,159.00");
        form.add("productStoreId", "001007");
        form.add("storeType", "retail");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("shendaRefundBillUploaded")).isEqualTo(true);
        assertThat(response.get("shendaRefundBillNo")).isEqualTo(sourceReturnBillNo);
        assertThat(response.get("sourceReturnBillNo")).isEqualTo(sourceReturnBillNo);
        ArgumentCaptor<ShendaBillUploadRequest> shendaCaptor =
                ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(shendaClient).uploadBill(shendaCaptor.capture());
        ShendaBillUploadRequest refundBill = shendaCaptor.getValue();
        assertThat(refundBill.billNo()).isEqualTo(sourceReturnBillNo);
        assertThat(refundBill.goodsInfo()).singleElement().satisfies(goods -> {
            assertThat(goods.get("goodscode")).isEqualTo("10701039786");
            assertThat(goods.get("GoodsCount")).isEqualTo(-1);
            assertThat(goods.get("sellprice")).isEqualTo("159.00");
            assertThat(goods.get("PaySum")).isEqualTo("-159.00");
        });
        ArgumentCaptor<Map<String, Object>> refundCaptor = ArgumentCaptor.forClass(Map.class);
        verify(promotionClient).refundReturnCoupons(refundCaptor.capture());
        assertThat(refundCaptor.getValue())
                .containsEntry("couponNos", List.of("HKPPOSGIFT260713011"))
                .containsEntry("refundType", "FULL");
        verify(taskRepository).saveReturnAndComplete(eq(originalOrderNo), anyString(), any());
    }

    @Test
    void tryCalcOrderShouldFullyRedeemPosZeroValueGiftCoupon() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(zeroValueGiftCouponQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("6260704000001973");
        form.set("productInfo", "10701049157,1,79.00");
        form.set("productStoreId", "001007");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("productAmount")).isEqualByComparingTo("79.00");
        assertThat((BigDecimal) response.get("favorable")).isEqualByComparingTo("0.00");
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("0.00");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat((BigDecimal) item.get("price")).isEqualByComparingTo("79.00");
            // 旧 POS 付款页按 itemAmount 收款；GIFT 全额兑换必须为 0，不能加回券前基数。
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("0.00");
        });
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectedCoupons =
                (List<Map<String, Object>>) response.get("productPromoCode");
        assertThat(selectedCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(4);
            assertThat((BigDecimal) coupon.get("amount")).isEqualByComparingTo("77.42");
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("77.42");
            assertThat(coupon).doesNotContainKey("price");
        });
    }

    @Test
    void tryCalcOrderShouldKeepPhotoGiftItemAmountZeroForRetailPosCheckout() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(whitelistedPhotoGiftCouponQuote()));
        PosGoodsCatalogRepository catalogRepository = mock(PosGoodsCatalogRepository.class);
        when(catalogRepository.findSellPriceCent("11406073736")).thenReturn(29800L);
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient, mock(ShendaMobileApiClient.class), catalogRepository);
        MultiValueMap<String, String> form = orderForm("6260901756804598");
        form.set("productInfo", "11406073736,1,298.00");
        form.set("productStoreId", "001028");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        // 旅拍兑换券不在回原价白名单：零售 POS 付款页按 itemAmount 收现金，行金额必须为 0 才能 0 元兑换
        //（2026-09-05 生产：回填 298 后 POS 显示应收 298，无法结账）。
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("0.00");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat(item.get("productId")).isEqualTo("11406073736");
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("0.00");
        });
    }

    @Test
    void tryCalcOrderShouldKeepPhotoGiftReturnItemAmountZeroForRetailPosRefund() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(whitelistedPhotoGiftCouponQuote()));
        PosGoodsCatalogRepository catalogRepository = mock(PosGoodsCatalogRepository.class);
        when(catalogRepository.findSellPriceCent("11406073736")).thenReturn(29800L);
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient, mock(ShendaMobileApiClient.class), catalogRepository);
        MultiValueMap<String, String> form = orderForm("6260901756804598");
        form.set("productInfo", "11406073736,-1,298.00");
        form.set("productStoreId", "001028");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        // 零售 POS 退款页同样按 itemAmount 退现金：旅拍兑换退货应退现金 0，行金额不得回原价。
        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("0.00");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> productList = (List<Map<String, Object>>) response.get("productList");
        assertThat(productList).singleElement().satisfies(item -> {
            assertThat(item.get("productId")).isEqualTo("11406073736");
            assertThat((BigDecimal) item.get("itemAmount")).isEqualByComparingTo("0.00");
        });
    }

    @Test
    void tryCalcOrderShouldExposeZeroValueGiftOriginalPriceForPosSelection() {


        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L, "availableActivityCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(zeroValueGiftCouponAvailableQuote()));
        PosMobileApiService service = service(sessionRepository, mock(PosMobileOrderRepository.class),
                memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("productInfo", "10816033345,1,10.00");
        form.set("productStoreId", "001019");
        form.set("storeType", "retail");

        Map<String, Object> response = service.tryCalcOrder(form);

        assertThat((BigDecimal) response.get("amount")).isEqualByComparingTo("9.80");
        assertThat((List<?>) response.get("productPromoCode")).isEmpty();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> availableCoupons =
                (List<Map<String, Object>>) response.get("productPromoCodeList");
        assertThat(availableCoupons).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("promoCodeType")).isEqualTo(4);
            // 选券窗“价值金额”读 value；0 元 GIFT 回落兑换商品原价 10.00。
            assertThat((BigDecimal) coupon.get("value")).isEqualByComparingTo("10.00");
            assertThat(coupon).doesNotContainKeys("amount", "price");
        });
    }

    @Test
    void confirmOrderShouldDebitSelectedKcoinAmountInCent() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("HKPPOSKCO260712120000001")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 10000L)));
        when(memberClient.debitPosKcoin(any(CrmPosKcoinTransactionRequest.class)))
                .thenReturn(ApiResponse.ok(new CrmPosKcoinTransactionView(
                        "POSPAY_HKPPOSKCO260712120000001_QUOTE-1",
                        "HKPPOSKCO260712120000001",
                        "DEBIT",
                        1500L,
                        10000L,
                        8500L,
                        false
                )));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(quote()));
        when(promotionClient.lock(any()))
                .thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-KCOIN-1")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("storeType", "retail");
        form.set("productStoreId", "001007");
        form.add("cardCoin", "15.00");
        form.add("billNum", "HKPPOSKCO260712120000001");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat((BigDecimal) response.get("cardCoin")).isEqualByComparingTo("15.00");
        assertThat((BigDecimal) response.get("kcoinBalanceAfter")).isEqualByComparingTo("85.00");
        ArgumentCaptor<CrmPosKcoinTransactionRequest> requestCaptor =
                ArgumentCaptor.forClass(CrmPosKcoinTransactionRequest.class);
        verify(memberClient).debitPosKcoin(requestCaptor.capture());
        assertThat(requestCaptor.getValue().amountCent()).isEqualTo(1500L);
        assertThat(requestCaptor.getValue().orderNo()).isEqualTo("HKPPOSKCO260712120000001");
    }

    @Test
    void confirmOrderPublishesPosSaleConfirmedEvent() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findOrder("HKPPOSYNC26071700000001")).thenReturn(Optional.empty());
        PosMemberClient memberClient = mock(PosMemberClient.class);
        when(memberClient.resolveMemberCode(any(CrmMemberCodeResolveRequest.class)))
                .thenReturn(ApiResponse.ok(member()));
        when(memberClient.kcoinBalance(any()))
                .thenReturn(ApiResponse.ok(Map.of("availableCardCoinCent", 0L)));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(quote()));
        when(promotionClient.lock(any()))
                .thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-SYNC-1")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "USED")));
        PosMobileApiService service = service(sessionRepository, orderRepository, memberClient, promotionClient);
        MultiValueMap<String, String> form = orderForm("");
        form.set("storeType", "retail");
        form.set("productStoreId", "001007");
        form.add("billNum", "HKPPOSYNC26071700000001");

        Map<String, Object> response = service.confirmOrder(form);

        assertThat(response.get("_EVENT_MESSAGE_")).isEqualTo("下单成功");
        ArgumentCaptor<PosSaleConfirmedMessage> messageCaptor = ArgumentCaptor.forClass(PosSaleConfirmedMessage.class);
        verify(posOrderSyncPublisher).publishSale(messageCaptor.capture());
        PosSaleConfirmedMessage message = messageCaptor.getValue();
        assertThat(message.orderNo()).isEqualTo("HKPPOSYNC26071700000001");
        assertThat(message.memberNo()).isEqualTo("MBR_1");
        assertThat(message.externalUserId()).isEqualTo("openid-1");
        assertThat(message.memberLevel()).isEqualTo("L2");
        assertThat(message.sceneType()).isEqualTo("MALL");
        assertThat(message.storeId()).isEqualTo("001007");
        assertThat(message.storeType()).isEqualTo("retail");
        assertThat(message.paymentChannel()).isEqualTo("POS");
        assertThat(message.originalAmountCent()).isEqualTo(10000L);
        assertThat(message.discountAmountCent()).isEqualTo(6000L);
        assertThat(message.payableAmountCent()).isEqualTo(4000L);
        assertThat(message.cashAmountCent()).isEqualTo(4000L);
        assertThat(message.quoteSnapshotNo()).isEqualTo("QUOTE-1");
        assertThat(message.promotionSnapshotNo()).isEqualTo("PROMO-SYNC-1");
        assertThat(message.items()).singleElement().satisfies(item -> {
            assertThat(item.itemId()).isEqualTo("20100066527");
            assertThat(item.itemType()).isEqualTo("SKU");
            assertThat(item.itemName()).isEqualTo("冰激凌2支组合套餐");
            assertThat(item.quantity()).isEqualTo(2);
            assertThat(item.unitPriceCent()).isEqualTo(5000L);
            assertThat(item.amountCent()).isEqualTo(4000L);
        });
    }

    @Test
    void confirmReturnGoodsPublishesPosReturnConfirmedEvent() {
        PosMobileApiSessionRepository sessionRepository = mock(PosMobileApiSessionRepository.class);
        when(sessionRepository.touchIfValid(anyString())).thenReturn(true);
        PosMobileOrderRepository orderRepository = mock(PosMobileOrderRepository.class);
        when(orderRepository.findReturnResponse(anyString())).thenReturn(Optional.empty());
        when(orderRepository.findOrder("CYPOS-1")).thenReturn(Optional.of(orderRecord()));
        PosPromotionClient promotionClient = mock(PosPromotionClient.class);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("675M9FKD"),
                "pendingReviewCount", 0,
                "notReturnedCount", 0
        )));
        PosMobileApiService service = service(sessionRepository, orderRepository,
                mock(PosMemberClient.class), promotionClient);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("orderId", "CYPOS-1");
        form.add("productInfo", "20300015905,1,1");

        Map<String, Object> response = service.confirmReturnGoods(form);

        assertThat(response.get("_EVENT_MESSAGE_")).isEqualTo("退货成功！");
        ArgumentCaptor<PosReturnConfirmedMessage> messageCaptor =
                ArgumentCaptor.forClass(PosReturnConfirmedMessage.class);
        verify(posOrderSyncPublisher).publishReturn(messageCaptor.capture());
        PosReturnConfirmedMessage message = messageCaptor.getValue();
        assertThat(message.orderNo()).isEqualTo("CYPOS-1");
        assertThat(message.returnId()).startsWith("RET");
        assertThat(message.isFull()).isEqualTo("Y");
        assertThat(message.refundAmountCent()).isEqualTo(1440L);
        assertThat(message.refundList()).singleElement().satisfies(item -> {
            assertThat(item.productId()).isEqualTo("20300015905");
            assertThat(item.quantity()).isEqualTo(1);
            assertThat(item.amountCent()).isEqualTo(1440L);
        });
        // 返券券号随消息下发，order-service 消费后回滚套餐券子项状态。
        assertThat(message.returnedCouponNos()).containsExactly("675M9FKD");
    }

    private PosMobileApiService service(PosMobileApiSessionRepository sessionRepository,
                                        PosMobileOrderRepository orderRepository,
                                        PosMemberClient memberClient,
                                        PosPromotionClient promotionClient) {
        return service(sessionRepository, orderRepository, memberClient, promotionClient, mock(ShendaMobileApiClient.class));
    }

    private PosMobileApiService service(PosMobileApiSessionRepository sessionRepository,
                                        PosMobileOrderRepository orderRepository,
                                        PosMemberClient memberClient,
                                        PosPromotionClient promotionClient,
                                        ShendaMobileApiClient shendaMobileApiClient) {
        return service(sessionRepository, orderRepository, memberClient, promotionClient,
                shendaMobileApiClient, mock(ThirdPartyApiCallLogRepository.class));
    }

    private PosMobileApiService service(PosMobileApiSessionRepository sessionRepository,
                                        PosMobileOrderRepository orderRepository,
                                        PosMemberClient memberClient,
                                        PosPromotionClient promotionClient,
                                        ShendaMobileApiClient shendaMobileApiClient,
                                        ThirdPartyApiCallLogRepository callLogRepository) {
        return service(
                sessionRepository,
                orderRepository,
                statefulShendaTaskRepository(PosShendaRefundStage.PENDING),
                memberClient,
                promotionClient,
                shendaMobileApiClient,
                callLogRepository,
                mock(PosGoodsCatalogRepository.class)
        );
    }

    private PosMobileApiService service(PosMobileApiSessionRepository sessionRepository,
                                        PosMobileOrderRepository orderRepository,
                                        PosMemberClient memberClient,
                                        PosPromotionClient promotionClient,
                                        ShendaMobileApiClient shendaMobileApiClient,
                                        PosGoodsCatalogRepository goodsCatalogRepository) {
        return service(
                sessionRepository,
                orderRepository,
                statefulShendaTaskRepository(PosShendaRefundStage.PENDING),
                memberClient,
                promotionClient,
                shendaMobileApiClient,
                mock(ThirdPartyApiCallLogRepository.class),
                goodsCatalogRepository
        );
    }

    private PosMobileApiService service(PosMobileApiSessionRepository sessionRepository,
                                        PosMobileOrderRepository orderRepository,
                                        PosShendaRefundTaskRepository shendaRefundTaskRepository,
                                        PosMemberClient memberClient,
                                        PosPromotionClient promotionClient,
                                        ShendaMobileApiClient shendaMobileApiClient,
                                        ThirdPartyApiCallLogRepository callLogRepository) {
        return service(
                sessionRepository,
                orderRepository,
                shendaRefundTaskRepository,
                memberClient,
                promotionClient,
                shendaMobileApiClient,
                callLogRepository,
                mock(PosGoodsCatalogRepository.class)
        );
    }

    private PosMobileApiService service(PosMobileApiSessionRepository sessionRepository,
                                        PosMobileOrderRepository orderRepository,
                                        PosShendaRefundTaskRepository shendaRefundTaskRepository,
                                        PosMemberClient memberClient,
                                        PosPromotionClient promotionClient,
                                        ShendaMobileApiClient shendaMobileApiClient,
                                        ThirdPartyApiCallLogRepository callLogRepository,
                                        PosGoodsCatalogRepository goodsCatalogRepository) {
        PosMobileApiProperties properties = new PosMobileApiProperties();
        properties.setEnabled(true);
        properties.setUsername("system");
        properties.setPasswordSha256(PosMobileHash.sha256("choicelean"));
        properties.setShendaStorageCode("001041");
        return new PosMobileApiService(
                properties,
                sessionRepository,
                orderRepository,
                shendaRefundTaskRepository,
                memberClient,
                promotionClient,
                shendaMobileApiClient,
                callLogRepository,
                new PosMobileRequestMapper(),
                new PosMemberClientExceptionTranslator(JsonMapper.builder().findAndAddModules().build()),
                posOrderSyncPublisher,
                goodsCatalogRepository
        );
    }

    private PosShendaRefundTaskRepository statefulShendaTaskRepository(PosShendaRefundStage initialStage) {
        PosShendaRefundTaskRepository repository = mock(PosShendaRefundTaskRepository.class);
        AtomicReference<PosShendaRefundTask> state = new AtomicReference<>();
        when(repository.prepare(any())).thenAnswer(invocation -> {
            PosShendaRefundTask.Draft draft = invocation.getArgument(0);
            PosShendaRefundTask current = state.get();
            if (current == null) {
                current = taskFromDraft(draft, initialStage, null, null);
                state.set(current);
                return new PosShendaRefundTask.PrepareResult(current, true);
            }
            return new PosShendaRefundTask.PrepareResult(current, false);
        });
        when(repository.claimByOrderId(anyString(), anyString(), any())).thenAnswer(invocation -> {
            PosShendaRefundTask current = state.get();
            if (current == null || current.taskStatus() != PosShendaRefundTaskStatus.READY) {
                return Optional.empty();
            }
            PosShendaRefundTask claimed = copyTask(
                    current,
                    current.stage(),
                    PosShendaRefundTaskStatus.READY,
                    invocation.getArgument(1),
                    UUID.randomUUID().toString()
            );
            state.set(claimed);
            return Optional.of(claimed);
        });
        when(repository.renewLease(anyString(), anyString(), any())).thenAnswer(invocation ->
                Optional.ofNullable(state.get()));
        when(repository.advanceStage(anyString(), anyString(), any())).thenAnswer(invocation -> {
            PosShendaRefundTask current = state.get();
            PosShendaRefundTask advanced = copyTask(
                    current,
                    invocation.getArgument(2),
                    PosShendaRefundTaskStatus.READY,
                    current.leaseOwner(),
                    current.leaseToken()
            );
            state.set(advanced);
            return Optional.of(advanced);
        });
        when(repository.recordFailureAndRelease(anyString(), anyString(), any(), any(), any(), any()))
                .thenAnswer(invocation -> Optional.ofNullable(state.get()));
        when(repository.saveReturnAndComplete(anyString(), anyString(), any())).thenAnswer(invocation -> {
            PosShendaRefundTask current = state.get();
            PosShendaRefundTask completed = copyTask(
                    current,
                    PosShendaRefundStage.COMPLETED,
                    PosShendaRefundTaskStatus.COMPLETED,
                    null,
                    null
            );
            state.set(completed);
            return completed;
        });
        when(repository.claimDue(anyString(), any(Integer.class), any())).thenReturn(List.of());
        return repository;
    }

    private PosShendaRefundTask taskFromDraft(PosShendaRefundTask.Draft draft,
                                               PosShendaRefundStage stage,
                                               String leaseOwner,
                                               String leaseToken) {
        OffsetDateTime now = OffsetDateTime.now();
        return new PosShendaRefundTask(
                draft.orderId(),
                draft.originalBillNo(),
                draft.refundBillNo(),
                draft.canonicalRequestHash(),
                draft.returnId(),
                draft.payloadHash(),
                draft.contextPayload(),
                draft.requestPayload(),
                stage,
                PosShendaRefundTaskStatus.READY,
                0,
                draft.maxRetryCount(),
                now,
                leaseOwner,
                leaseToken,
                leaseToken == null ? null : now.plusMinutes(2),
                null,
                null,
                0,
                null,
                null,
                null,
                now,
                now,
                null,
                0L
        );
    }

    private PosShendaRefundTask copyTask(PosShendaRefundTask source,
                                         PosShendaRefundStage stage,
                                         PosShendaRefundTaskStatus status,
                                         String leaseOwner,
                                         String leaseToken) {
        OffsetDateTime now = OffsetDateTime.now();
        return new PosShendaRefundTask(
                source.orderId(),
                source.originalBillNo(),
                source.refundBillNo(),
                source.canonicalRequestHash(),
                source.returnId(),
                source.payloadHash(),
                source.contextPayload(),
                source.requestPayload(),
                stage,
                status,
                source.retryCount(),
                source.maxRetryCount(),
                source.nextRetryAt(),
                leaseOwner,
                leaseToken,
                leaseToken == null ? null : now.plusMinutes(2),
                source.lastErrorCode(),
                source.lastErrorMessage(),
                source.manualRetryCount(),
                source.lastReopenedBy(),
                source.lastReopenedReason(),
                source.lastReopenedAt(),
                source.createdAt(),
                now,
                status == PosShendaRefundTaskStatus.COMPLETED ? now : null,
                source.version() + 1
        );
    }

    private MultiValueMap<String, String> orderForm(String couponNo) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("externalLoginKey", "EL-token");
        form.add("partyId", "MEMBER_CODE_TOKEN:abc");
        form.add("productInfo", "20100066527,2,50.00,1@@");
        form.add("productStoreId", "001");
        form.add("storeType", "dinRoom");
        form.add("productPromoCodeId", couponNo);
        return form;
    }

    private CrmMemberCodeResolveView member() {
        return new CrmMemberCodeResolveView(
                "MBR_1",
                "WECHAT",
                "wx-app",
                "openid-1",
                "黄强",
                "17712342750",
                "411000199001012639",
                "L2",
                "高级会员"
        );
    }

    private Map<String, Object> quote() {
        return Map.of(
                "quoteSnapshotNo", "QUOTE-1",
                "originalAmountCent", 10000L,
                "discountAmountCent", 6000L,
                "payableAmountCent", 4000L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemName", "冰激凌2支组合套餐",
                        "originalAmountCent", 10000L,
                        "discountAmountCent", 6000L,
                        "payableAmountCent", 4000L
                )),
                "availableCoupons", List.of(Map.of(
                        "couponNo", "675M9FKD",
                        "templateNo", "10580",
                        "couponName", "冰激凌促销",
                        "couponType", "AMOUNT",
                        "discountAmountCent", 5000L,
                        "available", true,
                        "selected", true
                )),
                "appliedDiscounts", List.of(
                        Map.of(
                                "discountCode", "ACT_MEMBER_L2_90",
                                "discountName", "高级会员9折",
                                "discountAmountCent", 1000L
                        ),
                        Map.of(
                                "discountCode", "675M9FKD",
                                "discountName", "冰激凌促销",
                                "discountAmountCent", 5000L,
                                "couponNo", "675M9FKD"
                        )
                )
        );
    }

    private Map<String, Object> retailMemberQuote() {
        return Map.of(
                "quoteSnapshotNo", "HKP-POS-RETURN-QUOTE-1",
                "originalAmountCent", 7900L,
                "discountAmountCent", 158L,
                "payableAmountCent", 7742L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemName", "会员零售商品",
                        "originalAmountCent", 7900L,
                        "discountAmountCent", 158L,
                        "payableAmountCent", 7742L
                )),
                "availableCoupons", List.of(),
                "appliedDiscounts", List.of(Map.of(
                        "discountCode", "ACT_MALL_MEMBER_L1_98",
                        "discountName", "初级会员购物9.8折",
                        "discountAmountCent", 158L
                ))
        );
    }

    private Map<String, Object> retailSelectedCouponQuote() {
        return Map.of(
                "quoteSnapshotNo", "HKP-POS-PAYMENT-QUOTE-1",
                "originalAmountCent", 15900L,
                "discountAmountCent", 818L,
                "payableAmountCent", 15082L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemId", "10701039786",
                        "itemName", "KT城堡酒店公主系列20CM公仔",
                        "originalAmountCent", 15900L,
                        "discountAmountCent", 818L,
                        "payableAmountCent", 15082L
                )),
                "availableCoupons", List.of(Map.ofEntries(
                        Map.entry("couponNo", "6260709277451686"),
                        Map.entry("templateNo", "5260622050000269"),
                        Map.entry("couponName", "满¥150减¥5商品抵扣券"),
                        Map.entry("couponType", "AMOUNT"),
                        Map.entry("discountAmountCent", 500L),
                        Map.entry("available", true),
                        Map.entry("selected", true)
                )),
                "appliedDiscounts", List.of(
                        Map.of(
                                "discountCode", "ACT_MALL_MEMBER_L1_98",
                                "discountName", "初级会员购物9.8折",
                                "discountAmountCent", 318L
                        ),
                        Map.of(
                                "discountCode", "6260709277451686",
                                "discountName", "满¥150减¥5商品抵扣券",
                                "discountAmountCent", 500L,
                                "couponNo", "6260709277451686"
                        )
                )
        );
    }

    private Map<String, Object> retailAvailableCouponQuote() {
        return Map.of(
                "quoteSnapshotNo", "HKP-POS-AVAILABLE-COUPON-QUOTE-1",
                "originalAmountCent", 15900L,
                "discountAmountCent", 318L,
                "payableAmountCent", 15582L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemId", "10701039786",
                        "itemName", "KT城堡酒店公主系列20CM公仔",
                        "originalAmountCent", 15900L,
                        "discountAmountCent", 318L,
                        "payableAmountCent", 15582L
                )),
                "availableCoupons", List.of(Map.ofEntries(
                        Map.entry("couponNo", "6260709277451686"),
                        Map.entry("templateNo", "5260622050000269"),
                        Map.entry("couponName", "满¥150减¥5商品抵扣券"),
                        Map.entry("couponType", "AMOUNT"),
                        Map.entry("discountAmountCent", 500L),
                        Map.entry("available", true),
                        Map.entry("selected", false)
                )),
                "appliedDiscounts", List.of(Map.of(
                        "discountCode", "ACT_MALL_MEMBER_L1_98",
                        "discountName", "初级会员购物9.8折",
                        "discountAmountCent", 318L
                ))
        );
    }

    private Map<String, Object> cappedSelectedCouponQuote() {
        return Map.of(
                "quoteSnapshotNo", "HKP-POS-COUPON-CAP-1",
                "originalAmountCent", 4000L,
                "discountAmountCent", 4000L,
                "payableAmountCent", 0L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemId", "10701049157",
                        "itemName", "券额封顶测试商品",
                        "originalAmountCent", 4000L,
                        "discountAmountCent", 4000L,
                        "payableAmountCent", 0L
                )),
                "availableCoupons", List.of(Map.ofEntries(
                        Map.entry("couponNo", "HKPPOSCAP5000"),
                        Map.entry("templateNo", "HKP-POS-CAP-TPL-1"),
                        Map.entry("couponName", "满减50元券"),
                        Map.entry("couponType", "AMOUNT"),
                        Map.entry("discountAmountCent", 5000L),
                        Map.entry("available", true),
                        Map.entry("selected", true)
                )),
                "appliedDiscounts", List.of(Map.of(
                        "discountCode", "HKPPOSCAP5000",
                        "discountName", "满减50元券",
                        "discountAmountCent", 5000L,
                        "couponNo", "HKPPOSCAP5000"
                ))
        );
    }

    private Map<String, Object> diningCouponQuote() {
        return Map.of(
                "quoteSnapshotNo", "QUOTE-DINING-1",
                "originalAmountCent", 10000L,
                "discountAmountCent", 5000L,
                "payableAmountCent", 5000L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemName", "餐饮兑换商品",
                        "originalAmountCent", 10000L,
                        "discountAmountCent", 5000L,
                        "payableAmountCent", 5000L
                )),
                "availableCoupons", List.of(Map.of(
                        "couponNo", "675M9FKD",
                        "templateNo", "10580",
                        "couponName", "餐饮兑换券",
                        "sceneType", "DINING",
                        "couponType", "gift",
                        "targetScope", "ITEM",
                        "targetIds", List.of("20100066527"),
                        "discountAmountCent", 5000L,
                        "available", true,
                        "selected", true
                )),
                "appliedDiscounts", List.of(Map.of(
                        "discountCode", "10580",
                        "discountName", "餐饮兑换券",
                        "discountAmountCent", 5000L,
                        "couponNo", "675M9FKD"
                ))
        );
    }

    private Map<String, Object> diningMemberCouponQuote() {
        return Map.of(
                "quoteSnapshotNo", "HKP-POS-DINING-QUOTE-1",
                "originalAmountCent", 6800L,
                "discountAmountCent", 840L,
                "payableAmountCent", 5960L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemId", "20100053289",
                        "itemName", "牛排鳕鱼双拼饭",
                        "originalAmountCent", 6800L,
                        "discountAmountCent", 840L,
                        "payableAmountCent", 5960L
                )),
                "availableCoupons", List.of(Map.ofEntries(
                        Map.entry("couponNo", "HKPPOSDINING260714001"),
                        Map.entry("templateNo", "HKP-POS-DINING-TPL-1"),
                        Map.entry("couponName", "满60减5餐饮抵扣券"),
                        Map.entry("sceneType", "DINING"),
                        Map.entry("couponType", "AMOUNT"),
                        Map.entry("discountAmountCent", 500L),
                        Map.entry("available", true),
                        Map.entry("selected", true)
                )),
                "appliedDiscounts", List.of(
                        Map.of(
                                "discountCode", "ACT_DINING_MEMBER_L1_95",
                                "discountName", "初级会员餐饮9.5折",
                                "discountAmountCent", 340L
                        ),
                        Map.of(
                                "discountCode", "HKPPOSDINING260714001",
                                "discountName", "满60减5餐饮抵扣券",
                                "discountAmountCent", 500L,
                                "couponNo", "HKPPOSDINING260714001"
                        )
                )
        );
    }

    private Map<String, Object> whitelistedPhotoGiftCouponQuote() {
        return Map.of(
                "quoteSnapshotNo", "QUOTE-PHOTO-GIFT-1",
                "originalAmountCent", 29800L,
                "discountAmountCent", 29800L,
                "payableAmountCent", 0L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemId", "11406073736",
                        "itemName", "298元环球之旅亲子旅拍",
                        "originalAmountCent", 29800L,
                        "discountAmountCent", 29800L,
                        "payableAmountCent", 0L
                )),
                "availableCoupons", List.of(Map.of(
                        "couponNo", "6260901756804598",
                        "templateNo", "HKP-PKG-1088-PHOTO-FAMILY",
                        "couponName", "298元亲子旅拍兑换券",
                        "sceneType", "ALL",
                        "couponType", "GIFT",
                        "targetScope", "ORDER",
                        "targetIds", List.of(),
                        "discountAmountCent", 0L,
                        "available", true,
                        "selected", true
                )),
                "appliedDiscounts", List.of(
                        Map.of(
                                "discountCode", "6260901756804598",
                                "discountName", "298元亲子旅拍兑换券",
                                "discountAmountCent", 29800L,
                                "couponNo", "6260901756804598"
                        )
                )
        );
    }

    private Map<String, Object> zeroValueGiftCouponQuote() {


        return Map.of(
                "quoteSnapshotNo", "QUOTE-GIFT-ZERO-1",
                "originalAmountCent", 7900L,
                "discountAmountCent", 7900L,
                "payableAmountCent", 0L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemId", "10701049157",
                        "itemName", "零售兑换商品",
                        "originalAmountCent", 7900L,
                        "discountAmountCent", 7900L,
                        "payableAmountCent", 0L
                )),
                "availableCoupons", List.of(Map.of(
                        "couponNo", "6260704000001973",
                        "templateNo", "5260701050000394",
                        "couponName", "新人礼-小礼物",
                        "sceneType", "ALL",
                        "couponType", "GIFT",
                        "targetScope", "ORDER",
                        "targetIds", List.of(),
                        "discountAmountCent", 0L,
                        "available", true,
                        "selected", true
                )),
                "appliedDiscounts", List.of(
                        Map.of(
                                "discountCode", "ACT_MALL_MEMBER_L1_98",
                                "discountName", "初级会员购物9.8折",
                                "discountAmountCent", 158L
                        ),
                        Map.of(
                                "discountCode", "6260704000001973",
                                "discountName", "新人礼-小礼物",
                                "discountAmountCent", 7742L,
                                "couponNo", "6260704000001973"
                        )
                )
        );
    }

    private Map<String, Object> zeroValueGiftCouponAvailableQuote() {
        return Map.of(
                "quoteSnapshotNo", "QUOTE-GIFT-ZERO-AVAILABLE-1",
                "originalAmountCent", 1000L,
                "discountAmountCent", 20L,
                "payableAmountCent", 980L,
                "itemAllocations", List.of(Map.of(
                        "lineNo", "1",
                        "itemId", "10816033345",
                        "itemName", "MO精灵森林丛林探险纪念3D明信片",
                        "originalAmountCent", 1000L,
                        "discountAmountCent", 20L,
                        "payableAmountCent", 980L
                )),
                "availableCoupons", List.of(Map.of(
                        "couponNo", "6260718748183547",
                        "templateNo", "5260701050000394",
                        "couponName", "新人礼-小礼物",
                        "sceneType", "ALL",
                        "couponType", "GIFT",
                        "targetScope", "ITEM",
                        "targetIds", List.of("10816033345"),
                        "discountAmountCent", 0L,
                        "available", true,
                        "selected", false
                )),
                "appliedDiscounts", List.of(Map.of(
                        "discountCode", "ACT_MALL_MEMBER_L1_98",
                        "discountName", "初级会员购物9.8折",
                        "discountAmountCent", 20L
                ))
        );
    }

    private PosMobileOrderRecord retailCouponOrderRecord() {
        Map<String, Object> quoteResponse = Map.ofEntries(
                Map.entry("productAmount", new BigDecimal("159.00")),
                Map.entry("favorable", new BigDecimal("8.18")),
                Map.entry("amount", new BigDecimal("150.82")),
                Map.entry("yetActCoin", BigDecimal.ZERO.setScale(2)),
                Map.entry("yetCardCoin", BigDecimal.ZERO.setScale(2)),
                Map.entry("actCoin", BigDecimal.ZERO.setScale(2)),
                Map.entry("cardCoin", BigDecimal.ZERO.setScale(2)),
                Map.entry("KCoinOffsetAmount", BigDecimal.ZERO.setScale(2)),
                Map.entry("checkOutPaymentId", "CASH"),
                Map.entry("paymentMethod", Map.of(
                        "paymentMethodId", "CASH",
                        "description", "现金"
                )),
                Map.entry("productList", List.of(Map.of(
                        "shendaRowNo", "1",
                        "productId", "10701039786",
                        "quantity", 1,
                        "itemAmount", new BigDecimal("150.82"),
                        "price", new BigDecimal("150.82")
                ))),
                Map.entry("usePromoList", List.of(
                        Map.of(
                                "productPromoId", "ACT_MALL_MEMBER_L1_98",
                                "description", "初级会员购物9.8折",
                                "favorable", new BigDecimal("-3.18")
                        ),
                        Map.of(
                                "productPromoId", "6260704000002013",
                                "description", "满¥150减¥5商品抵扣券",
                                "favorable", new BigDecimal("-5.00")
                        )
                )),
                Map.entry("productPromoCode", List.of(Map.of(
                        "productPromoCodeId", "6260704000002013",
                        "productPromoName", "满¥150减¥5商品抵扣券",
                        "price", new BigDecimal("5.00"),
                        "value", new BigDecimal("5.00")
                ))),
                Map.entry("productPromoCodeList", List.of(Map.of(
                        "productPromoCodeId", "6260704000002013",
                        "productPromoName", "满¥150减¥5商品抵扣券",
                        "productPromoRuleId", "",
                        "promoCodeType", 1,
                        "price", new BigDecimal("5.00"),
                        "value", new BigDecimal("5.00")
                )))
        );
        return new PosMobileOrderRecord(
                "WXS_DN0001_20260713102823_3",
                "MBR_1",
                "openid-1",
                "MEMBER_CODE_TOKEN:abc",
                "001007",
                "retail",
                "QUOTE-COUPON-3",
                "PROMO-COUPON-3",
                "10701039786,1,159.00",
                quoteResponse,
                Map.of("_EVENT_MESSAGE_", "下单成功")
        );
    }

    private PosMobileOrderRecord retailNormalizedCouponOrderRecord() {
        PosMobileOrderRecord legacy = retailCouponOrderRecord();
        Map<String, Object> quoteResponse = new java.util.LinkedHashMap<>(legacy.quoteResponse());
        quoteResponse.put("productPromoCode", List.of(Map.of(
                "productPromoCodeId", "6260709277451686",
                "productPromoName", "满¥150减¥5商品抵扣券",
                "productPromoRuleId", "00001",
                "promoCodeType", 2,
                "value", BigDecimal.ZERO.setScale(2)
        )));
        quoteResponse.put("productPromoCodeList", quoteResponse.get("productPromoCode"));
        quoteResponse.put("productList", List.of(Map.of(
                "shendaRowNo", "1",
                "productId", "10701039786",
                "quantity", 1,
                "itemAmount", new BigDecimal("150.82"),
                "price", new BigDecimal("159.00")
        )));
        return new PosMobileOrderRecord(
                "WXS_DN0001_20260713102823_5",
                legacy.memberNo(),
                legacy.userId(),
                legacy.partyId(),
                legacy.productStoreId(),
                legacy.storeType(),
                "QUOTE-COUPON-5",
                "PROMO-COUPON-5",
                legacy.productInfo(),
                quoteResponse,
                legacy.confirmResponse()
        );
    }

    private PosMobileOrderRecord retailCouponPaymentOrderRecord() {
        PosMobileOrderRecord normalized = retailNormalizedCouponOrderRecord();
        Map<String, Object> quoteResponse = new java.util.LinkedHashMap<>(normalized.quoteResponse());
        quoteResponse.put("productPromoCode", List.of(Map.of(
                "productPromoCodeId", "6260709277451686",
                "productPromoName", "满¥150减¥5商品抵扣券",
                "productPromoRuleId", "00001",
                "promoCodeType", 1,
                "amount", new BigDecimal("5.00"),
                "value", BigDecimal.ZERO.setScale(2)
        )));
        quoteResponse.put("productPromoCodeList", List.of(Map.of(
                "productPromoCodeId", "6260709277451686",
                "productPromoName", "满¥150减¥5商品抵扣券",
                "productPromoRuleId", "00001",
                "promoCodeType", 1,
                "value", BigDecimal.ZERO.setScale(2)
        )));
        quoteResponse.put("_couponPaymentAllocations", Map.of("1", new BigDecimal("5.00")));
        return new PosMobileOrderRecord(
                "WXS_DN0001_20260713102823_7",
                normalized.memberNo(),
                normalized.userId(),
                normalized.partyId(),
                normalized.productStoreId(),
                normalized.storeType(),
                "QUOTE-COUPON-7",
                "PROMO-COUPON-7",
                normalized.productInfo(),
                quoteResponse,
                normalized.confirmResponse()
        );
    }

    private PosMobileOrderRecord retailGiftCouponOrderRecord() {
        Map<String, Object> quoteResponse = new java.util.LinkedHashMap<>();
        quoteResponse.put("productAmount", new BigDecimal("10.00"));
        quoteResponse.put("favorable", new BigDecimal("10.00"));
        quoteResponse.put("amount", BigDecimal.ZERO.setScale(2));
        quoteResponse.put("yetActCoin", BigDecimal.ZERO.setScale(2));
        quoteResponse.put("yetCardCoin", BigDecimal.ZERO.setScale(2));
        quoteResponse.put("actCoin", BigDecimal.ZERO.setScale(2));
        quoteResponse.put("cardCoin", BigDecimal.ZERO.setScale(2));
        quoteResponse.put("KCoinOffsetAmount", BigDecimal.ZERO.setScale(2));
        quoteResponse.put("checkOutPaymentId", "CASH");
        quoteResponse.put("paymentMethod", Map.of(
                "paymentMethodId", "CASH",
                "description", "现金"
        ));
        quoteResponse.put("productList", List.of(Map.of(
                "shendaRowNo", "1",
                "productId", "10816033345",
                "quantity", 1,
                "itemAmount", BigDecimal.ZERO.setScale(2),
                "price", new BigDecimal("10.00")
        )));
        quoteResponse.put("productPromoCode", List.of(Map.of(
                "productPromoCodeId", "6260718748183547",
                "productPromoName", "新人礼-小礼物",
                "productPromoRuleId", "00001",
                "promoCodeType", 4,
                "amount", new BigDecimal("9.80"),
                "value", new BigDecimal("9.80")
        )));
        quoteResponse.put("productPromoCodeList", List.of(Map.of(
                "productPromoCodeId", "6260718748183547",
                "productPromoName", "新人礼-小礼物",
                "productPromoRuleId", "00001",
                "promoCodeType", 4,
                "value", new BigDecimal("9.80")
        )));
        quoteResponse.put("_couponPaymentAllocations", Map.of("1", new BigDecimal("9.80")));
        return new PosMobileOrderRecord(
                "WXS_DN0052_20260617171559_20",
                "MBR_1",
                "openid-1",
                "MEMBER_CODE_TOKEN:abc",
                "001019",
                "retail",
                "QUOTE-GIFT-20",
                "PROMO-GIFT-20",
                "10816033345,1,10.00",
                quoteResponse,
                Map.of("_EVENT_MESSAGE_", "下单成功")
        );
    }

    private PosMobileOrderRecord cyposCouponOrderRecord(String orderId) {
        PosMobileOrderRecord original = retailNormalizedCouponOrderRecord();
        return new PosMobileOrderRecord(
                orderId,
                original.memberNo(),
                original.userId(),
                original.partyId(),
                original.productStoreId(),
                original.storeType(),
                original.quoteSnapshotNo(),
                original.promotionSnapshotNo(),
                original.productInfo(),
                original.quoteResponse(),
                original.confirmResponse()
        );
    }

    private PosMobileOrderRecord shendaGiftOrderRecord(String orderId, boolean savedSnapshot) {
        return shendaGiftOrderRecord(orderId, savedSnapshot, orderId);
    }

    private PosMobileOrderRecord shendaGiftOrderRecord(String orderId, boolean savedSnapshot, String shendaBillNo) {
        Map<String, Object> quoteResponse = Map.of(
                "productAmount", new BigDecimal("159.00"),
                "favorable", new BigDecimal("159.00"),
                "amount", BigDecimal.ZERO.setScale(2),
                "yetActCoin", BigDecimal.ZERO.setScale(2),
                "yetCardCoin", BigDecimal.ZERO.setScale(2),
                "productList", List.of(Map.of(
                        "shendaRowNo", "1",
                        "productId", "10701039786",
                        "quantity", 1,
                        "itemAmount", BigDecimal.ZERO.setScale(2),
                        "price", new BigDecimal("159.00")
                )),
                "productPromoCode", List.of(Map.of(
                        "productPromoCodeId", "HKPPOSGIFT260713011",
                        "productPromoName", "新人礼-小礼物",
                        "productPromoRuleId", "00001",
                        "promoCodeType", 2,
                        "value", BigDecimal.ZERO.setScale(2)
                ))
        );
        Map<String, Object> confirmResponse = new java.util.LinkedHashMap<>();
        confirmResponse.put("_EVENT_MESSAGE_", "下单成功");
        confirmResponse.put("orderId", orderId);
        if (savedSnapshot) {
            confirmResponse.put("shendaBillUploaded", true);
            confirmResponse.put("shendaBillPayload", shendaBillPayload(shendaBillNo, 1, "159.00"));
            confirmResponse.put("shendaGiftCouponNo", "HKPPOSGIFT260713011");
        }
        return new PosMobileOrderRecord(
                orderId,
                "MBR_1",
                "openid-1",
                "MEMBER_CODE_TOKEN:abc",
                "001007",
                "retail",
                "HKP-POS-GIFT-QUOTE-001",
                "HKP-POS-GIFT-PROMO-001",
                "10701039786,1,159.00",
                quoteResponse,
                confirmResponse
        );
    }

    private Map<String, Object> shendaBillPayload(String billNo, int goodsCount, String paySum) {
        return Map.of(
                "timeStamp", "20260713132331",
                "billNo", billNo,
                "tradeDate", "20260713132331",
                "locationCode", "001007",
                "storageCode", "001007",
                "GoodsInfo", List.of(Map.of(
                        "goodscode", "10701039786",
                        "GoodsCount", goodsCount,
                        "sellprice", "159.00",
                        "rebate", "0.00",
                        "PaySum", paySum
                )),
                "PayInfo", List.of(Map.of(
                        "PayTypeCode", "25",
                        "PaySum", paySum
                ))
        );
    }

    private String shendaRefundBillNo(String originalBillNo) {
        String billHash = PosMobileHash.sha256(originalBillNo);
        return "POSR" + billHash.substring(0, 28).toUpperCase();
    }

    private PosMobileOrderRecord orderRecord() {
        return new PosMobileOrderRecord(
                "CYPOS-1",
                "MBR_1",
                "openid-1",
                "MEMBER_CODE_TOKEN:abc",
                "001",
                "dinRoom",
                "QUOTE-1",
                "PROMO-1",
                "20300015905,1,18.00,1@@",
                Map.of(
                        "productList", List.of(Map.of(
                                "shendaRowNo", "1",
                                "productId", "20300015905",
                                "quantity", 1,
                                "itemAmount", "14.40"
                        ))
                ),
                Map.of("_EVENT_MESSAGE_", "下单成功", "orderId", "CYPOS-1")
        );
    }
}
