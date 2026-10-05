package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductUpsertRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductStatusUpdateRequest;
import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper;
import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper.TicketInventoryRow;
import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper.TicketInstanceOperationLogRow;
import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper.TicketInstanceRow;
import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper.TicketProductRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Answers.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

class TicketAdminRepositoryTest {

    private final TicketAdminMapper mapper = mock(TicketAdminMapper.class);

    private final TicketAdminRepository repository = new TicketAdminRepository(
            mapper,
            new ObjectMapper()
    );

    @Test
    void upsertProductShouldAcceptComboWithoutPackagePersonCount() {
        TicketProductRow savedProduct = productRow(
                "HKP-PKG-SUMMER-PC-SAME",
                "combo",
                "combo",
                "TICKET_VOUCHER",
                """
                [{"id":"HKP-PKG-SUMMER-PC-SAME_standard","productId":"HKP-PKG-SUMMER-PC-SAME","variantCode":"HKP-PKG-SUMMER-PC-SAME_standard","name":"暑期亲子票(当日)","audience":"亲子","basePrice":29900,"marketPrice":47000,"minQuantity":1,"maxQuantity":4,"travelerSlotMode":"singleTraveler","travelerRoles":["adult","child"],"requiredFields":["travelerName","travelerIdCard","travelerPhone"],"mobileRequired":true,"certificateRequired":true,"qualificationRule":"按票务规则购买","verificationMethod":"idCard","zhiyoubaoGoodsCode":"PST20240911970231","offlineIdentityRequired":true,"refundRule":"按乐园票务退改规则处理"}]
                """
        );
        int[] lookupCount = {0};
        String[] persistedSkuRules = {null};
        TicketAdminMapper upsertMapper = mock(TicketAdminMapper.class, invocation -> {
            if ("findProductRowByIdentity".equals(invocation.getMethod().getName())) {
                return lookupCount[0]++ == 0 ? null : savedProduct;
            }
            if ("upsertProduct".equals(invocation.getMethod().getName())) {
                persistedSkuRules[0] = invocation.getArgument(43, String.class);
                return 1;
            }
            return RETURNS_DEFAULTS.answer(invocation);
        });
        TicketAdminRepository upsertRepository = new TicketAdminRepository(upsertMapper, new ObjectMapper());

        var response = upsertRepository.upsertProduct(comboProductRequest(null, null, null));

        assertThat(response.productType()).isEqualTo("combo");
        assertThat(persistedSkuRules[0]).doesNotContain("\"packagePersonCount\":2");
        assertThat(persistedSkuRules[0]).doesNotContain("\"dayMode\":\"sameDay\"");
    }

    @Test
    void sortProductsShouldRejectEmptyOrderedIds() {
        assertThatThrownBy(() -> repository.sortProducts(List.of(), "admin"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_PRODUCT_SORT_IDS_REQUIRED");
    }

    @Test
    void sortProductsShouldRejectDuplicatedIds() {
        assertThatThrownBy(() -> repository.sortProducts(List.of("1", "1"), "admin"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_PRODUCT_SORT_IDS_DUPLICATED");
    }

    @Test
    void sortProductsShouldRejectPartialScope() {
        when(mapper.findAllActiveProductIds()).thenReturn(List.of("1", "2", "3"));

        assertThatThrownBy(() -> repository.sortProducts(List.of("1", "2"), "admin"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_PRODUCT_SORT_SCOPE_MISMATCH");
    }

    @Test
    void sortProductsShouldNormalizeConsecutiveSortOrders() {
        when(mapper.findAllActiveProductIds()).thenReturn(List.of("1", "2", "3"));
        when(mapper.updateProductSortOrder(anyString(), org.mockito.ArgumentMatchers.anyInt(), anyString(), any()))
                .thenReturn(1);

        var response = repository.sortProducts(List.of("3", "1", "2"), "admin");

        assertThat(response.updatedCount()).isEqualTo(3);
        assertThat(response.orderedIds()).containsExactly("3", "1", "2");
        verify(mapper).updateProductSortOrder(eq("3"), eq(1), eq("admin"), any());
        verify(mapper).updateProductSortOrder(eq("1"), eq(2), eq("admin"), any());
        verify(mapper).updateProductSortOrder(eq("2"), eq(3), eq("admin"), any());
    }

    @Test
    void upsertProductShouldAcceptComboWithPackageFieldsAndSameDayBadge() {
        TicketProductRow savedProduct = productRow(
                "HKP-PKG-SUMMER-PC-SAME",
                "combo",
                "combo",
                "TICKET_VOUCHER",
                """
                [{"id":"HKP-PKG-SUMMER-PC-SAME_standard","productId":"HKP-PKG-SUMMER-PC-SAME","variantCode":"HKP-PKG-SUMMER-PC-SAME_standard","name":"暑期亲子票(当日)","audience":"亲子","basePrice":29900,"marketPrice":47000,"minQuantity":1,"maxQuantity":4,"travelerSlotMode":"singleTraveler","travelerRoles":["adult","child"],"requiredFields":["travelerName","travelerIdCard","travelerPhone"],"mobileRequired":true,"certificateRequired":true,"qualificationRule":"按票务规则购买","verificationMethod":"idCard","zhiyoubaoGoodsCode":"PST20240911970231","offlineIdentityRequired":true,"refundRule":"按乐园票务退改规则处理","packagePersonCount":2,"packageComposition":"成人×1,儿童×1","dayMode":"sameDay"}]
                """
        );
        int[] lookupCount = {0};
        String[] persistedBadgeText = {null};
        String[] persistedSkuRules = {null};
        TicketAdminMapper upsertMapper = mock(TicketAdminMapper.class, invocation -> {
            if ("findProductRowByIdentity".equals(invocation.getMethod().getName())) {
                return lookupCount[0]++ == 0 ? null : savedProduct;
            }
            if ("upsertProduct".equals(invocation.getMethod().getName())) {
                persistedBadgeText[0] = invocation.getArgument(17, String.class);
                persistedSkuRules[0] = invocation.getArgument(43, String.class);
                return 1;
            }
            return RETURNS_DEFAULTS.answer(invocation);
        });
        TicketAdminRepository upsertRepository = new TicketAdminRepository(upsertMapper, new ObjectMapper());

        var response = upsertRepository.upsertProduct(comboProductRequest(2, "成人×1,儿童×1", "sameDay"));

        assertThat(response.productType()).isEqualTo("combo");
        assertThat(persistedBadgeText[0]).isEqualTo("当日票");
        assertThat(persistedSkuRules[0]).contains("\"packagePersonCount\":2");
        assertThat(persistedSkuRules[0]).contains("\"dayMode\":\"sameDay\"");
    }

    @Test
    void upsertProductShouldAcceptSameDayDoubleDayAndMascotTypes() {
        for (String productType : List.of("sameDay", "doubleDay", "mascot")) {
            String categorySection = "mascot".equals(productType) ? "mascot" : "ticket";
            String fulfillmentType = "mascot".equals(productType) ? "LOCAL_FAST_PASS_VOUCHER" : "TICKET_VOUCHER";
            TicketProductRow savedProduct = productRow(
                    "HKP_TICKET_TYPE_001",
                    productType,
                    categorySection,
                    fulfillmentType,
                    skuRulesJson("HKP_TICKET_TYPE_001", 6800L)
            );
            int[] lookupCount = {0};
            String[] persistedProductType = {null};
            TicketAdminMapper upsertMapper = mock(TicketAdminMapper.class, invocation -> {
                if ("findProductRowByIdentity".equals(invocation.getMethod().getName())) {
                    return lookupCount[0]++ == 0 ? null : savedProduct;
                }
                if ("upsertProduct".equals(invocation.getMethod().getName())) {
                    persistedProductType[0] = invocation.getArgument(3, String.class);
                    return 1;
                }
                return RETURNS_DEFAULTS.answer(invocation);
            });
            TicketAdminRepository upsertRepository = new TicketAdminRepository(upsertMapper, new ObjectMapper());

            var response = upsertRepository.upsertProduct(ticketProductRequest(productType, fulfillmentType));

            assertThat(persistedProductType[0]).isEqualTo(productType);
            assertThat(response.productType()).isEqualTo(productType);
        }
    }

    @Test
    void upsertProductShouldAlignMascotSectionAndReplaceStaleFastPassClassifyName() {
        TicketProductRow existingProduct = productRow(
                "HKP_TICKET_TYPE_001",
                "fastPass",
                "fastPass",
                "LOCAL_FAST_PASS_VOUCHER",
                skuRulesJson("HKP_TICKET_TYPE_001", 6800L),
                "offline"
        );
        TicketProductRow savedProduct = productRow(
                "HKP_TICKET_TYPE_001",
                "mascot",
                "mascot",
                "LOCAL_FAST_PASS_VOUCHER",
                skuRulesJson("HKP_TICKET_TYPE_001", 6800L),
                "offline"
        );
        int[] lookupCount = {0};
        String[] persistedSection = {null};
        String[] persistedClassifyName = {null};
        TicketAdminMapper upsertMapper = mock(TicketAdminMapper.class, invocation -> {
            if ("findProductRowByIdentity".equals(invocation.getMethod().getName())) {
                return lookupCount[0]++ == 0 ? existingProduct : savedProduct;
            }
            if ("upsertProduct".equals(invocation.getMethod().getName())) {
                persistedSection[0] = invocation.getArgument(4, String.class);
                persistedClassifyName[0] = invocation.getArgument(5, String.class);
                return 1;
            }
            return RETURNS_DEFAULTS.answer(invocation);
        });
        TicketAdminRepository upsertRepository = new TicketAdminRepository(upsertMapper, new ObjectMapper());

        upsertRepository.upsertProduct(ticketProductRequest(
                "mascot",
                "fastPass",
                null,
                "LOCAL_FAST_PASS_VOUCHER"
        ));

        assertThat(persistedSection[0]).isEqualTo("mascot");
        assertThat(persistedClassifyName[0]).isEqualTo("见面会");
    }

    @Test
    void upsertProductShouldRejectDoubleDayWithoutZhiyoubaoVoucherFulfillment() {
        assertThatThrownBy(() -> repository.upsertProduct(ticketProductRequest(
                "doubleDay",
                "LOCAL_FAST_PASS_VOUCHER"
        )))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_DOUBLE_DAY_FULFILLMENT_INVALID");
    }

    @Test
    void instancesReadsStorageAndMapsFrontendFields() {
        TicketInstanceRow row = ticketRow("unused");
        when(mapper.countTicketInstances(eq("TK"), eq("ORD"), eq("TICKET_DAY"), eq("unused"))).thenReturn(1L);
        when(mapper.findTicketInstances(eq("TK"), eq("ORD"), eq("TICKET_DAY"), eq("unused"), eq(20), eq(0)))
                .thenReturn(List.of(row));

        PageResult<Map<String, Object>> response = repository.instances(
                " TK ",
                " ORD ",
                " TICKET_DAY ",
                "unused",
                1,
                20
        );

        assertThat(response.total()).isEqualTo(1L);
        assertThat(response.list()).hasSize(1);
        Map<String, Object> item = response.list().get(0);
        assertThat(item.get("ticketNo")).isEqualTo("TK-1");
        assertThat(item.get("orderNo")).isEqualTo("ORD-1");
        assertThat(item.get("productId")).isEqualTo("TICKET_DAY");
        assertThat(item.get("productName")).isEqualTo("单日票");
        assertThat(item.get("memberNameMasked")).isEqualTo("张*");
        assertThat(item.get("holderMobileMasked")).isEqualTo("138****8000");
        assertThat(item.get("status")).isEqualTo("unused");
        assertThat(item.get("operationLogs")).isNull();
    }

    @Test
    void instanceIncludesOperationLogs() {
        when(mapper.findTicketInstanceByNo("TK-1")).thenReturn(ticketRow("partiallyUsed"));
        when(mapper.findTicketInstanceOperationLogs("TK-1"))
                .thenReturn(List.of(operationLog("verify", "unused", "partiallyUsed")));

        Map<String, Object> response = repository.instance("TK-1");

        assertThat(response.get("ticketNo")).isEqualTo("TK-1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> logs = (List<Map<String, Object>>) response.get("operationLogs");
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).get("operationType")).isEqualTo("verify");
        assertThat(logs.get(0).get("afterStatus")).isEqualTo("partiallyUsed");
    }

    @Test
    void voidInstanceRequiresReason() {
        when(mapper.findTicketInstanceByNo("TK-1")).thenReturn(ticketRow("unused"));

        assertThatThrownBy(() -> repository.voidInstance("TK-1", Map.of()))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_PARAM_INVALID");

        verify(mapper, never()).updateTicketInstanceVoided(anyString(), anyString(), any());
    }

    @Test
    void voidInstanceRejectsNonVoidableStatus() {
        when(mapper.findTicketInstanceByNo("TK-1")).thenReturn(ticketRow("used"));

        assertThatThrownBy(() -> repository.voidInstance("TK-1", Map.of("reason", "重复入园")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_INSTANCE_VOID_STATUS_INVALID");

        verify(mapper, never()).updateTicketInstanceVoided(anyString(), anyString(), any());
    }

    @Test
    void voidInstancePersistsStatusAndOperationLog() {
        when(mapper.findTicketInstanceByNo("TK-1"))
                .thenReturn(ticketRow("unused"))
                .thenReturn(ticketRow("voided"));
        when(mapper.updateTicketInstanceVoided(eq("TK-1"), eq("客服A"), any())).thenReturn(1);
        when(mapper.findTicketInstanceOperationLogs("TK-1"))
                .thenReturn(List.of(operationLog("void", "unused", "voided")));

        Map<String, Object> response = repository.voidInstance("TK-1", Map.of(
                "reason", "误购作废",
                "operator", "客服A"
        ));

        verify(mapper).updateTicketInstanceVoided(eq("TK-1"), eq("客服A"), any());
        ArgumentCaptor<String> requestCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertTicketInstanceOperationLog(
                anyString(),
                eq("TK-1"),
                eq("ORD-1"),
                eq("void"),
                eq("admin"),
                eq("客服A"),
                eq("南门闸机"),
                eq("unused"),
                eq("voided"),
                eq("误购作废"),
                eq("误购作废"),
                requestCaptor.capture(),
                anyString(),
                any()
        );
        assertThat(requestCaptor.getValue()).contains("误购作废");
        assertThat(response.get("status")).isEqualTo("voided");
        assertThat(response.get("remainingUseTimes")).isEqualTo(0);
    }

    @Test
    void resendInstancePersistsCounterAndOperationLog() {
        when(mapper.findTicketInstanceByNo("TK-1"))
                .thenReturn(ticketRow("unused"))
                .thenReturn(ticketRow("unused"));
        when(mapper.updateTicketInstanceResent(eq("TK-1"), eq("当前用户"), any())).thenReturn(1);
        when(mapper.findTicketInstanceOperationLogs("TK-1"))
                .thenReturn(List.of(operationLog("resend", "unused", "unused")));

        Map<String, Object> response = repository.resendInstance("TK-1");

        verify(mapper).updateTicketInstanceResent(eq("TK-1"), eq("当前用户"), any());
        verify(mapper).insertTicketInstanceOperationLog(
                anyString(),
                eq("TK-1"),
                eq("ORD-1"),
                eq("resend"),
                eq("admin"),
                eq("当前用户"),
                eq("南门闸机"),
                eq("unused"),
                eq("unused"),
                eq("补发票码"),
                eq("补发票码"),
                anyString(),
                anyString(),
                any()
        );
        assertThat(response.get("status")).isEqualTo("unused");
    }

    @Test
    void calendarBatchShouldAggregateProductsWithoutLoopingSingleCalendarQuery() {
        when(mapper.findProductsForInventoryBatch(List.of("TICKET_001", "TICKET_002")))
                .thenReturn(List.of(
                        productRow("TICKET_001", skuRulesJson("TICKET_001", 6800L, 5800L)),
                        productRow("TICKET_002", skuRulesJson("TICKET_002", 7800L))
                ));
        when(mapper.findInventoryDisplayRowsByProductCodes(
                eq(List.of("TICKET_001", "TICKET_002")),
                eq(null),
                eq(LocalDate.parse("2026-06-21")),
                eq(LocalDate.parse("2026-06-21")),
                eq(null),
                eq(null)
        )).thenReturn(List.of(
                inventoryRow("TICKET_001", "adult", "2026-06-21", 6800L, 100, "onSale", null),
                inventoryRow("TICKET_001", "child", "2026-06-21", 5800L, 0, "onSale", null),
                inventoryRow("TICKET_002", "adult", "2026-06-21", 7800L, 0, "restricted", "当前日期停售")
        ));

        var response = repository.findInventoryCalendarBatch(new TicketCalendarBatchRequest(
                "MINI_PROGRAM",
                List.of(" TICKET_001 ", "TICKET_002"),
                "2026-06-21",
                "2026-06-21",
                "2026-06-21",
                true
        ));

        assertThat(response.traceId()).startsWith("ticket-calendar-batch-");
        assertThat(response.calendars()).hasSize(2);
        assertThat(response.calendars().get(0).status()).isEqualTo("SUCCESS");
        assertThat(response.calendars().get(0).days()).singleElement()
                .satisfies(day -> {
                    assertThat(day.saleStatus()).isEqualTo("ON_SALE");
                    assertThat(day.availableStock()).isEqualTo(100);
                    assertThat(day.minPriceCent()).isEqualTo(6800L);
                    assertThat(day.skuInventories()).hasSize(2);
                    assertThat(day.skuInventories())
                            .extracting("skuId", "variantCode", "priceCent", "availableStock", "saleStatus")
                            .containsExactly(
                                    tuple("adult", "adult", 6800L, 100, "onSale"),
                                    tuple("child", "child", 5800L, 0, "onSale")
                            );
                });
        assertThat(response.calendars().get(1).days()).singleElement()
                .satisfies(day -> {
                    assertThat(day.saleStatus()).isEqualTo("NOT_SALEABLE");
                    assertThat(day.restrictionReason()).isEqualTo("当前日期停售");
                });
        verify(mapper).findInventoryDisplayRowsByProductCodes(
                eq(List.of("TICKET_001", "TICKET_002")),
                eq(null),
                eq(LocalDate.parse("2026-06-21")),
                eq(LocalDate.parse("2026-06-21")),
                eq(null),
                eq(null)
        );
        verify(mapper, never()).findInventoryRows(anyString(), anyString(), any(), any(), any(), any());
    }

    @Test
    void calendarBatchShouldRejectTooManyProducts() {
        List<String> productCodes = java.util.stream.IntStream.rangeClosed(1, 21)
                .mapToObj(index -> "TICKET_" + index)
                .toList();

        assertThatThrownBy(() -> repository.findInventoryCalendarBatch(new TicketCalendarBatchRequest(
                "MINI_PROGRAM",
                productCodes,
                "2026-06-21",
                "2026-06-21",
                "2026-06-21"
        ))).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_CALENDAR_BATCH_PRODUCT_LIMIT_EXCEEDED");
    }

    @Test
    void productShouldExposeDailySaleAndEntryTimeFields() {
        when(mapper.findProductRowByIdentity("TICKET_001"))
                .thenReturn(productRow("TICKET_001", skuRulesJson("TICKET_001", 6800L)));

        var response = repository.findProduct("TICKET_001");

        assertThat(response.dailySaleStartTime()).isEqualTo("08:30");
        assertThat(response.dailySaleEndTime()).isEqualTo("17:30");
        assertThat(response.entryTimeText()).isEqualTo("08:30-17:30");
        assertThat(response.fulfillmentType()).isEqualTo("TICKET_VOUCHER");
        assertThat(response.realNameRequired()).isTrue();
        assertThat(response.requiredFields()).containsExactly("name", "mobile", "certificateNo");
        assertThat(response.travelerSlotMode()).isEqualTo("perTicket");
        assertThat(response.verificationMethods()).containsExactly("ticketCode", "idCard");
        assertThat(response.entryMethods()).containsExactly("ticketCode", "idCard");
    }

    @Test
    void statusUpdateShouldRejectTicketVoucherWithoutZhiyoubaoGoodsCode() {
        TicketProductRow product = productRow("TICKET_001", skuRulesJson("TICKET_001", 6800L));
        when(mapper.findProductRowByIdentity("TICKET_001")).thenReturn(product);

        assertThatThrownBy(() -> repository.updateProductStatus(
                "TICKET_001",
                new TicketProductStatusUpdateRequest(
                        "pendingReview",
                        "tester",
                        "提交审核"
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING");

        verify(mapper, never()).updateProductStatus(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void statusUpdateShouldRejectAnnualCardWithoutZhiyoubaoGoodsCode() {
        TicketProductRow product = productRow(
                "ANNUAL_001",
                "annualPass",
                "annualCard",
                "TICKET_VOUCHER",
                skuRulesJson("ANNUAL_001", 39900L)
        );
        when(mapper.findProductRowByIdentity("ANNUAL_001")).thenReturn(product);

        assertThatThrownBy(() -> repository.updateProductStatus(
                "ANNUAL_001",
                new TicketProductStatusUpdateRequest(
                        "pendingReview",
                        "tester",
                        "提交审核"
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING");

        verify(mapper, never()).updateProductStatus(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void statusUpdateShouldAllowFastPassWithoutZhiyoubaoGoodsCode() {
        TicketProductRow product = productRow(
                "FAST_001",
                "fastPass",
                "fastPass",
                "TICKET_VOUCHER",
                skuRulesJson("FAST_001", 8800L)
        );
        when(mapper.findProductRowByIdentity("FAST_001")).thenReturn(product, product);
        when(mapper.updateProductStatus(eq("FAST_001"), eq("pendingReview"), anyString(), eq("tester"), any()))
                .thenReturn(1);

        var response = repository.updateProductStatus(
                "FAST_001",
                new TicketProductStatusUpdateRequest(
                        "pendingReview",
                        "tester",
                        "提交审核"
                )
        );

        assertThat(response.productType()).isEqualTo("fastPass");
        verify(mapper).updateProductStatus(eq("FAST_001"), eq("pendingReview"), anyString(), eq("tester"), any());
    }

    @Test
    void auditChecksShouldRequireZhiyoubaoForAnnualCard() {
        TicketProductRow product = productRow(
                "ANNUAL_001",
                "annualPass",
                "annualCard",
                "ANNUAL_CARD_ASSET",
                skuRulesJson("ANNUAL_001", 39900L)
        );
        when(mapper.findProductRowByIdentity("ANNUAL_001")).thenReturn(product);
        when(mapper.findInventoryRows(eq("ANNUAL_001"), eq(null), eq(null), eq(null), eq(null), eq(null)))
                .thenReturn(List.of(inventoryRow("ANNUAL_001", "adult", "2026-06-25", 39900L, 100, "onSale", null)));

        var response = repository.audit("ANNUAL_001_AUDIT");

        assertThat(response.checks())
                .filteredOn(check -> "zhiyoubao".equals(check.code()))
                .singleElement()
                .satisfies(check -> {
                    assertThat(check.status()).isEqualTo("failed");
                    assertThat(check.message()).isEqualTo("存在票种缺少智游宝商品编码");
                });
    }

    @Test
    void updateInventoryBatchByDateRangeShouldIgnorePagedItems() {
        String productCode = "HKP-PKG-FAMILY-1088";
        TicketInventoryRow firstPage = inventoryRow(productCode, "adult", "2026-11-16", 108800L, 10, "onSale", null);
        TicketInventoryRow afterPage = inventoryRow(productCode, "adult", "2026-11-26", 108800L, 10, "onSale", null);
        TicketInventoryRow rangeEnd = inventoryRow(productCode, "adult", "2026-12-31", 108800L, 10, "onSale", null);
        when(mapper.findProductRowByIdentity(productCode))
                .thenReturn(productRow(productCode, skuRulesJson(productCode, 108800L)));
        when(mapper.findInventoryRows(
                eq(productCode),
                eq(null),
                eq(LocalDate.parse("2026-11-16")),
                eq(LocalDate.parse("2026-12-31")),
                eq(null),
                eq(null)
        )).thenReturn(List.of(firstPage, afterPage, rangeEnd));
        when(mapper.findInventoryRowByNo(firstPage.inventoryNo())).thenReturn(firstPage);
        when(mapper.findInventoryRowByNo(afterPage.inventoryNo())).thenReturn(afterPage);
        when(mapper.findInventoryRowByNo(rangeEnd.inventoryNo())).thenReturn(rangeEnd);
        when(mapper.updateExistingInventoryDay(anyString(), eq(99800L), eq(10), eq(0), eq("published"), eq("onSale"), eq(null), eq("admin"), any()))
                .thenReturn(1);

        TicketInventoryBatchUpdateResponse response = repository.updateInventoryBatch(new TicketInventoryBatchUpdateRequest(
                productCode,
                productCode,
                null,
                "2026-11-16",
                "2026-12-31",
                null,
                99800L,
                null,
                null,
                null,
                null,
                null,
                List.of(new TicketInventoryBatchUpdateRequest.Item(
                        firstPage.inventoryNo(),
                        firstPage.inventoryNo(),
                        productCode,
                        productCode,
                        "adult",
                        "2026-11-16",
                        "2026-11-16",
                        null,
                        99800L,
                        null,
                        null,
                        null,
                        null,
                        null,
                        "admin"
                )),
                "admin"
        ));

        assertThat(response.updatedCount()).isEqualTo(3);
        assertThat(response.skippedCount()).isZero();
        assertThat(response.failedItems()).isEmpty();
        verify(mapper).updateExistingInventoryDay(eq(firstPage.inventoryNo()), eq(99800L), eq(10), eq(0), eq("published"), eq("onSale"), eq(null), eq("admin"), any());
        verify(mapper).updateExistingInventoryDay(eq(afterPage.inventoryNo()), eq(99800L), eq(10), eq(0), eq("published"), eq("onSale"), eq(null), eq("admin"), any());
        verify(mapper).updateExistingInventoryDay(eq(rangeEnd.inventoryNo()), eq(99800L), eq(10), eq(0), eq("published"), eq("onSale"), eq(null), eq("admin"), any());
    }

    @Test
    void updateInventoryBatchByDateRangeShouldFilterWeekdays() {
        String productCode = "HKP-PKG-FAMILY-1088";
        TicketInventoryRow monday = inventoryRow(productCode, "adult", "2026-11-16", 108800L, 10, "onSale", null);
        TicketInventoryRow sunday = inventoryRow(productCode, "adult", "2026-11-22", 108800L, 10, "onSale", null);
        when(mapper.findProductRowByIdentity(productCode))
                .thenReturn(productRow(productCode, skuRulesJson(productCode, 108800L)));
        when(mapper.findInventoryRows(
                eq(productCode),
                eq(null),
                eq(LocalDate.parse("2026-11-16")),
                eq(LocalDate.parse("2026-11-22")),
                eq(null),
                eq(null)
        )).thenReturn(List.of(monday, sunday));
        when(mapper.findInventoryRowByNo(sunday.inventoryNo())).thenReturn(sunday);
        when(mapper.updateExistingInventoryDay(eq(sunday.inventoryNo()), eq(8800L), eq(10), eq(0), eq("published"), eq("onSale"), eq(null), eq("admin"), any()))
                .thenReturn(1);

        TicketInventoryBatchUpdateResponse response = repository.updateInventoryBatch(new TicketInventoryBatchUpdateRequest(
                productCode,
                null,
                null,
                "2026-11-16",
                "2026-11-22",
                List.of(0),
                8800L,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                "admin"
        ));

        assertThat(response.updatedCount()).isEqualTo(1);
        verify(mapper).updateExistingInventoryDay(eq(sunday.inventoryNo()), eq(8800L), eq(10), eq(0), eq("published"), eq("onSale"), eq(null), eq("admin"), any());
        verify(mapper, never()).findInventoryRowByNo(monday.inventoryNo());
    }

    @Test
    void updateInventoryBatchItemsShouldKeepLegacyPath() {
        TicketInventoryRow existing = inventoryRow("TICKET_001", "adult", "2026-11-16", 6800L, 20, "onSale", null);
        when(mapper.findInventoryRowByNo(existing.inventoryNo())).thenReturn(existing);
        when(mapper.updateExistingInventoryDay(eq(existing.inventoryNo()), eq(7000L), eq(20), eq(0), eq("published"), eq("onSale"), eq(null), eq("运营A"), any()))
                .thenReturn(1);

        TicketInventoryBatchUpdateResponse response = repository.updateInventoryBatch(new TicketInventoryBatchUpdateRequest(
                List.of(new TicketInventoryBatchUpdateRequest.Item(
                        existing.inventoryNo(),
                        existing.inventoryNo(),
                        "TICKET_001",
                        "TICKET_001",
                        "adult",
                        "2026-11-16",
                        "2026-11-16",
                        null,
                        7000L,
                        null,
                        null,
                        null,
                        null,
                        null,
                        "运营A"
                )),
                "运营A"
        ));

        assertThat(response.updatedCount()).isEqualTo(1);
        verify(mapper, never()).findInventoryRows(any(), any(), any(), any(), any(), any());
    }

    @Test
    void findInventoryDaysShouldIgnorePageSizeAndReturnFullDateRange() {
        String productCode = "HKP-PKG-FAMILY-1088";
        when(mapper.findProductsForInventory(productCode))
                .thenReturn(List.of(productRow(productCode, skuRulesJson(productCode, 108800L))));
        when(mapper.findInventoryDisplayRows(
                eq(productCode),
                eq(null),
                eq(LocalDate.parse("2026-11-16")),
                eq(LocalDate.parse("2026-11-30")),
                eq(null),
                eq(null)
        )).thenReturn(List.of());

        var response = repository.findInventoryDays(
                productCode,
                null,
                "2026-11-16",
                "2026-11-30",
                null,
                null,
                1,
                10
        );

        assertThat(response.total()).isEqualTo(15);
        assertThat(response.list()).hasSize(15);
        assertThat(response.list())
                .extracting(TicketInventoryDayView::date)
                .contains("2026-11-16", "2026-11-26", "2026-11-30");
    }

    @Test
    void inventoryDaysShouldDisplayActualUsageWithoutChangingConfiguredTotal() {
        String productCode = "HKP-TICKET-STOCK-DISPLAY";
        when(mapper.findProductsForInventory(productCode))
                .thenReturn(List.of(productRow(productCode, skuRulesJson(productCode, 9900L))));
        when(mapper.findInventoryDisplayRows(eq(productCode), any(), any(), any(), any(), any()))
                .thenReturn(List.of(stockRow(productCode, 99999, 133, 5, 3)));

        var response = repository.findInventoryDays(productCode, null, "2026-06-21", "2026-06-21", null, null, 1, 10);

        assertThat(response.list()).singleElement().satisfies(day -> {
            assertThat(day.totalStock()).isEqualTo(99999);
            assertThat(day.soldStock()).isEqualTo(133);
            assertThat(day.lockedStock()).isEqualTo(5);
            assertThat(day.availableStock()).isEqualTo(99858);
        });
        verify(mapper, never()).findInventoryRows(any(), any(), any(), any(), any(), any());
    }

    @Test
    void inventoryDaysShouldClampAvailabilityWhenUsageExceedsTotal() {
        String productCode = "HKP-TICKET-STOCK-CLAMP";
        when(mapper.findProductsForInventory(productCode))
                .thenReturn(List.of(productRow(productCode, skuRulesJson(productCode, 9900L))));
        when(mapper.findInventoryDisplayRows(eq(productCode), any(), any(), any(), any(), any()))
                .thenReturn(List.of(stockRow(productCode, 10, 11, 6, 3)));

        var response = repository.findInventoryDays(productCode, null, "2026-06-21", "2026-06-21", null, null, 1, 10);

        assertThat(response.list()).singleElement().extracting(TicketInventoryDayView::availableStock).isEqualTo(0);
    }

    @Test
    void calendarBatchShouldUseInventoryAfterActualUsage() {
        String productCode = "HKP-TICKET-STOCK-BATCH";
        when(mapper.findProductsForInventoryBatch(List.of(productCode)))
                .thenReturn(List.of(productRow(productCode, skuRulesJson(productCode, 9900L))));
        when(mapper.findInventoryDisplayRowsByProductCodes(eq(List.of(productCode)), any(), any(), any(), any(), any()))
                .thenReturn(List.of(stockRow(productCode, 100, 11, 6, 3)));

        var response = repository.findInventoryCalendarBatch(new TicketCalendarBatchRequest(
                "MINI_PROGRAM", List.of(productCode), "2026-06-21", "2026-06-21", "2026-06-21", true
        ));

        assertThat(response.calendars().get(0).days()).singleElement().satisfies(day -> {
            assertThat(day.availableStock()).isEqualTo(80);
            assertThat(day.skuInventories()).singleElement().extracting("availableStock").isEqualTo(80);
        });
        verify(mapper, never()).findInventoryRowsByProductCodes(any(), any(), any(), any(), any(), any());
    }

    @Test
    void repeatedInventorySaveShouldWriteStaticCountsAndReturnActualUsage() {
        String productCode = "HKP-TICKET-STOCK-SAVE";
        TicketInventoryRow stored = stockRow(productCode, 100, 2, 1, 3);
        TicketInventoryRow displayed = stockRow(productCode, 100, 11, 6, 3);
        when(mapper.findProductRowByIdentity(productCode)).thenReturn(productRow(productCode, skuRulesJson(productCode, 9900L)));
        when(mapper.findInventoryRowByNo(stored.inventoryNo())).thenReturn(stored);
        when(mapper.findInventoryDisplayRowByNo(stored.inventoryNo())).thenReturn(displayed);
        when(mapper.upsertInventoryDay(anyString(), anyString(), anyString(), any(), any(), anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), any(), anyString(), any()))
                .thenReturn(1);
        TicketInventoryDayUpdateRequest request = new TicketInventoryDayUpdateRequest(10000L, 100, 3, "published", "onSale", null, "HKP运营");

        TicketInventoryDayView first = repository.updateInventoryDay(stored.inventoryNo(), request);
        TicketInventoryDayView second = repository.updateInventoryDay(stored.inventoryNo(), request);

        assertThat(first.soldStock()).isEqualTo(11);
        assertThat(second.soldStock()).isEqualTo(11);
        assertThat(second.lockedStock()).isEqualTo(6);
        assertThat(second.availableStock()).isEqualTo(80);
        verify(mapper, times(2)).upsertInventoryDay(eq(stored.inventoryNo()), eq(productCode), eq("adult"), eq(LocalDate.parse("2026-06-21")), isNull(),
                eq(10000L), eq(100), eq(2), eq(1), eq(3), eq("published"), eq("onSale"), isNull(), eq("HKP运营"), any());
    }

    @Test
    void inventorySaveShouldNotLowerTotalBelowActualSoldAndLocked() {
        String productCode = "HKP-TICKET-STOCK-MINIMUM";
        TicketInventoryRow stored = stockRow(productCode, 100, 2, 1, 3);
        when(mapper.findProductRowByIdentity(productCode)).thenReturn(productRow(productCode, skuRulesJson(productCode, 9900L)));
        when(mapper.findInventoryRowByNo(stored.inventoryNo())).thenReturn(stored);
        when(mapper.findInventoryDisplayRowByNo(stored.inventoryNo()))
                .thenReturn(stockRow(productCode, 100, 11, 6, 3), stockRow(productCode, 17, 11, 6, 3));
        when(mapper.upsertInventoryDay(anyString(), anyString(), anyString(), any(), any(), anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), any(), anyString(), any()))
                .thenReturn(1);

        var response = repository.updateInventoryDay(stored.inventoryNo(), new TicketInventoryDayUpdateRequest(9900L, 1, 3, "published", "onSale", null, "HKP运营"));

        assertThat(response.totalStock()).isEqualTo(17);
        assertThat(response.availableStock()).isZero();
        verify(mapper).upsertInventoryDay(eq(stored.inventoryNo()), eq(productCode), eq("adult"), eq(LocalDate.parse("2026-06-21")), isNull(),
                eq(9900L), eq(17), eq(2), eq(1), eq(3), eq("published"), eq("onSale"), isNull(), eq("HKP运营"), any());
    }

    @Test
    void inventoryBatchSaveShouldUseActualMinimumWithoutWritingUsageCounts() {
        String productCode = "HKP-TICKET-STOCK-BATCH-SAVE";
        TicketInventoryRow stored = stockRow(productCode, 100, 2, 1, 3);
        when(mapper.findInventoryRowByNo(stored.inventoryNo())).thenReturn(stored);
        when(mapper.findInventoryDisplayRowByNo(stored.inventoryNo())).thenReturn(stockRow(productCode, 100, 11, 6, 3));
        when(mapper.updateExistingInventoryDay(anyString(), anyLong(), anyInt(), anyInt(), anyString(), anyString(), any(), anyString(), any()))
                .thenReturn(1);

        var response = repository.updateInventoryBatch(new TicketInventoryBatchUpdateRequest(
                List.of(new TicketInventoryBatchUpdateRequest.Item(stored.inventoryNo(), stored.inventoryNo(), productCode, productCode, "adult", "2026-06-21", "2026-06-21", null,
                        10000L, 1, null, null, null, null, "HKP运营")), "HKP运营"));

        assertThat(response.updatedCount()).isEqualTo(1);
        verify(mapper).updateExistingInventoryDay(eq(stored.inventoryNo()), eq(10000L), eq(17), eq(3), eq("published"), eq("onSale"), isNull(), eq("HKP运营"), any());
        verify(mapper, never()).upsertInventoryDay(anyString(), anyString(), anyString(), any(), any(), anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), any(), anyString(), any());
    }

    @Test
    void publishingProductShouldNotWriteRuntimeUsageToInventory() {
        String productCode = "HKP-TICKET-STOCK-PUBLISH";
        String skus = skuRulesJson(productCode, 9900L).replace("\"refundRule\":", "\"zhiyoubaoGoodsCode\":\"HKP-ZYB-GOODS\",\"refundRule\":");
        when(mapper.findProductRowByIdentity(productCode)).thenReturn(productRow(productCode, skus));
        when(mapper.updateProductStatus(eq(productCode), eq("published"), anyString(), eq("HKP运营"), any())).thenReturn(1);

        var response = repository.updateProductStatus(productCode, new TicketProductStatusUpdateRequest("published", "HKP运营", "上架"));

        assertThat(response.publishStatus()).isEqualTo("published");
        verify(mapper, never()).upsertInventoryDay(anyString(), anyString(), anyString(), any(), any(), anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), any(), anyString(), any());
        verify(mapper, never()).updateExistingInventoryDay(anyString(), anyLong(), anyInt(), anyInt(), anyString(), anyString(), any(), anyString(), any());
    }

    private TicketInventoryRow stockRow(String productCode, int total, int sold, int locked, int safety) {
        TicketInventoryRow row = inventoryRow(productCode, "adult", "2026-06-21", 9900L, total, "onSale", null);
        return new TicketInventoryRow(row.id(), row.inventoryNo(), row.productCode(), row.skuId(), row.inventoryDate(), row.timeSlot(), row.price(),
                total, sold, locked, safety, row.publishStatus(), row.saleStatus(), row.restrictionReason(), row.operator(), row.updatedAt());
    }

    private TicketInstanceRow ticketRow(String status) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T10:00:00+08:00");
        return new TicketInstanceRow(
                "TK-1",
                "ORD-1",
                "ITEM-1",
                "TICKET_DAY",
                "TICKET_DAY",
                "单日票",
                "adult",
                "成人票",
                "MBR-1",
                "张*",
                "张*",
                "138****8000",
                "310***********001",
                LocalDate.parse("2026-06-15"),
                now.minusDays(1),
                now.plusDays(30),
                status,
                1,
                "voided".equals(status) ? 0 : 1,
                0,
                "none",
                "miniProgram",
                "南门闸机",
                null,
                now.minusHours(1),
                "voided".equals(status) ? now : null,
                null,
                null,
                null,
                0,
                now.minusHours(2),
                now
        );
    }

    private TicketInstanceOperationLogRow operationLog(String operationType, String beforeStatus, String afterStatus) {
        return new TicketInstanceOperationLogRow(
                "LOG-1",
                "TK-1",
                "ORD-1",
                operationType,
                "success",
                "admin",
                "客服A",
                "南门闸机",
                beforeStatus,
                afterStatus,
                "操作原因",
                "操作备注",
                OffsetDateTime.parse("2026-06-12T10:10:00+08:00")
        );
    }

    @Test
    void updateInventoryBatchShouldCreateMissingDayInsteadOfSkipping() {
        when(mapper.findProductRowByIdentity("TICKET_001"))
                .thenReturn(productRow("TICKET_001", skuRulesJson("TICKET_001", 6800L)));
        when(mapper.findInventoryRowByNo("TICKET_001~adult~2026-06-21~default")).thenReturn(null);
        when(mapper.upsertInventoryDay(
                eq("TICKET_001~adult~2026-06-21~default"),
                eq("TICKET_001"),
                eq("adult"),
                eq(LocalDate.parse("2026-06-21")),
                isNull(),
                eq(7000L),
                eq(50),
                eq(0),
                eq(0),
                eq(5),
                eq("published"),
                eq("onSale"),
                isNull(),
                eq("运营A"),
                any(OffsetDateTime.class)
        )).thenReturn(1);

        TicketInventoryBatchUpdateResponse response = repository.updateInventoryBatch(new TicketInventoryBatchUpdateRequest(
                List.of(new TicketInventoryBatchUpdateRequest.Item(
                        "TICKET_001~adult~2026-06-21~default",
                        null,
                        "TICKET_001",
                        "TICKET_001",
                        "adult",
                        "2026-06-21",
                        "2026-06-21",
                        null,
                        7000L,
                        50,
                        5,
                        "published",
                        "onSale",
                        null,
                        "运营A"
                )),
                "运营A"
        ));

        assertThat(response.updatedCount()).isEqualTo(1);
        assertThat(response.skippedCount()).isZero();
        assertThat(response.failedItems()).isEmpty();
        verify(mapper).upsertInventoryDay(
                eq("TICKET_001~adult~2026-06-21~default"),
                eq("TICKET_001"),
                eq("adult"),
                eq(LocalDate.parse("2026-06-21")),
                isNull(),
                eq(7000L),
                eq(50),
                eq(0),
                eq(0),
                eq(5),
                eq("published"),
                eq("onSale"),
                isNull(),
                eq("运营A"),
                any(OffsetDateTime.class)
        );
    }

    @Test
    void updateInventoryBatchCreateShouldFallBackToSynthesizedDefaults() {
        when(mapper.findProductRowByIdentity("TICKET_001"))
                .thenReturn(productRow("TICKET_001", skuRulesJson("TICKET_001", 6800L)));
        when(mapper.findInventoryRowByNo("TICKET_001~adult~2026-06-21~default")).thenReturn(null);
        when(mapper.upsertInventoryDay(
                eq("TICKET_001~adult~2026-06-21~default"),
                eq("TICKET_001"),
                eq("adult"),
                eq(LocalDate.parse("2026-06-21")),
                isNull(),
                eq(6800L),
                eq(30),
                eq(0),
                eq(0),
                eq(0),
                eq("published"),
                eq("onSale"),
                isNull(),
                eq("运营A"),
                any(OffsetDateTime.class)
        )).thenReturn(1);

        TicketInventoryBatchUpdateResponse response = repository.updateInventoryBatch(new TicketInventoryBatchUpdateRequest(
                List.of(new TicketInventoryBatchUpdateRequest.Item(
                        "TICKET_001~adult~2026-06-21~default",
                        null,
                        "TICKET_001",
                        "TICKET_001",
                        "adult",
                        "2026-06-21",
                        "2026-06-21",
                        null,
                        null,
                        30,
                        null,
                        null,
                        null,
                        null,
                        null
                )),
                "运营A"
        ));

        assertThat(response.updatedCount()).isEqualTo(1);
        assertThat(response.skippedCount()).isZero();
        verify(mapper).upsertInventoryDay(
                eq("TICKET_001~adult~2026-06-21~default"),
                eq("TICKET_001"),
                eq("adult"),
                eq(LocalDate.parse("2026-06-21")),
                isNull(),
                eq(6800L),
                eq(30),
                eq(0),
                eq(0),
                eq(0),
                eq("published"),
                eq("onSale"),
                isNull(),
                eq("运营A"),
                any(OffsetDateTime.class)
        );
    }

    private TicketProductRow productRow(String productCode, String skuRules) {
        return productRow(productCode, "singleDay", "ticket", "TICKET_VOUCHER", skuRules);
    }

    private TicketProductUpsertRequest ticketProductRequest(String productType) {
        return ticketProductRequest(productType, "TICKET_VOUCHER");
    }

    private TicketProductUpsertRequest comboProductRequest(
            Integer packagePersonCount,
            String packageComposition,
            String dayMode
    ) {
        return new TicketProductUpsertRequest(
                "HKP-PKG-SUMMER-PC-SAME",
                "暑期亲子票(当日)",
                "成人×1,儿童×1",
                "combo",
                "combo",
                "暑期套餐",
                "dateOnly",
                "limited",
                "TICKET_VOUCHER",
                true,
                List.of("travelerName", "travelerIdCard", "travelerPhone"),
                "singleTraveler",
                List.of("ID_CARD", "QR_CODE"),
                List.of("ID_CARD", "QR_CODE"),
                null,
                Map.of(),
                List.of(),
                List.of("暑期", "亲子"),
                null,
                29900L,
                47000L,
                "daily",
                null,
                null,
                "00:00",
                "16:00",
                null,
                null,
                List.of(),
                "10:00-16:00",
                "乐园主入口",
                "400-668-2026",
                "按购票规则入园",
                "按票务规则退改",
                false,
                null,
                List.of(),
                List.of(),
                List.of("ID_CARD", "QR_CODE"),
                true,
                false,
                true,
                List.of(),
                List.of(new com.example.hellokitty.adminconfig.dto.ticket.TicketProductView.SkuRule(
                        "HKP-PKG-SUMMER-PC-SAME_standard",
                        "HKP-PKG-SUMMER-PC-SAME",
                        "HKP-PKG-SUMMER-PC-SAME_standard",
                        "暑期亲子票(当日)",
                        "亲子",
                        29900L,
                        47000L,
                        1,
                        4,
                        "singleTraveler",
                        List.of("adult", "child"),
                        List.of("travelerName", "travelerIdCard", "travelerPhone"),
                        true,
                        true,
                        "按票务规则购买",
                        "idCard",
                        "PST20240911970231",
                        true,
                        "按乐园票务退改规则处理",
                        packagePersonCount,
                        packageComposition,
                        dayMode
                )),
                "draft",
                List.of("miniProgram"),
                null,
                null,
                "tester"
        );
    }

    private TicketProductUpsertRequest ticketProductRequest(String productType, String fulfillmentType) {
        return ticketProductRequest(
                productType,
                "mascot".equals(productType) ? "mascot" : "ticket",
                "mascot".equals(productType) ? "见面会" : "标准门票",
                fulfillmentType
        );
    }

    private TicketProductUpsertRequest ticketProductRequest(
            String productType,
            String categorySection,
            String classifyName,
            String fulfillmentType
    ) {
        return new TicketProductUpsertRequest(
                "HKP_TICKET_TYPE_001",
                "doubleDay".equals(productType) ? "双日票" : ("mascot".equals(productType) ? "见面会" : "当日票"),
                "票务商品类型保存测试",
                productType,
                categorySection,
                classifyName,
                "dateOnly",
                "limited",
                fulfillmentType,
                true,
                List.of("name", "mobile", "certificateNo"),
                "perTicket",
                List.of("ticketCode", "idCard"),
                List.of("ticketCode", "idCard"),
                null,
                Map.of(),
                List.of(),
                List.of(productType),
                "doubleDay".equals(productType) ? "双日票" : "当日票",
                6800L,
                6800L,
                "daily",
                null,
                null,
                "00:00",
                "16:00",
                null,
                null,
                List.of(),
                "10:00-16:00",
                "乐园主入口",
                "400-668-2026",
                "按购票规则入园",
                "按票务规则退改",
                false,
                null,
                List.of(),
                List.of(),
                List.of("ticketCode", "idCard"),
                true,
                false,
                true,
                List.of(),
                List.of(),
                "draft",
                List.of("miniProgram"),
                null,
                null,
                "tester"
        );
    }

    private TicketProductRow productRow(
            String productCode,
            String productType,
            String categorySection,
            String fulfillmentType,
            String skuRules
    ) {
        return productRow(productCode, productType, categorySection, fulfillmentType, skuRules, "published");
    }

    private TicketProductRow productRow(
            String productCode,
            String productType,
            String categorySection,
            String fulfillmentType,
            String skuRules,
            String publishStatus
    ) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-21T02:40:00+08:00");
        return new TicketProductRow(
                productCode,
                productCode,
                1,
                productCode + "标题",
                "副标题",
                productType,
                categorySection,
                "combo".equals(productType) || "combo".equals(categorySection) ? "暑期套餐"
                        : ("fastPass".equals(productType) || "fastPass".equals(categorySection) ? "快速通"
                        : ("mascot".equals(productType) || "mascot".equals(categorySection) ? "见面会"
                        : (("annualPass".equals(productType) || "annualCard".equals(categorySection)) ? "年卡" : "标准门票"))),
                "single",
                "daily",
                fulfillmentType,
                true,
                "[\"name\",\"mobile\",\"certificateNo\"]",
                "perTicket",
                "[\"ticketCode\",\"idCard\"]",
                "[\"ticketCode\",\"idCard\"]",
                "说明",
                "{}",
                "[]",
                "[]",
                null,
                5800L,
                7800L,
                "daily",
                now.minusDays(1),
                now.plusDays(30),
                "08:30",
                "17:30",
                LocalDate.parse("2026-06-01"),
                LocalDate.parse("2026-07-31"),
                "[]",
                "08:30-17:30",
                "上海",
                "021-12345678",
                "说明",
                "支持退",
                false,
                null,
                "[]",
                "[]",
                "[]",
                false,
                false,
                false,
                "[]",
                "[]",
                skuRules,
                publishStatus,
                "[\"miniProgram\"]",
                now.minusDays(1),
                now.plusDays(30),
                "tester",
                now
        );
    }

    private TicketInventoryRow inventoryRow(
            String productCode,
            String skuId,
            String date,
            long price,
            int availableStock,
            String saleStatus,
            String restrictionReason
    ) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-21T02:41:00+08:00");
        return new TicketInventoryRow(
                productCode + "-" + skuId,
                productCode + "~" + skuId + "~" + date + "~default",
                productCode,
                skuId,
                LocalDate.parse(date),
                null,
                price,
                availableStock,
                0,
                0,
                0,
                "published",
                saleStatus,
                restrictionReason,
                "tester",
                now
        );
    }

    private String skuRulesJson(String productCode, long... prices) {
        if (prices.length == 1) {
            return """
                    [{"id":"adult","productId":"%s","variantCode":"adult","name":"成人票","audience":"adult","basePrice":%d,"marketPrice":%d,"minQuantity":1,"maxQuantity":5,"travelerSlotMode":"perTicket","travelerRoles":["adult"],"requiredFields":[],"mobileRequired":false,"certificateRequired":false,"qualificationRule":null,"verificationMethod":"ticketCode","offlineIdentityRequired":false,"refundRule":"支持退"}]
                    """.formatted(productCode, prices[0], prices[0]);
        }
        return """
                [{"id":"adult","productId":"%s","variantCode":"adult","name":"成人票","audience":"adult","basePrice":%d,"marketPrice":%d,"minQuantity":1,"maxQuantity":5,"travelerSlotMode":"perTicket","travelerRoles":["adult"],"requiredFields":[],"mobileRequired":false,"certificateRequired":false,"qualificationRule":null,"verificationMethod":"ticketCode","offlineIdentityRequired":false,"refundRule":"支持退"},
                 {"id":"child","productId":"%s","variantCode":"child","name":"儿童票","audience":"child","basePrice":%d,"marketPrice":%d,"minQuantity":1,"maxQuantity":5,"travelerSlotMode":"perTicket","travelerRoles":["child"],"requiredFields":[],"mobileRequired":false,"certificateRequired":false,"qualificationRule":null,"verificationMethod":"ticketCode","offlineIdentityRequired":false,"refundRule":"支持退"}]
                """.formatted(productCode, prices[0], prices[0], productCode, prices[1], prices[1]);
    }
}
