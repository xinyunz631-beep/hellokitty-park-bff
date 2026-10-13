package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.client.AdminOrderClient;
import com.example.hellokitty.adminconfig.dto.order.OrderSensitiveInfoRevealView;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.AftersaleRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.LogisticsRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderItemRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.PackageFulfillmentRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.TicketFulfillmentHint;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.TicketFulfillmentUsage;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderRiskRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderListSummaryRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.CouponSnapshotRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.ReconciliationExportTaskRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.ReviewRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.WorkbenchSummaryRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.WorkbenchTodoRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage.StoredExport;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderRefundRequest;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderAdminRepositoryTest {

    private static final String HKP_ADMIN_OPERATOR = "HKP_ACC_ADMIN_UAT/admin";

    private final OrderAdminMapper mapper = mock(OrderAdminMapper.class);

    private final AdminOrderClient orderClient = mock(AdminOrderClient.class);

    private final AdminExportTaskDispatcher exportTaskDispatcher = mock(AdminExportTaskDispatcher.class);

    private final AdminExportFileStorage exportFileStorage = mock(AdminExportFileStorage.class);

    private final TicketAdminRepository ticketAdminRepository = mock(TicketAdminRepository.class);

    private final OrderAdminRepository repository = new OrderAdminRepository(
            mapper,
            orderClient,
            exportTaskDispatcher,
            exportFileStorage,
            ticketAdminRepository,
            new ObjectMapper()
    );

    @Test
    void orderMapsRefundSnapshotAndAmount() {
        when(mapper.findOrderByIdentity("ORD-REF")).thenReturn(orderRow(
                "REFUNDING",
                "refunding",
                "refunding",
                "PROCESSING",
                8800L,
                "RF-1",
                "PAY-RF-1"
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of());

        Map<String, Object> response = repository.order("ORD-REF");

        @SuppressWarnings("unchecked")
        Map<String, Object> amount = (Map<String, Object>) response.get("amount");
        @SuppressWarnings("unchecked")
        Map<String, Object> paymentSnapshot = (Map<String, Object>) response.get("paymentSnapshot");
        @SuppressWarnings("unchecked")
        List<String> riskFlags = (List<String>) response.get("riskFlags");
        assertThat(response.get("orderStatus")).isEqualTo("refunding");
        assertThat(response.get("paymentStatus")).isEqualTo("refunding");
        assertThat(amount.get("paidAmount")).isEqualTo(10000L);
        assertThat(amount.get("refundAmount")).isEqualTo(8800L);
        assertThat(paymentSnapshot.get("paymentNo")).isEqualTo("PAY-1");
        assertThat(paymentSnapshot.get("transactionNo")).isEqualTo("4200003140202607169036357052");
        assertThat(paymentSnapshot.get("refundNo")).isEqualTo("PAY-RF-1");
        assertThat(paymentSnapshot.get("refundChannel")).isEqualTo("微信支付");
        assertThat(paymentSnapshot.get("refundStatus")).isEqualTo("processing");
        assertThat(riskFlags).contains("退款中");
    }

    @Test
    void orderMapsSettledPartialRefundAsPartRefunded() {
        when(mapper.findOrderByIdentity("ORD-PART")).thenReturn(orderRow(
                "PART_REFUNDED",
                "partRefunded",
                "paid",
                "PART_REFUNDED",
                1L,
                "RF-PART-1",
                "PAY-RF-PART-1"
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of());

        Map<String, Object> response = repository.order("ORD-PART");

        @SuppressWarnings("unchecked")
        Map<String, Object> paymentSnapshot = (Map<String, Object>) response.get("paymentSnapshot");
        @SuppressWarnings("unchecked")
        List<String> riskFlags = (List<String>) response.get("riskFlags");
        assertThat(response.get("orderStatus")).isEqualTo("partRefunded");
        assertThat(response.get("orderStatusDisplay")).isEqualTo("部分退款");
        assertThat(response.get("paymentStatus")).isEqualTo("paid");
        assertThat(paymentSnapshot.get("refundStatus")).isEqualTo("partRefunded");
        assertThat(riskFlags).doesNotContain("退款中");
    }

    @Test
    void orderShouldPreferActiveRiskFlagsFromRiskTable() {
        when(mapper.findOrderByIdentity("ORD-RISK")).thenReturn(orderRow(
                "WAIT_USE",
                "fulfilling",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of());
        when(mapper.findActiveOrderRiskByOrderNo("ORD-1")).thenReturn(orderRiskRow("pending"));

        Map<String, Object> response = repository.order("ORD-RISK");

        @SuppressWarnings("unchecked")
        List<String> riskFlags = (List<String>) response.get("riskFlags");
        assertThat(riskFlags).contains("高风险", "高额退款风险");
    }

    @Test
    void orderMapsMemberProfilePhoneSeparatelyFromContactPhone() {
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null,
                "MBR-001",
                "张信云",
                "15366055126",
                "张信云",
                "13451896732"
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of());

        Map<String, Object> response = repository.order("ORD-1");

        assertThat(response.get("memberNo")).isEqualTo("MBR-001");
        assertThat(response.get("memberName")).isEqualTo("张信云");
        assertThat(response.get("memberPhone")).isEqualTo("153****5126");
        assertThat(response.get("contactName")).isEqualTo("张信云");
        assertThat(response.get("contactPhone")).isEqualTo("134****6732");
    }

    @Test
    void orderMasksTicketIdentityAndAllNestedContextSensitiveValues() throws Exception {
        String mainlandId = "33010619900101123x";
        String legacyId = "330106900101123";
        String passport = "P12345678";
        String attributes = """
                {
                  "skuName": "亲子票 13800138000",
                  "giftText": "备注 330106900101123",
                  "cardNo": "33010619900101123x",
                  "travelers": [{
                    "travelerPhone": "13900139000",
                    "cardNo": "P12345678",
                    "holder": {"holderPhone": "7654321", "certificateNo": "G87654321"}
                  }],
                  "serialized": "{\\\"holderPhone\\\":\\\"13700137000\\\",\\\"holderIdCard\\\":\\\"320106199202022222\\\"}"
                }
                """;
        when(mapper.findOrderByIdentity("TKT-HKP-001")).thenReturn(ticketOrderRow(
                "TKT-HKP-001",
                "{}",
                "15366055126",
                "13451896732",
                "联系 13600136000 / 330106900101123"
        ));
        when(mapper.findOrderItems("TKT-HKP-001")).thenReturn(List.of(ticketItem(
                "ITEM-HKP-001",
                "票名 13500135000",
                attributes
        )));

        Map<String, Object> response = repository.order("TKT-HKP-001");
        String serialized = new ObjectMapper().writeValueAsString(response);

        assertThat(response.get("memberPhone")).isEqualTo("153****5126");
        assertThat(response.get("contactPhone")).isEqualTo("134****6732");
        assertThat(response.get("ticketIdCardMasked")).isEqualTo("330***********123X");
        assertThat(serialized)
                .doesNotContain(mainlandId, mainlandId.toUpperCase(), legacyId, passport)
                .doesNotContain("13800138000", "13900139000", "7654321", "13700137000")
                .doesNotContain("13600136000", "13500135000", "320106199202022222")
                .contains("153****5126", "134****6732", "7*****1", "P1*****78");
    }

    @Test
    void revealSensitiveInfoReturnsOnlyRequestedRawValue() {
        when(mapper.findOrderByIdentity("TKT-HKP-002")).thenReturn(ticketOrderRow(
                "TKT-HKP-002",
                "{}",
                "15366055126",
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-002")).thenReturn(List.of(ticketItem(
                "ITEM-HKP-002",
                "标准票",
                "{\"cardNo\":\"33010619900101123X\"}"
        )));

        OrderSensitiveInfoRevealView memberPhone = repository.revealSensitiveInfo(
                "TKT-HKP-002",
                "memberPhone"
        );
        OrderSensitiveInfoRevealView contactPhone = repository.revealSensitiveInfo(
                "TKT-HKP-002",
                "contactPhone"
        );
        OrderSensitiveInfoRevealView ticketIdCard = repository.revealSensitiveInfo(
                "TKT-HKP-002",
                "ticketIdCard"
        );

        assertThat(memberPhone).isEqualTo(new OrderSensitiveInfoRevealView("memberPhone", "15366055126"));
        assertThat(contactPhone).isEqualTo(new OrderSensitiveInfoRevealView("contactPhone", "13451896732"));
        assertThat(ticketIdCard).isEqualTo(new OrderSensitiveInfoRevealView("ticketIdCard", "33010619900101123X"));
    }

    @Test
    void revealTicketIdCardUsesFirstTravelerIdToken() {
        when(mapper.findOrderByIdentity("TKT-HKP-003")).thenReturn(ticketOrderRow(
                "TKT-HKP-003",
                "{}",
                null,
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-003")).thenReturn(List.of(ticketItem(
                "ITEM-HKP-003",
                "标准票",
                "{\"travelerIds\":\"33010619900101123X,320106199202022222\"}"
        )));

        OrderSensitiveInfoRevealView response = repository.revealSensitiveInfo(
                "TKT-HKP-003",
                "ticketIdCard"
        );

        assertThat(response.value()).isEqualTo("33010619900101123X");
    }

    @Test
    void revealTicketIdCardReadsTravelersCardNo() {
        when(mapper.findOrderByIdentity("TKT-HKP-003A")).thenReturn(ticketOrderRow(
                "TKT-HKP-003A",
                "{}",
                null,
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-003A")).thenReturn(List.of(ticketItem(
                "ITEM-HKP-003A",
                "标准票",
                "{\"travelers\":[{\"name\":\"张三\",\"cardNo\":\"P12345678\"}]}"
        )));

        OrderSensitiveInfoRevealView response = repository.revealSensitiveInfo(
                "TKT-HKP-003A",
                "ticketIdCard"
        );

        assertThat(response.value()).isEqualTo("P12345678");
    }

    @Test
    void revealTicketIdCardPrefersOrderContextCardNo() {
        when(mapper.findOrderByIdentity("TKT-HKP-003B")).thenReturn(ticketOrderRow(
                "TKT-HKP-003B",
                "{\"cardNo\":\"33010619900101123X\"}",
                null,
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-003B")).thenReturn(List.of(ticketItem(
                "ITEM-HKP-003B",
                "标准票",
                "{\"cardNo\":\"320106199202022222\"}"
        )));

        OrderSensitiveInfoRevealView response = repository.revealSensitiveInfo(
                "TKT-HKP-003B",
                "ticketIdCard"
        );

        assertThat(response.value()).isEqualTo("33010619900101123X");
    }

    @Test
    void revealTicketIdCardExtractsSingleTokenFromTravelerSummary() {
        when(mapper.findOrderByIdentity("TKT-HKP-004")).thenReturn(ticketOrderRow(
                "TKT-HKP-004",
                "{\"travelerSummary\":\"张三/13800138000/33010619900101123X/成人\"}",
                null,
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-004")).thenReturn(List.of());

        OrderSensitiveInfoRevealView response = repository.revealSensitiveInfo(
                "TKT-HKP-004",
                "ticketIdCard"
        );

        assertThat(response.value()).isEqualTo("33010619900101123X");
    }

    @Test
    void orderUsesAnnualCardIdentityBeforeMemberProfileAndMasksIt() {
        when(mapper.findOrderByIdentity("TKT-HKP-005")).thenReturn(ticketOrderRow(
                "TKT-HKP-005",
                "{}",
                null,
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-005")).thenReturn(List.of());
        when(mapper.findOrderAnnualCardIdCard("TKT-HKP-005")).thenReturn("P12345678");
        when(mapper.findOrderMemberIdCard("TKT-HKP-005")).thenReturn("330106900101123");

        Map<String, Object> response = repository.order("TKT-HKP-005");

        assertThat(response.get("ticketIdCardMasked")).isEqualTo("P1*****78");
        verify(mapper, never()).findOrderMemberIdCard("TKT-HKP-005");
    }

    @Test
    void revealTicketIdCardIgnoresUnrelatedNestedIdentityFields() {
        when(mapper.findOrderByIdentity("TKT-HKP-005A")).thenReturn(ticketOrderRow(
                "TKT-HKP-005A",
                "{\"payer\":{\"idNo\":\"33010619900101123X\"}}",
                null,
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-005A")).thenReturn(List.of(ticketItem(
                "ITEM-HKP-005A",
                "标准票",
                "{\"invoice\":{\"certificateNo\":\"320106199202022222\"},"
                        + "\"travelers\":[{\"name\":\"张三\",\"payer\":{\"idNo\":\"310106199303033333\"}}]}"
        )));
        when(mapper.findOrderAnnualCardIdCard("TKT-HKP-005A")).thenReturn("P12345678");
        when(mapper.findOrderMemberIdCard("TKT-HKP-005A")).thenReturn("330106900101123");

        OrderSensitiveInfoRevealView response = repository.revealSensitiveInfo(
                "TKT-HKP-005A",
                "ticketIdCard"
        );

        assertThat(response.value()).isEqualTo("P12345678");
        verify(mapper, never()).findOrderMemberIdCard("TKT-HKP-005A");
    }

    @Test
    void orderMasksLegacyMemberProfileIdentityFallback() {
        when(mapper.findOrderByIdentity("TKT-HKP-006")).thenReturn(ticketOrderRow(
                "TKT-HKP-006",
                "{}",
                null,
                "13451896732",
                ""
        ));
        when(mapper.findOrderItems("TKT-HKP-006")).thenReturn(List.of());
        when(mapper.findOrderMemberIdCard("TKT-HKP-006")).thenReturn("330106900101123");

        Map<String, Object> response = repository.order("TKT-HKP-006");

        assertThat(response.get("ticketIdCardMasked")).isEqualTo("330********1123");
    }

    @Test
    void orderRejectsRoleScopeOutsideOrderBusinessType() {
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));

        assertThatThrownBy(() -> repository.order("ORD-1", List.of("ticket")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AUTH_ACCESS_DENIED");
    }

    @Test
    void revealSensitiveInfoAllowsHotelPhoneFields() {
        when(mapper.findOrderByIdentity("HTL-HKP-001")).thenReturn(hotelOrderRow(
                "HTL-HKP-001",
                "15366055126",
                "13451896732"
        ));

        OrderSensitiveInfoRevealView memberPhone = repository.revealSensitiveInfo(
                "HTL-HKP-001",
                "memberPhone"
        );
        OrderSensitiveInfoRevealView contactPhone = repository.revealSensitiveInfo(
                "HTL-HKP-001",
                "contactPhone"
        );

        assertThat(memberPhone).isEqualTo(new OrderSensitiveInfoRevealView("memberPhone", "15366055126"));
        assertThat(contactPhone).isEqualTo(new OrderSensitiveInfoRevealView("contactPhone", "13451896732"));
        verify(mapper, never()).findOrderItems(anyString());
    }

    @Test
    void ordersAppliesMinuteRangeToMapper() {
        when(mapper.countOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), isNull())).thenReturn(0L);
        when(mapper.findOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), eq(20), eq(0), isNull())).thenReturn(List.of());

        repository.orders(null, null, null, null, null, "2026-06-10 09:00", "2026-06-10 09:30", 1, 20);

        ArgumentCaptor<OffsetDateTime> startCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> endCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(mapper).countOrders(isNull(), isNull(), isNull(), isNull(), isNull(), startCaptor.capture(), endCaptor.capture(), isNull());
        assertThat(startCaptor.getValue()).isEqualTo(OffsetDateTime.parse("2026-06-10T09:00:00+08:00"));
        assertThat(endCaptor.getValue()).isEqualTo(OffsetDateTime.parse("2026-06-10T09:31:00+08:00"));
    }

    @Test
    void ordersShouldReturnSummaryForWholeFilteredResult() {
        when(mapper.countOrders(eq("HKP"), eq("ticket"), isNull(), eq(List.of("paid")), eq("miniProgram"), any(), any(), isNull())).thenReturn(12L);
        when(mapper.findOrders(eq("HKP"), eq("ticket"), isNull(), eq(List.of("paid")), eq("miniProgram"), any(), any(), eq(10), eq(0), isNull())).thenReturn(List.of());
        when(mapper.orderListSummary(eq("HKP"), eq("ticket"), isNull(), eq(List.of("paid")), eq("miniProgram"), any(), any(), isNull()))
                .thenReturn(new OrderListSummaryRow(12L, 4800L, 2L, 5L, 3L));

        var response = repository.orders("HKP", "ticket", null, "paid", "miniProgram", "2026-07-08 00:00", "2026-07-08 23:59", 1, 10);

        assertThat(response.total()).isEqualTo(12L);
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.pageSize()).isEqualTo(10);
        assertThat(response.summary().orderCount()).isEqualTo(12L);
        assertThat(response.summary().paidAmountCent()).isEqualTo(4800L);
        assertThat(response.summary().refundingCount()).isEqualTo(2L);
        assertThat(response.summary().riskCount()).isEqualTo(5L);
        assertThat(response.summary().fulfilledCount()).isEqualTo(3L);
        verify(mapper).orderListSummary(eq("HKP"), eq("ticket"), isNull(), eq(List.of("paid")), eq("miniProgram"), any(), any(), isNull());
    }

    @Test
    void ordersPassesProductTypeToCountListAndSummary() {
        when(mapper.countOrders(isNull(), isNull(), eq("fastPass"), isNull(), isNull(), any(), any(), isNull()))
                .thenReturn(0L);
        when(mapper.findOrders(isNull(), isNull(), eq("fastPass"), isNull(), isNull(), any(), any(), eq(20), eq(0), isNull()))
                .thenReturn(List.of());

        repository.orders(null, null, "fastPass", null, null, null, null, 1, 20);

        verify(mapper).countOrders(isNull(), isNull(), eq("fastPass"), isNull(), isNull(), any(), any(), isNull());
        verify(mapper).findOrders(isNull(), isNull(), eq("fastPass"), isNull(), isNull(), any(), any(), eq(20), eq(0), isNull());
        verify(mapper).orderListSummary(isNull(), isNull(), eq("fastPass"), isNull(), isNull(), any(), any(), isNull());
    }

    @Test
    void ordersAcceptsEverySupportedProductType() {
        for (String productType : List.of(
                "singleDay", "sameDay", "doubleDay", "annualPass", "monthPass", "activityPass",
                "multiUseCard", "fastPass", "mascot", "combo", "night", "channel"
        )) {
            repository.orders(null, null, productType, null, null, null, null, 1, 20);
        }
    }

    @Test
    void ordersRejectsUnsupportedProductType() {
        assertThatThrownBy(() -> repository.orders(null, null, "dayPass", null, null, null, null, 1, 20))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_PRODUCT_TYPE_INVALID");
    }

    @Test
    void ordersTreatsAllProductTypeAsNoFilter() {
        repository.orders(null, null, "all", null, null, null, null, 1, 20);

        verify(mapper).countOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), isNull());
    }

    @Test
    void ordersDefaultsToRecentSevenDayWindow() {
        when(mapper.countOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), isNull())).thenReturn(0L);
        when(mapper.findOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), eq(20), eq(0), isNull())).thenReturn(List.of());

        repository.orders(null, null, null, null, null, null, null, 1, 20);

        ArgumentCaptor<OffsetDateTime> startCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> endCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(mapper).countOrders(isNull(), isNull(), isNull(), isNull(), isNull(), startCaptor.capture(), endCaptor.capture(), isNull());
        assertThat(Duration.between(startCaptor.getValue(), endCaptor.getValue()))
                .isEqualTo(Duration.ofDays(7).plusMinutes(1));
    }

    @Test
    void ordersPassesRoleLimitedBusinessTypesToMapper() {
        when(mapper.countOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), eq(List.of("hotel")))).thenReturn(0L);
        when(mapper.findOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), eq(20), eq(0), eq(List.of("hotel")))).thenReturn(List.of());

        repository.orders(null, null, null, null, null, null, null, 1, 20, List.of("hotel"));

        verify(mapper).countOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), eq(List.of("hotel")));
        verify(mapper).findOrders(isNull(), isNull(), isNull(), isNull(), isNull(), any(), any(), eq(20), eq(0), eq(List.of("hotel")));
    }

    @Test
    void ordersRejectsInvalidTimeRange() {
        assertThatThrownBy(() -> repository.orders(null, null, null, null, null, "2026-06-10 10:00", "2026-06-10 09:59", 1, 20))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_TIME_RANGE_INVALID");
    }

    @Test
    void ordersAllowsOneYearTimeRange() {
        repository.orders(null, null, null, null, null, "2025-07-16 00:00", "2026-07-16 00:00", 1, 20);

        verify(mapper).countOrders(isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(OffsetDateTime.parse("2025-07-16T00:00:00+08:00")),
                eq(OffsetDateTime.parse("2026-07-16T00:01:00+08:00")), isNull());
    }

    @Test
    void ordersRejectsTimeRangeLongerThanOneYear() {
        assertThatThrownBy(() -> repository.orders(null, null, null, null, null, "2025-07-16 00:00", "2026-07-16 00:01", 1, 20))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_TIME_RANGE_TOO_LARGE");
    }

    @Test
    void auditAftersaleRejectsAmountOverflow() {
        when(mapper.findAftersaleByIdentity("AS-1")).thenReturn(aftersaleRow(
                "{\"requestedAmount\":100,\"requestedQuantity\":1}"
        ));

        assertThatThrownBy(() -> repository.auditAftersale("AS-1", Map.of(
                "aftersaleStatus", "approved",
                "approvedAmount", 200,
                "approvedQuantity", 1,
                "remark", "同意退款"
        ), HKP_ADMIN_OPERATOR))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_AMOUNT_INVALID");

        verify(mapper, never()).updateAftersale(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void auditAftersaleWrapsOrderRefundFeignBusinessFailure() {
        when(mapper.findAftersaleByIdentity("AS-1")).thenReturn(aftersaleRow(
                "{\"requestedAmount\":100,\"requestedQuantity\":1}"
        ));
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(orderClient.refund(eq("ORD-1"), eq("member-openid-001"), eq("ADMIN"), eq(HKP_ADMIN_OPERATOR), any()))
                .thenThrow(feignBadRequest("""
                        {"success":false,"code":"ORDER_REFUND_NOT_ALLOWED","message":"当前订单状态不允许退款"}
                        """));

        assertThatThrownBy(() -> repository.auditAftersale("AS-1", Map.of(
                "aftersaleStatus", "approved",
                "approvedAmount", 100,
                "approvedQuantity", 1,
                "remark", "同意退款"
        ), HKP_ADMIN_OPERATOR))
                .isInstanceOf(BizException.class)
                .satisfies(exception -> {
                    BizException bizException = (BizException) exception;
                    assertThat(bizException.code()).isEqualTo("ADMIN_ORDER_REFUND_FAILED");
                    assertThat(bizException.getMessage()).contains("当前订单状态不允许退款");
                });

        verify(mapper, never()).updateAftersale(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void auditAftersaleUnwrapsCircuitBreakerFeignFailure() {
        when(mapper.findAftersaleByIdentity("AS-1")).thenReturn(aftersaleRow(
                "{\"requestedAmount\":1,\"requestedQuantity\":1,\"refundItems\":[{\"lineNo\":\"PKG_ITEM_DINING_1\",\"quantity\":1}]}"
        ));
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "WAIT_USE",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(orderClient.refund(eq("ORD-1"), eq("member-openid-001"), eq("ADMIN"), eq(HKP_ADMIN_OPERATOR), any()))
                .thenThrow(new NoFallbackAvailableException(
                        "No fallback available.",
                        feignBadRequest("""
                                {"success":false,"code":"ORDER_REFUND_ITEM_INVALID","message":"套餐子项当前不可退：餐饮家庭套餐（城堡餐厅）"}
                                """)
                ));

        assertThatThrownBy(() -> repository.auditAftersale("AS-1", Map.of(
                "aftersaleStatus", "approved",
                "approvedAmount", 1,
                "approvedQuantity", 1,
                "remark", "同意退款"
        ), HKP_ADMIN_OPERATOR))
                .isInstanceOf(BizException.class)
                .satisfies(exception -> {
                    BizException bizException = (BizException) exception;
                    assertThat(bizException.code()).isEqualTo("ADMIN_ORDER_REFUND_FAILED");
                    assertThat(bizException.getMessage()).contains("套餐子项当前不可退");
                });

        verify(mapper, never()).updateAftersale(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void manualRefundForTicketShouldCreateApplicationViaOrderService() {
        when(mapper.findOrderByIdentity("TKT-MANUAL-1")).thenReturn(ticketOrderRow(
                "TKT-MANUAL-1",
                "{}",
                "13800000000",
                "13800000000",
                ""
        ));
        when(orderClient.createRefundApplication(
                eq("TKT-MANUAL-1"),
                eq("member-openid-ticket-001"),
                eq("admin-manual-refund"),
                any(OrderRefundRequest.class)
        )).thenReturn(ApiResponse.ok(Map.of(
                "orderNo", "TKT-MANUAL-1",
                "operation", "REFUND_APPLY",
                "status", "PENDING_REVIEW",
                "message", "退款申请已提交，等待后台审核",
                "data", Map.of(
                        "refundAmountCent", 10000L,
                        "aftersale", Map.of(
                                "recordId", "AFTERSALE_TICKET_ADMIN_001",
                                "aftersaleStatus", "pendingReview"
                        )
                )
        )));
        when(mapper.findAftersaleByIdentity("AFTERSALE_TICKET_ADMIN_001")).thenReturn(new AftersaleRow(
                "AFTERSALE_TICKET_ADMIN_001",
                "TKT-MANUAL-1",
                "ticket",
                "refund",
                "pendingReview",
                "{\"requestedAmount\":10000,\"aftersaleStatus\":\"pendingReview\",\"refundSource\":\"ADMIN\"}",
                "admin",
                OffsetDateTime.parse("2026-07-24T12:00:00+08:00"),
                OffsetDateTime.parse("2026-07-24T13:00:00+08:00"),
                OffsetDateTime.parse("2026-07-24T11:00:00+08:00"),
                "测试会员",
                "13800000000",
                null
        ));

        Map<String, Object> response = repository.manualRefund("TKT-MANUAL-1", Map.of(
                "amountCent", 10000,
                "reason", "后台发起门票退单"
        ));

        assertThat(response.get("aftersaleNo")).isEqualTo("AFTERSALE_TICKET_ADMIN_001");
        assertThat(response.get("aftersaleStatus")).isEqualTo("pendingReview");
        verify(orderClient).createRefundApplication(
                eq("TKT-MANUAL-1"),
                eq("member-openid-ticket-001"),
                eq("admin-manual-refund"),
                any(OrderRefundRequest.class)
        );
        verify(mapper, never()).insertAftersale(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void auditAftersalePersistsZhiyoubaoWarningWhenPaymentRefundContinues() {
        AftersaleRow aftersale = aftersaleRow("{\"requestedAmount\":10000,\"requestedQuantity\":1}");
        when(mapper.findAftersaleByIdentity("AS-1")).thenReturn(aftersale, aftersale);
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "WAIT_USE",
                "fulfilling",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(orderClient.refund(eq("ORD-1"), eq("member-openid-001"), eq("ADMIN"), eq(HKP_ADMIN_OPERATOR), any()))
                .thenReturn(ApiResponse.ok(Map.of(
                        "orderNo", "ORD-1",
                        "operation", "REFUND",
                        "status", "REFUNDED",
                        "message", "支付退款已处理，智游宝退票失败待人工处理",
                        "data", Map.of(
                                "refundNo", "RF-HKP-001",
                                "payRefund", Map.of(
                                        "payRefundNo", "PFR-HKP-001",
                                        "refundStatus", "SUCCESS"
                                ),
                                "thirdpartyCompensationRequired", true,
                                "thirdpartyRefundWarning", "智游宝退票失败，支付退款已继续；请人工处理智游宝退票"
                        )
                )));
        when(mapper.updateAftersale(eq("AS-1"), eq("completed"), anyString(), eq(HKP_ADMIN_OPERATOR), any()))
                .thenReturn(1);

        repository.auditAftersale("AS-1", Map.of(
                "aftersaleStatus", "approved",
                "approvedAmount", 10000,
                "approvedQuantity", 1,
                "remark", "同意退款"
        ), HKP_ADMIN_OPERATOR);

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateAftersale(
                eq("AS-1"),
                eq("completed"),
                payloadCaptor.capture(),
                eq(HKP_ADMIN_OPERATOR),
                any()
        );
        assertThat(payloadCaptor.getValue())
                .contains("\"aftersaleStatus\":\"completed\"")
                .contains("\"operator\":\"" + HKP_ADMIN_OPERATOR + "\"")
                .contains("\"processor\":\"" + HKP_ADMIN_OPERATOR + "\"")
                .contains("\"reviewedBy\":\"" + HKP_ADMIN_OPERATOR + "\"")
                .contains("\"thirdpartyCompensationRequired\":true")
                .contains("\"thirdpartyRefundStatus\":\"pendingCompensation\"")
                .contains("智游宝退票失败，支付退款已继续")
                .contains("智游宝退票待人工处理")
                .contains("PFR-HKP-001")
                .contains("审核通过");
    }

    @Test
    void auditAftersaleRefundsRemainderWhenPriorRefundNoExists() {
        AftersaleRow aftersale = aftersaleRow(
                "{\"requestedAmount\":10000,\"approvedAmount\":10000,\"backendRefundNo\":\"RF-HKP-TICKET\"}"
        );
        when(mapper.findAftersaleByIdentity("AS-1")).thenReturn(aftersale);
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PART_REFUNDED",
                "partRefunded",
                "paid",
                "PART_REFUNDED",
                5800L,
                "RF-HKP-TICKET",
                "PFR-HKP-TICKET"
        ));
        when(orderClient.refund(eq("ORD-1"), eq("member-openid-001"), eq("ADMIN"), eq(HKP_ADMIN_OPERATOR), any()))
                .thenReturn(ApiResponse.ok(Map.of(
                        "orderNo", "ORD-1",
                        "operation", "REFUND",
                        "status", "REFUNDED",
                        "message", "退款成功"
                )));
        when(mapper.updateAftersale(eq("AS-1"), eq("completed"), anyString(), eq(HKP_ADMIN_OPERATOR), any()))
                .thenReturn(1);

        repository.auditAftersale("AS-1", Map.of(
                "aftersaleStatus", "approved",
                "approvedAmount", 10000,
                "remark", "同意退剩余金额"
        ), HKP_ADMIN_OPERATOR);

        ArgumentCaptor<OrderRefundRequest> requestCaptor = ArgumentCaptor.forClass(OrderRefundRequest.class);
        verify(orderClient).refund(
                eq("ORD-1"),
                eq("member-openid-001"),
                eq("ADMIN"),
                eq(HKP_ADMIN_OPERATOR),
                requestCaptor.capture()
        );
        assertThat(requestCaptor.getValue().refundAmountCent()).isEqualTo(4200L);
    }

    @Test
    void aftersalesDisplaysSystemOperatorsInChineseAndKeepsCodes() {
        OffsetDateTime updatedAt = OffsetDateTime.parse("2026-07-16T14:06:20+08:00");
        when(mapper.countAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(1L);
        when(mapper.findAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(20), eq(0)))
                .thenReturn(List.of(new AftersaleRow(
                        "AFTERSALE_HKP_UAT_002",
                        "TKT_HKP_UAT_002",
                        "ticket",
                        "refund",
                        "approved",
                        "{\"processor\":\"zhiyoubao-callback\",\"reviewedBy\":\"zhiyoubao-callback\","
                                + "\"progress\":[{\"action\":\"审核通过\",\"operator\":\"zhiyoubao-callback\"}]}",
                        "zhiyoubao-callback",
                        updatedAt.minusHours(1),
                        updatedAt,
                        updatedAt.minusDays(1),
                        "测试会员",
                        "13800000000",
                        null
                )));

        Map<String, Object> aftersale = repository
                .aftersales(null, null, null, null, null, null, 1, 20)
                .list()
                .get(0);

        assertThat(aftersale)
                .containsEntry("processor", "智游宝回调")
                .containsEntry("processorCode", "zhiyoubao-callback")
                .containsEntry("reviewedBy", "智游宝回调")
                .containsEntry("reviewedByCode", "zhiyoubao-callback");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> progress = (List<Map<String, Object>>) aftersale.get("progress");
        assertThat(progress).singleElement().satisfies(item -> assertThat(item)
                .containsEntry("operator", "智游宝回调")
                .containsEntry("operatorCode", "zhiyoubao-callback"));
    }

    @Test
    void aftersalesPrefersBusinessRefundNoOverInternalAftersaleId() {
        OffsetDateTime updatedAt = OffsetDateTime.parse("2026-08-05T13:47:04+08:00");
        when(mapper.countAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(1L);
        when(mapper.findAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(20), eq(0)))
                .thenReturn(List.of(new AftersaleRow(
                        "AFTERSALE_20260805134704_b304fb70",
                        "TKT2026071509545730385222E",
                        "ticket",
                        "refund",
                        "completed",
                        "{\"reason\":\"智游宝退票回调\",\"backendRefundNo\":\"RFZB31B643DA7B14DB096683925AB0B72BD\"}",
                        "zhiyoubao-callback",
                        updatedAt,
                        updatedAt,
                        updatedAt.minusDays(21),
                        "王璐",
                        "18458258588",
                        "RF20260805134659928RP27TC"
                )));

        Map<String, Object> aftersale = repository
                .aftersales(null, null, null, null, null, null, 1, 20)
                .list()
                .get(0);

        assertThat(aftersale)
                .containsEntry("aftersaleNo", "RF20260805134659928RP27TC")
                .containsEntry("aftersaleRecordId", "AFTERSALE_20260805134704_b304fb70")
                .containsEntry("id", "AFTERSALE_20260805134704_b304fb70")
                .containsEntry("refundNo", "RF20260805134659928RP27TC")
                .containsEntry("orderNo", "TKT2026071509545730385222E");
    }

    @Test
    void aftersalesPendingReviewPrefersPayloadAftersaleNoOverInternalId() {
        OffsetDateTime updatedAt = OffsetDateTime.parse("2026-08-06T09:28:44+08:00");
        when(mapper.countAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(1L);
        when(mapper.findAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(20), eq(0)))
                .thenReturn(List.of(new AftersaleRow(
                        "AFTERSALE_20260806092844_6ca5083a",
                        "TKT202608060003122519J2223",
                        "ticket",
                        "refund",
                        "pendingReview",
                        "{\"reason\":\"用户小程序申请退款\",\"aftersaleNo\":\"RF20260806113528573GU222P\"}",
                        "mini-program",
                        updatedAt,
                        updatedAt,
                        updatedAt.minusHours(9),
                        "刘雨航",
                        "13913310627",
                        null
                )));

        Map<String, Object> aftersale = repository
                .aftersales(null, null, null, null, null, null, 1, 20)
                .list()
                .get(0);

        assertThat(aftersale)
                .containsEntry("aftersaleNo", "RF20260806113528573GU222P")
                .containsEntry("aftersaleRecordId", "AFTERSALE_20260806092844_6ca5083a")
                .containsEntry("id", "AFTERSALE_20260806092844_6ca5083a")
                .containsEntry("aftersaleStatus", "pendingReview");
    }

    @Test
    void aftersalesEnrichesPackagePartialRefundItemTitle() {
        OffsetDateTime updatedAt = OffsetDateTime.parse("2026-08-24T18:11:55+08:00");
        when(mapper.countAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(1L);
        when(mapper.findAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(20), eq(0)))
                .thenReturn(List.of(new AftersaleRow(
                        "RF20260824181155489S7222B",
                        "TKT20260824175222624S7222A",
                        "ticket",
                        "refund",
                        "pendingReview",
                        "{\"requestedAmount\":1,\"approvedAmount\":0,\"packageRefundItems\":[{\"itemNo\":\"PKG_ITEM_TICKET_2\",\"lineNo\":\"PKG_ITEM_TICKET_2\",\"quantity\":1}]}",
                        "admin",
                        updatedAt,
                        updatedAt,
                        updatedAt.minusMinutes(20),
                        "张信云",
                        "15366055126",
                        "RF20260824181155489S7222B"
                )));
        when(mapper.findPackageFulfillments("TKT20260824175222624S7222A")).thenReturn(List.of(
                new PackageFulfillmentRow(
                        "TKT20260824175222624S7222A#PKG_ITEM_TICKET_2",
                        "PKG_ITEM_TICKET_2",
                        "TICKET",
                        "指定日二日门票（2大1小）",
                        1,
                        0,
                        "ZHIYOUBAO",
                        "ZHIYOUBAO",
                        "REFUNDING",
                        null,
                        "{}",
                        updatedAt,
                        updatedAt
                )
        ));

        Map<String, Object> aftersale = repository
                .aftersales(null, null, null, null, null, null, 1, 20)
                .list()
                .get(0);

        assertThat(aftersale)
                .containsEntry("itemTitle", "指定日二日门票（2大1小） x1")
                .containsEntry("requestedQuantity", 1)
                .containsEntry("refundScope", "PARTIAL");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> packageRefundItems = (List<Map<String, Object>>) aftersale.get("packageRefundItems");
        assertThat(packageRefundItems).singleElement().satisfies(item -> assertThat(item)
                .containsEntry("itemNo", "PKG_ITEM_TICKET_2")
                .containsEntry("itemName", "指定日二日门票（2大1小）")
                .containsEntry("itemTypeText", "门票"));
    }

    @Test
    void aftersalesFillsWholePackageItemTitleWhenMiniProgramOmitsItems() {
        OffsetDateTime updatedAt = OffsetDateTime.parse("2026-08-24T18:25:20+08:00");
        when(mapper.countAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(1L);
        when(mapper.findAftersales(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(20), eq(0)))
                .thenReturn(List.of(new AftersaleRow(
                        "RF20260824182520220S7222J",
                        "TKT20260824182502653S7222Z",
                        "ticket",
                        "refund",
                        "pendingReview",
                        "{\"requestedAmount\":1,\"approvedAmount\":0,\"reason\":\"用户小程序申请退款\",\"refundMethod\":\"mini-program\",\"operator\":\"mini-program\"}",
                        "mini-program",
                        updatedAt,
                        updatedAt,
                        updatedAt.minusSeconds(18),
                        "张信云",
                        "15366055126",
                        "RF20260824182520220S7222J"
                )));
        when(mapper.findPackageFulfillments("TKT20260824182502653S7222Z")).thenReturn(List.of(
                packageFulfillmentRow("TKT20260824182502653S7222Z", "PKG_ITEM_DINING_1", "DINING", "餐饮家庭套餐（城堡餐厅）", updatedAt),
                packageFulfillmentRow("TKT20260824182502653S7222Z", "PKG_ITEM_TICKET_2", "TICKET", "指定日二日门票（2大1小）", updatedAt)
        ));

        Map<String, Object> aftersale = repository
                .aftersales(null, null, null, null, null, null, 1, 20)
                .list()
                .get(0);

        assertThat(aftersale)
                .containsEntry("itemTitle", "整单退：餐饮家庭套餐（城堡餐厅） x1 / 指定日二日门票（2大1小） x1")
                .containsEntry("requestedQuantity", 2)
                .containsEntry("refundScope", "WHOLE");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> progress = (List<Map<String, Object>>) aftersale.get("progress");
        assertThat(progress).singleElement().satisfies(item -> assertThat(item)
                .containsEntry("action", "提交退款申请")
                .containsEntry("operator", "小程序"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> packageRefundItems = (List<Map<String, Object>>) aftersale.get("packageRefundItems");
        assertThat(packageRefundItems).hasSize(2);
        assertThat(aftersale.get("refundItems")).isNull();
    }

    @Test
    void auditAftersalePassesPackageRefundItemsToOrderRefund() {
        AftersaleRow aftersale = aftersaleRow(
                "{\"requestedAmount\":1,\"requestedQuantity\":1,\"packageRefundItems\":[{\"itemNo\":\"PKG_ITEM_TICKET_2\",\"quantity\":1}]}"
        );
        when(mapper.findAftersaleByIdentity("AS-1")).thenReturn(aftersale, aftersale);
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "WAIT_USE",
                "waitUse",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(orderClient.refund(eq("ORD-1"), eq("member-openid-001"), eq("ADMIN"), eq(HKP_ADMIN_OPERATOR), any()))
                .thenReturn(ApiResponse.ok(Map.of(
                        "orderNo", "ORD-1",
                        "operation", "REFUND",
                        "status", "PART_REFUNDED",
                        "data", Map.of("refundNo", "RF-HKP-PKG-001")
                )));
        when(mapper.updateAftersale(eq("AS-1"), eq("completed"), anyString(), eq(HKP_ADMIN_OPERATOR), any()))
                .thenReturn(1);

        repository.auditAftersale("AS-1", Map.of(
                "aftersaleStatus", "approved",
                "approvedAmount", 1,
                "approvedQuantity", 1,
                "remark", "同意部分退"
        ), HKP_ADMIN_OPERATOR);

        ArgumentCaptor<OrderRefundRequest> requestCaptor = ArgumentCaptor.forClass(OrderRefundRequest.class);
        verify(orderClient).refund(
                eq("ORD-1"),
                eq("member-openid-001"),
                eq("ADMIN"),
                eq(HKP_ADMIN_OPERATOR),
                requestCaptor.capture()
        );
        assertThat(requestCaptor.getValue().refundItems())
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.lineNo()).isEqualTo("PKG_ITEM_TICKET_2");
                    assertThat(item.quantity()).isEqualTo(1);
                });
    }

    @Test
    void updateLogisticsRequiresExceptionReason() {
        when(mapper.findLogisticsByIdentity("LOG-1")).thenReturn(logisticsRow("pendingShipment", "待发货", "{}"));

        assertThatThrownBy(() -> repository.updateLogistics("LOG-1", Map.of(
                "companyName", "顺丰速运",
                "trackingNumber", "SF202606090001",
                "logisticsStatus", "exception",
                "remark", "物流异常"
        )))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_LOGISTICS_EXCEPTION_REASON_REQUIRED");

        verify(mapper, never()).updateLogistics(anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void updateLogisticsAllowsEmptyTrackingNumber() {
        when(mapper.findLogisticsByIdentity("LOG-1"))
                .thenReturn(logisticsRow("pendingShipment", "待发货", "{}"))
                .thenReturn(logisticsRow("collected", "已揽收", "{\"trackingNumber\":\"\"}"));
        when(mapper.updateLogistics(eq("LOG-1"), eq("collected"), eq("已揽收"), eq(""),
                anyString(), eq("当前用户"), any())).thenReturn(1);

        Map<String, Object> response = repository.updateLogistics("LOG-1", Map.of(
                "companyName", "韵达快递",
                "trackingNumber", "",
                "logisticsStatus", "collected",
                "remark", "先发货后补单号"
        ));

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateLogistics(eq("LOG-1"), eq("collected"), eq("已揽收"), eq(""),
                payloadCaptor.capture(), eq("当前用户"), any());
        assertThat(payloadCaptor.getValue()).contains("\"trackingNumber\":\"\"");
        assertThat(response.get("statusText")).isEqualTo("已揽收");
    }

    @Test
    void updateLogisticsPersistsTrackingNumberAndGeneratedStatusText() {
        when(mapper.findLogisticsByIdentity("LOG-1"))
                .thenReturn(logisticsRow("pendingShipment", "待发货", "{}"))
                .thenReturn(logisticsRow("inTransit", "运输中", "{\"trackingNumber\":\"SF202606090001\"}"));
        when(mapper.updateLogistics(eq("LOG-1"), eq("inTransit"), eq("运输中"), eq("SF202606090001"),
                anyString(), eq("当前用户"), any())).thenReturn(1);

        Map<String, Object> response = repository.updateLogistics("LOG-1", Map.of(
                "companyName", "顺丰速运",
                "trackingNumber", "SF202606090001",
                "logisticsStatus", "inTransit",
                "statusText", "错误前端文案",
                "remark", "更新物流"
        ));

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateLogistics(eq("LOG-1"), eq("inTransit"), eq("运输中"), eq("SF202606090001"),
                payloadCaptor.capture(), eq("当前用户"), any());
        assertThat(payloadCaptor.getValue()).contains("\"trackingNumber\":\"SF202606090001\"");
        assertThat(payloadCaptor.getValue()).contains("\"statusText\":\"运输中\"");
        assertThat(response.get("statusText")).isEqualTo("运输中");
    }

    @Test
    void updateLogisticsMaterializesDerivedMallFulfillment() {
        when(mapper.findLogisticsByIdentity("FULFILLMENT_FF-1"))
                .thenReturn(logisticsRow("FULFILLMENT_FF-1", "pendingShipment", "待发货", "{\"fulfillmentNo\":\"FF-1\"}"))
                .thenReturn(logisticsRow("FULFILLMENT_FF-1", "collected", "已揽收", "{\"trackingNumber\":\"SF202606260001\"}"));
        when(mapper.updateLogistics(eq("FULFILLMENT_FF-1"), eq("collected"), eq("已揽收"), eq("SF202606260001"),
                anyString(), eq("当前用户"), any())).thenReturn(0).thenReturn(1);

        Map<String, Object> response = repository.updateLogistics("FULFILLMENT_FF-1", Map.of(
                "companyName", "顺丰速运",
                "trackingNumber", "SF202606260001",
                "logisticsStatus", "collected",
                "remark", "已交给快递"
        ));

        verify(mapper).insertLogistics(eq("FULFILLMENT_FF-1"), eq("ORD-1"), eq("mall"), eq("SF202606260001"),
                eq("collected"), eq("已揽收"), anyString(), eq("当前用户"), any());
        assertThat(response.get("logisticsId")).isEqualTo("FULFILLMENT_FF-1");
        assertThat(response.get("statusText")).isEqualTo("已揽收");
    }

    @Test
    void updateReviewRequiresBlockedReason() {
        when(mapper.findReviewByIdentity("RV-1")).thenReturn(reviewRow("pendingReview", "{}"));

        assertThatThrownBy(() -> repository.updateReview("RV-1", Map.of("reviewStatus", "blocked")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_REVIEW_BLOCK_REASON_REQUIRED");

        verify(mapper, never()).updateReview(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void updateReviewVisibleClearsBlockedReason() {
        when(mapper.findReviewByIdentity("RV-1"))
                .thenReturn(reviewRow("blocked", "{\"blockedReason\":\"历史屏蔽\"}"))
                .thenReturn(reviewRow("visible", "{}"));
        when(mapper.updateReview(eq("RV-1"), eq("visible"), anyString(), eq("当前用户"), any())).thenReturn(1);

        repository.updateReview("RV-1", Map.of("reviewStatus", "visible"));

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateReview(eq("RV-1"), eq("visible"), payloadCaptor.capture(), eq("当前用户"), any());
        assertThat(payloadCaptor.getValue()).doesNotContain("blockedReason");
    }

    @Test
    void addRemarkPersistsOrderRemark() {
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.updateOrderRemark(eq("ORD-1"), eq("客服已电话跟进"), any())).thenReturn(1);

        Map<String, Object> response = repository.addRemark("ORD-1", Map.of("remark", "客服已电话跟进"));

        verify(mapper).updateOrderRemark(eq("ORD-1"), eq("客服已电话跟进"), any());
        assertThat(response.get("action")).isEqualTo("添加订单备注");
        assertThat(response.get("remark")).isEqualTo("客服已电话跟进");
    }

    @Test
    void addRemarkRejectsTagsWithoutStorage() {
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));

        assertThatThrownBy(() -> repository.addRemark("ORD-1", Map.of(
                "remark", "客服已电话跟进",
                "tags", List.of("高风险")
        )))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_REMARK_TAGS_STORAGE_REQUIRED");

        verify(mapper, never()).updateOrderRemark(anyString(), anyString(), any());
    }

    @Test
    void updateSystemRemarkPersistsIndependentFieldAndTimeline() {
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.updateOrderSystemRemark(eq("ORD-1"), eq("请安排高楼层"), any())).thenReturn(1);

        Map<String, Object> response = repository.updateSystemRemark("ORD-1", Map.of(
                "systemRemark", "请安排高楼层",
                "operator", "运营A"
        ), null);

        ArgumentCaptor<String> remarkIdCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateOrderSystemRemark(eq("ORD-1"), eq("请安排高楼层"), any());
        verify(mapper, never()).updateOrderRemark(anyString(), anyString(), any());
        verify(mapper).insertOrderRemark(
                remarkIdCaptor.capture(),
                eq("ORD-1"),
                eq("internal"),
                eq("[]"),
                eq("请安排高楼层"),
                eq("运营A"),
                any()
        );
        assertThat(remarkIdCaptor.getValue()).startsWith("ORDER_SYSTEM_REMARK_");
        assertThat(response.get("action")).isEqualTo("更新系统备注");
        assertThat(response.get("systemRemark")).isEqualTo("请安排高楼层");
    }

    @Test
    void recordRoomNoticeActionWritesTimelineOnlyForHotelOrder() {
        when(mapper.findOrderByIdentity("HTL-1")).thenReturn(hotelOrderRow("HTL-1", "13800138000", "13900139000"));

        Map<String, Object> response = repository.recordRoomNoticeAction("HTL-1", Map.of(
                "action", "download",
                "operator", "酒店运营"
        ), List.of("hotel"));

        ArgumentCaptor<String> remarkIdCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertOrderRemark(
                remarkIdCaptor.capture(),
                eq("HTL-1"),
                eq("internal"),
                eq("[]"),
                eq("下载客房通知单 PDF"),
                eq("酒店运营"),
                any()
        );
        verify(mapper, never()).updateOrderRemark(anyString(), anyString(), any());
        verify(mapper, never()).updateOrderSystemRemark(anyString(), anyString(), any());
        assertThat(remarkIdCaptor.getValue()).startsWith("ROOM_NOTICE_DOWNLOAD_");
        assertThat(response.get("action")).isEqualTo("下载客房通知单");
        assertThat(response.get("roomNoticeAction")).isEqualTo("download");
    }

    @Test
    void updateRiskUpsertsManualRiskRecord() {
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.upsertManualOrderRisk(
                eq("RISK-ORDER-ORD-1"),
                eq("ORD-1"),
                eq("mall"),
                eq("low"),
                eq("processing"),
                eq("人工关注"),
                eq("客服关注"),
                eq("张* / 138****8000"),
                eq(10000L),
                any(),
                eq("风控A"),
                anyString(),
                any()
        )).thenReturn(1);
        when(mapper.findOrderRiskByIdentity("RISK-ORDER-ORD-1")).thenReturn(orderRiskRow("RISK-ORDER-ORD-1", "processing"));

        Map<String, Object> response = repository.updateRisk("ORD-1", Map.of(
                "riskFlags", List.of("人工关注"),
                "riskLevel", "low",
                "riskStatus", "processing",
                "reason", "客服关注",
                "operator", "风控A"
        ));

        verify(mapper).upsertManualOrderRisk(
                eq("RISK-ORDER-ORD-1"),
                eq("ORD-1"),
                eq("mall"),
                eq("low"),
                eq("processing"),
                eq("人工关注"),
                eq("客服关注"),
                eq("张* / 138****8000"),
                eq(10000L),
                any(),
                eq("风控A"),
                anyString(),
                any()
        );
        assertThat(response.get("riskId")).isEqualTo("RISK-ORDER-ORD-1");
        assertThat(response.get("riskStatus")).isEqualTo("processing");
    }

    @Test
    void updateRiskRecordPersistsAllowedStatusAndRemark() {
        when(mapper.findOrderRiskByIdentity("RISK-1"))
                .thenReturn(orderRiskRow("pending"))
                .thenReturn(orderRiskRow("resolved"));
        when(mapper.updateOrderRisk(eq("RISK-1"), eq("resolved"), eq("财务A"), eq("已核实无风险"), any()))
                .thenReturn(1);

        Map<String, Object> response = repository.updateRiskRecord("RISK-1", Map.of(
                "riskStatus", "resolved",
                "handleRemark", "已核实无风险",
                "operator", "财务A"
        ));

        verify(mapper).updateOrderRisk(eq("RISK-1"), eq("resolved"), eq("财务A"), eq("已核实无风险"), any());
        assertThat(response.get("riskStatus")).isEqualTo("resolved");
        assertThat(response.get("handleRemark")).isEqualTo("已核实无风险");
    }

    @Test
    void risksAppliesStartAndEndAtToMapper() {
        when(mapper.countOrderRisks(eq("ORD"), eq("ticket"), eq("high"), eq("pending"), any(), any())).thenReturn(0L);
        when(mapper.findOrderRisks(eq("ORD"), eq("ticket"), eq("high"), eq("pending"), any(), any(), eq(20), eq(0)))
                .thenReturn(List.of());

        repository.risks(" ORD ", "ticket", "high", "pending", "2026-06-12 09:00", "2026-06-12 09:30", 1, 20);

        ArgumentCaptor<OffsetDateTime> startCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> endCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(mapper).countOrderRisks(eq("ORD"), eq("ticket"), eq("high"), eq("pending"),
                startCaptor.capture(), endCaptor.capture());
        assertThat(startCaptor.getValue()).isEqualTo(OffsetDateTime.parse("2026-06-12T09:00:00+08:00"));
        assertThat(endCaptor.getValue()).isEqualTo(OffsetDateTime.parse("2026-06-12T09:31:00+08:00"));
        verify(mapper).completeRefundedAftersaleCandidates(eq("ticket"), any());
        verify(mapper).resolveCompletedOrderRiskCandidates(eq("ticket"), any());
        verify(mapper).upsertOrderRiskCandidates(eq("ticket"),
                eq(OffsetDateTime.parse("2026-06-12T09:00:00+08:00")),
                eq(OffsetDateTime.parse("2026-06-12T09:31:00+08:00")),
                any());
    }

    @Test
    void createReconciliationExportStoresReconciliationType() {
        repository.createReconciliationExport(Map.of(
                "filters", Map.of(
                        "startAt", "2026-06-12 00:00",
                        "endAt", "2026-06-12 23:59",
                        "businessType", "ticket"
                ),
                "columns", List.of("orderNo", "paidAmountCent"),
                "exportFormat", "xlsx",
                "operator", "财务A"
        ));

        ArgumentCaptor<OffsetDateTime> startCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> endCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<String> filtersCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> columnsCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertReconciliationExportTask(
                anyString(),
                anyString(),
                eq("reconciliation"),
                eq("xlsx"),
                eq("queued"),
                anyLong(),
                startCaptor.capture(),
                endCaptor.capture(),
                eq("财务A"),
                isNull(),
                isNull(),
                filtersCaptor.capture(),
                columnsCaptor.capture(),
                any()
        );
        assertThat(startCaptor.getValue()).isEqualTo(OffsetDateTime.parse("2026-06-12T00:00:00+08:00"));
        assertThat(endCaptor.getValue()).isEqualTo(OffsetDateTime.parse("2026-06-12T23:59:00+08:00"));
        assertThat(filtersCaptor.getValue()).contains("businessType").contains("ticket");
        assertThat(columnsCaptor.getValue()).contains("orderNo").contains("paidAmountCent");
    }

    @Test
    void createReconciliationExportSupportsOrderDetailType() {
        when(mapper.countOrders(eq("HKP-ORD"), eq("ticket"), eq("fastPass"), eq(List.of("paid")), eq("miniProgram"), any(), any(), isNull()))
                .thenReturn(12L);

        repository.createReconciliationExport(Map.of(
                "exportType", "orders",
                "filters", Map.of(
                        "keyword", "HKP-ORD",
                        "startAt", "2026-06-12 00:00",
                        "endAt", "2026-06-12 23:59",
                        "businessType", "ticket",
                        "productType", "fastPass",
                        "orderStatus", "paid",
                        "channel", "miniProgram"
                ),
                "columns", List.of("orderNo", "frontendOrderStatus"),
                "exportFormat", "csv",
                "operator", "订单运营"
        ));

        verify(mapper).insertReconciliationExportTask(
                anyString(),
                anyString(),
                eq("orders"),
                eq("csv"),
                eq("queued"),
                anyLong(),
                any(),
                any(),
                eq("订单运营"),
                isNull(),
                isNull(),
                anyString(),
                anyString(),
                any()
        );
        verify(mapper).countOrders(eq("HKP-ORD"), eq("ticket"), eq("fastPass"), eq(List.of("paid")), eq("miniProgram"), any(), any(), isNull());
    }

    @Test
    void orderDetailExportPassesProductTypeToAsyncFind() {
        when(mapper.findOrders(eq("HKP-ORDER"), eq("ticket"), eq("fastPass"), eq(List.of("paid")), eq("miniProgram"),
                any(), any(), eq(50000), eq(0), eq(List.of("ticket")))).thenReturn(List.of());
        when(exportFileStorage.write(eq("order-exports"), anyString(), eq("csv"), any()))
                .thenReturn(new StoredExport(
                        "exports/order-exports/HKP-ORDER.csv",
                        "/tmp/HKP-ORDER.csv",
                        "/ng/exports/order-exports/HKP-ORDER.csv",
                        128L
                ));

        repository.createReconciliationExport(Map.of(
                "exportType", "orders",
                "filters", Map.of(
                        "keyword", "HKP-ORDER",
                        "startAt", "2026-06-12 00:00",
                        "endAt", "2026-06-12 23:59",
                        "businessType", "ticket",
                        "productType", "fastPass",
                        "orderStatus", "paid",
                        "channel", "miniProgram"
                ),
                "columns", List.of("orderNo"),
                "exportFormat", "csv",
                "operator", "订单运营"
        ), List.of("ticket"));

        ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(exportTaskDispatcher).dispatchAfterCommit(anyString(), taskCaptor.capture());
        taskCaptor.getValue().run();

        verify(mapper).countOrders(eq("HKP-ORDER"), eq("ticket"), eq("fastPass"), eq(List.of("paid")), eq("miniProgram"),
                any(), any(), eq(List.of("ticket")));
        verify(mapper).findOrders(eq("HKP-ORDER"), eq("ticket"), eq("fastPass"), eq(List.of("paid")), eq("miniProgram"),
                any(), any(), eq(50000), eq(0), eq(List.of("ticket")));
    }

    @Test
    void reconciliationExportTasksReturnsProgressPercentAlias() {
        when(mapper.countReconciliationExportTasks(isNull(), isNull(), any(), any())).thenReturn(1L);
        when(mapper.findReconciliationExportTasks(isNull(), isNull(), any(), any(), eq(20), eq(0)))
                .thenReturn(List.of(new ReconciliationExportTaskRow(
                        "REC-1",
                        "订单明细导出",
                        "orders",
                        "xlsx",
                        "finished",
                        534L,
                        OffsetDateTime.parse("2026-06-01T00:00:00+08:00"),
                        OffsetDateTime.parse("2026-06-27T23:59:00+08:00"),
                        "ACC_ADMIN_UAT/admin",
                        "https://hellokitty-uat.yoursite.xin/ng/exports/order-export.xlsx",
                        "/opt/hellokitty-park/static/ng/exports/order-export.xlsx",
                        59631L,
                        null,
                        OffsetDateTime.parse("2026-06-27T00:13:00+08:00"),
                        OffsetDateTime.parse("2026-06-27T00:13:00+08:00")
                )));

        PageResult<Map<String, Object>> response =
                repository.reconciliationExportTasks(null, null, null, null, 1, 20);

        Map<String, Object> task = response.list().get(0);
        assertThat(task.get("progress")).isEqualTo(100);
        assertThat(task.get("progressPercent")).isEqualTo(100);
    }

    @Test
    void orderDetailExportUsesYuanAmountsAndFullPhones() throws IOException {
        doAnswer(invocation -> {
            invocation.<Runnable>getArgument(1).run();
            return null;
        }).when(exportTaskDispatcher).dispatchAfterCommit(anyString(), any(Runnable.class));
        when(mapper.findOrders(anyString(), eq("ticket"), isNull(), eq(List.of("paid")), eq("miniProgram"), any(), any(), eq(50000), eq(0), isNull()))
                .thenReturn(List.of(orderRow(
                        "PAID", "paid", "paid", "NONE", 175L, null, null,
                        "M001", "会员", "15366055126", "张三", "13800138000"
                )));
        when(exportFileStorage.write(eq("order-exports"), anyString(), eq("xlsx"), any()))
                .thenReturn(new StoredExport(
                        "exports/order-exports/2026/06/26/REC-20260626221212-01220DDF.xlsx",
                        "/tmp/REC-20260626221212-01220DDF.xlsx",
                        "/ng/exports/order-exports/2026/06/26/REC-20260626221212-01220DDF.xlsx",
                        128L
                ));

        repository.createReconciliationExport(Map.of(
                "exportType", "orders",
                "filters", Map.of(
                        "keyword", "ORD",
                        "startAt", "2026-06-12 00:00",
                        "endAt", "2026-06-12 23:59",
                        "businessType", "ticket",
                        "orderStatus", "paid",
                        "channel", "miniProgram"
                ),
                "columns", List.of(
                        "orderNo", "frontendOrderStatus", "memberPhone", "contactPhone",
                        "payableAmountCent", "paidAmountCent", "discountAmountCent",
                        "refundAmountCent", "freightAmountCent"
                ),
                "exportFormat", "xlsx",
                "operator", "订单运营"
        ));

        ArgumentCaptor<String> filePrefixCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<byte[]> contentCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(exportFileStorage).write(eq("order-exports"), filePrefixCaptor.capture(), eq("xlsx"), contentCaptor.capture());
        assertThat(filePrefixCaptor.getValue()).contains("REC-");

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(contentCaptor.getValue()))) {
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue()).isEqualTo("订单号");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(1).getStringCellValue()).isEqualTo("订单状态");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(2).getStringCellValue()).isEqualTo("会员手机号");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(3).getStringCellValue()).isEqualTo("联系电话");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(4).getStringCellValue()).isEqualTo("应付金额(元)");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(5).getStringCellValue()).isEqualTo("实付金额(元)");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(6).getStringCellValue()).isEqualTo("优惠金额(元)");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(7).getStringCellValue()).isEqualTo("退款金额(元)");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(8).getStringCellValue()).isEqualTo("运费金额(元)");
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue()).isEqualTo("ORD-1");
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(2).getStringCellValue()).isEqualTo("15366055126");
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(3).getStringCellValue()).isEqualTo("13800138000");
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(4).getNumericCellValue()).isEqualTo(100.00d);
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(5).getNumericCellValue()).isEqualTo(100.00d);
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(6).getNumericCellValue()).isEqualTo(20.00d);
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(7).getNumericCellValue()).isEqualTo(1.75d);
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(8).getNumericCellValue()).isEqualTo(0.00d);
        }
    }

    @Test
    void workbenchMapsRiskTodoToRefundApplication() {
        when(mapper.workbenchSummary(any(), any(), isNull(), isNull()))
                .thenReturn(new WorkbenchSummaryRow(0, 0, 0, 0, 0, 1, 0, 0));
        when(mapper.findWorkbenchTodos(any(), any(), isNull(), isNull(), eq(50)))
                .thenReturn(List.of(new WorkbenchTodoRow(
                        "risk",
                        "high",
                        "TKT202608041135411169J222Z",
                        "TKT202608041135411169J222Z",
                        "ticket",
                        "退款申请",
                        "pendingReview",
                        27000L,
                        OffsetDateTime.parse("2026-08-04T11:35:45+08:00"),
                        "/trade/order/risk"
                )));

        Map<String, Object> response = repository.workbench("2026-08-04 00:00", "2026-08-04 23:59", null, null);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> todoItems = (List<Map<String, Object>>) response.get("todoItems");
        assertThat(todoItems).hasSize(1);
        assertThat(todoItems.getFirst().get("status")).isEqualTo("pendingReview");
        assertThat(todoItems.getFirst().get("statusCode")).isEqualTo("pendingReview");
        assertThat(todoItems.getFirst().get("todoTypeDisplay")).isEqualTo("风险处理");
        assertThat(todoItems.getFirst().get("statusDisplay")).isEqualTo("待审核");
        assertThat(todoItems.getFirst().get("title")).isEqualTo("退款申请");
        verify(mapper).completeRefundedAftersaleCandidates(isNull(), any());
        verify(mapper).resolveCompletedOrderRiskCandidates(isNull(), any());
    }

    @Test
    void workbenchMapsRiskTodoFailedRefundStatus() {
        when(mapper.workbenchSummary(any(), any(), isNull(), isNull()))
                .thenReturn(new WorkbenchSummaryRow(0, 0, 0, 0, 0, 1, 0, 0));
        when(mapper.findWorkbenchTodos(any(), any(), isNull(), isNull(), eq(50)))
                .thenReturn(List.of(new WorkbenchTodoRow(
                        "risk",
                        "high",
                        "TKT202608041135411169J222Y",
                        "TKT202608041135411169J222Y",
                        "ticket",
                        "退款异常",
                        "failed",
                        27000L,
                        OffsetDateTime.parse("2026-08-04T11:36:00+08:00"),
                        "/trade/order/risk"
                )));

        Map<String, Object> response = repository.workbench("2026-08-04 00:00", "2026-08-04 23:59", null, null);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> todoItems = (List<Map<String, Object>>) response.get("todoItems");
        assertThat(todoItems).hasSize(1);
        assertThat(todoItems.getFirst().get("status")).isEqualTo("failed");
        assertThat(todoItems.getFirst().get("todoTypeDisplay")).isEqualTo("风险处理");
        assertThat(todoItems.getFirst().get("statusDisplay")).isEqualTo("退款异常");
        assertThat(todoItems.getFirst().get("title")).isEqualTo("退款异常");
    }

    @Test
    void workbenchMapsTodoStatusDisplayByTodoType() {
        when(mapper.workbenchSummary(any(), any(), isNull(), isNull()))
                .thenReturn(new WorkbenchSummaryRow(0, 1, 1, 0, 1, 0, 0, 0));
        when(mapper.findWorkbenchTodos(any(), any(), isNull(), isNull(), eq(50)))
                .thenReturn(List.of(
                        new WorkbenchTodoRow(
                                "aftersale",
                                "high",
                                "TKT202607010001",
                                "AFTERSALE-202607010001",
                                "ticket",
                                "取消申请",
                                "pendingReview",
                                9800L,
                                OffsetDateTime.parse("2026-07-01T10:00:00+08:00"),
                                "/trade/order/aftersales"
                        ),
                        new WorkbenchTodoRow(
                                "fulfillment",
                                "normal",
                                "TKT202607010002",
                                "LOGI-202607010002",
                                "mall",
                                "待发货",
                                "pendingShipment",
                                0L,
                                OffsetDateTime.parse("2026-07-01T10:01:00+08:00"),
                                "/trade/order/fulfillment"
                        ),
                        new WorkbenchTodoRow(
                                "review",
                                "normal",
                                "TKT202607010003",
                                "REVIEW-202607010003",
                                "hotel",
                                "评价待审核",
                                "pendingReview",
                                0L,
                                OffsetDateTime.parse("2026-07-01T10:02:00+08:00"),
                                "/trade/order/risk"
                        )
                ));

        Map<String, Object> response = repository.workbench("2026-07-01 00:00", "2026-07-01 23:59", null, null);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> todoItems = (List<Map<String, Object>>) response.get("todoItems");
        assertThat(todoItems).extracting(item -> item.get("statusDisplay"))
                .containsExactly("待审核", "待发货", "待审核");
        assertThat(todoItems).extracting(item -> item.get("statusCode"))
                .containsExactly("pendingReview", "pendingShipment", "pendingReview");
    }

    @Test
    void orderCouponsExposeChineseStatusFieldsAndKeepRawCodes() {
        when(mapper.findOrderByIdentity("ORD-1")).thenReturn(orderRow(
                "PAID",
                "paid",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.findOrderCouponSnapshots("ORD-1")).thenReturn(List.of(new CouponSnapshotRow(
                "CP-1",
                "TPL-1",
                "K币礼品兑换凭证",
                "AVAILABLE",
                "TICKET",
                10000L,
                5000L,
                "claim",
                "领券",
                "returned",
                OffsetDateTime.parse("2026-06-27T19:26:00+08:00"),
                null,
                null,
                OffsetDateTime.parse("2026-12-31T23:59:00+08:00")
        )));

        Map<String, Object> response = repository.orderCoupons("ORD-1");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> snapshots = (List<Map<String, Object>>) response.get("couponSnapshots");
        assertThat(snapshots).singleElement().satisfies(item -> {
            assertThat(item.get("couponStatus")).isEqualTo("可用");
            assertThat(item.get("couponStatusCode")).isEqualTo("AVAILABLE");
            assertThat(item.get("couponStatusDisplay")).isEqualTo("可用");
            assertThat(item.get("sceneTypeDisplay")).isEqualTo("票务");
            assertThat(item.get("refundReturnStatus")).isEqualTo("已返还");
            assertThat(item.get("refundReturnStatusCode")).isEqualTo("returned");
            assertThat(item.get("refundReturnStatusDisplay")).isEqualTo("已返还");
            assertThat(item.get("sourceDisplay")).isEqualTo("领券");
        });
    }

    @Test
    void orderCouponsShouldHideStaleRefundReturnStatusForActiveUsedCoupon() {
        when(mapper.findOrderByIdentity("ORD-2")).thenReturn(orderRow(
                "COMPLETED",
                "completed",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.findOrderCouponSnapshots("ORD-2")).thenReturn(List.of(new CouponSnapshotRow(
                "CP-2",
                "TPL-2",
                "新人注册礼",
                "USED",
                "MALL",
                15000L,
                500L,
                "new_user_gift",
                "新人注册礼",
                "returned",
                OffsetDateTime.parse("2026-06-27T19:26:00+08:00"),
                OffsetDateTime.parse("2026-07-09T15:57:52+08:00"),
                OffsetDateTime.parse("2026-07-09T15:57:58+08:00"),
                OffsetDateTime.parse("2029-10-31T23:59:00+08:00")
        )));

        Map<String, Object> response = repository.orderCoupons("ORD-2");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> snapshots = (List<Map<String, Object>>) response.get("couponSnapshots");
        assertThat(snapshots).singleElement().satisfies(item -> {
            assertThat(item.get("couponStatus")).isEqualTo("已核销");
            assertThat(item.get("refundReturnStatus")).isEqualTo("未返还");
            assertThat(item.get("refundReturnStatusCode")).isEqualTo("none");
        });
    }

    @Test
    void packageOrderDetailShouldExposePseudoSubItemsAndTracking() {
        when(mapper.findOrderByIdentity("PKG-1")).thenReturn(orderRow(
                "WAIT_USE",
                "fulfilling",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of());
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.findPackageFulfillments("ORD-1")).thenReturn(List.of(
                new PackageFulfillmentRow(
                        "ORD-1#PKG_ITEM_DINING_1",
                        "PKG_ITEM_DINING_1",
                        "DINING",
                        "餐饮家庭套餐",
                        1,
                        0,
                        "MEMBER_COUPON",
                        "POS",
                        "UNUSED",
                        "CPN-DINING-1",
                        "{\"qrSource\":\"COUPON\",\"qrCodePayload\":\"CPN-DINING-1\",\"unitOriginalPriceCent\":19800,\"unitSettlePriceCent\":18000}",
                        now,
                        now
                ),
                new PackageFulfillmentRow(
                        "ORD-1#PKG_ITEM_TICKET_2",
                        "PKG_ITEM_TICKET_2",
                        "TICKET",
                        "指定日二日票",
                        1,
                        0,
                        "ZHIYOUBAO",
                        "ZHIYOUBAO",
                        "UNUSED",
                        null,
                        "{\"unitOriginalPriceCent\":72000,\"unitSettlePriceCent\":45000}",
                        now,
                        now
                )
        ));
        when(mapper.findTicketFulfillmentHint("ORD-1")).thenReturn(new TicketFulfillmentHint(
                "FAILED",
                "下单失败：商品编码不存在，请联系提供方确认",
                "{}",
                now
        ));
        when(mapper.findOrderTimelineEvents("ORD-1")).thenReturn(List.of());

        Map<String, Object> detail = repository.order("PKG-1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> packageItems = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(packageItems).hasSize(2);
        assertThat(packageItems.get(0).get("pseudoSubOrder")).isEqualTo(true);
        assertThat(packageItems.get(0).get("subOrderNo")).isEqualTo("ORD-1#PKG_ITEM_DINING_1");
        assertThat(packageItems.get(0).get("couponNo")).isEqualTo("CPN-DINING-1");
        assertThat(packageItems.get(0).get("qrCodePayload")).isEqualTo("CPN-DINING-1");
        assertThat(packageItems.get(0).get("unitSettlePriceCent")).isEqualTo(18000L);
        assertThat(packageItems.get(0).get("totalAmount")).isEqualTo(18000L);
        assertThat(packageItems.get(0).get("canRefundText")).isEqualTo("可退款");
        assertThat(packageItems.get(0).get("canRefund")).isEqualTo(true);
        assertThat(packageItems.get(0).get("lineNo")).isEqualTo("PKG_ITEM_DINING_1");
        assertThat(packageItems.get(1).get("status")).isEqualTo("FAILED");
        assertThat(packageItems.get(1).get("amountCent")).isEqualTo(45000L);
        assertThat(String.valueOf(packageItems.get(1).get("statusText"))).contains("商品编码不存在");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> logs = (List<Map<String, Object>>) detail.get("operationLogs");
        assertThat(logs.stream().map(item -> String.valueOf(item.get("action"))).toList())
                .contains("套餐发券", "套餐出票失败");
        assertThat(logs.stream().map(item -> String.valueOf(item.get("remark"))).toList())
                .anyMatch(remark -> remark.contains("券号 CPN-DINING-1"))
                .anyMatch(remark -> remark.contains("商品编码不存在"));

        Map<String, Object> timeline = repository.timeline("PKG-1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> events = (List<Map<String, Object>>) timeline.get("events");
        assertThat(events.stream().map(item -> String.valueOf(item.get("eventName"))).toList())
                .contains("套餐发券", "套餐出票失败");
        assertThat(events.stream().map(item -> String.valueOf(item.get("eventType"))).toList())
                .contains("packageItem");
    }

    @Test
    void packageTicketItemShouldFollowZhiyoubaoUsageWhenPackageRowStillUnused() {
        when(mapper.findOrderByIdentity("PKG-1")).thenReturn(orderRow(
                "PART_USED",
                "partUsed",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of());
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.findPackageFulfillments("ORD-1")).thenReturn(List.of(
                new PackageFulfillmentRow(
                        "ORD-1#PKG_ITEM_DINING_1",
                        "PKG_ITEM_DINING_1",
                        "DINING",
                        "餐饮家庭套餐",
                        1,
                        0,
                        "MEMBER_COUPON",
                        "POS",
                        "UNUSED",
                        "CPN-DINING-1",
                        "{\"unitSettlePriceCent\":18000}",
                        now,
                        now
                ),
                new PackageFulfillmentRow(
                        "ORD-1#PKG_ITEM_TICKET_2",
                        "PKG_ITEM_TICKET_2",
                        "TICKET",
                        "指定日二日门票（2大1小）",
                        1,
                        0,
                        "ZHIYOUBAO",
                        "ZHIYOUBAO",
                        "UNUSED",
                        null,
                        "{\"unitSettlePriceCent\":45000}",
                        now,
                        now
                )
        ));
        when(mapper.findTicketFulfillmentHint("ORD-1")).thenReturn(new TicketFulfillmentHint(
                "FULFILLED",
                null,
                "{}",
                now
        ));
        when(mapper.findTicketFulfillmentUsage("ORD-1")).thenReturn(new TicketFulfillmentUsage(3, 1));
        when(mapper.findOrderTimelineEvents("ORD-1")).thenReturn(List.of());

        Map<String, Object> detail = repository.order("PKG-1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> packageItems = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(packageItems).hasSize(2);
        assertThat(packageItems.get(0).get("status")).isEqualTo("UNUSED");
        assertThat(packageItems.get(0).get("statusText")).isEqualTo("待使用");
        assertThat(packageItems.get(1).get("status")).isEqualTo("PARTIAL");
        assertThat(packageItems.get(1).get("statusText")).isEqualTo("已入园 1/3张");
        assertThat(packageItems.get(1).get("canRefund")).isEqualTo(false);
        assertThat(packageItems.get(1).get("canRefundText")).isEqualTo("已使用不可退");
    }

    @Test
    void packageOrderDetailShouldOverlayCatalogSettleAndDisableGiftRefund() {
        when(mapper.findOrderByIdentity("PKG-1")).thenReturn(orderRow(
                "WAIT_USE",
                "fulfilling",
                "paid",
                "NONE",
                0L,
                null,
                null
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of(new OrderItemRow(
                "LINE-1",
                "1",
                "HKP-PKG-FAMILY-1088",
                "ticket",
                "家庭套餐1088元",
                "PACKAGE",
                "HKP",
                108800L,
                1,
                108800L,
                "{\"productType\":\"package\"}"
        )));
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.findPackageFulfillments("ORD-1")).thenReturn(List.of(
                new PackageFulfillmentRow(
                        "ORD-1#PKG_ITEM_DINING_1",
                        "PKG_ITEM_DINING_1",
                        "DINING",
                        "餐饮家庭套餐",
                        1,
                        0,
                        "MEMBER_COUPON",
                        "POS",
                        "UNUSED",
                        "CPN-DINING-1",
                        "{\"unitOriginalPriceCent\":19800,\"unitSettlePriceCent\":18000}",
                        now,
                        now
                ),
                new PackageFulfillmentRow(
                        "ORD-1#PKG_ITEM_FAST_PASS_4",
                        "PKG_ITEM_FAST_PASS_4",
                        "FAST_PASS",
                        "80元速享卡（设备）",
                        3,
                        0,
                        "APK",
                        "APK",
                        "UNUSED",
                        null,
                        "{\"unitOriginalPriceCent\":8000,\"unitSettlePriceCent\":4000}",
                        now,
                        now
                )
        ));
        when(mapper.findTicketFulfillmentHint("ORD-1")).thenReturn(null);
        when(mapper.findOrderTimelineEvents("ORD-1")).thenReturn(List.of());
        when(ticketAdminRepository.findPackageItems("HKP-PKG-FAMILY-1088")).thenReturn(List.of(
                new com.example.hellokitty.adminconfig.dto.ticket.TicketProductView.PackageItem(
                        "PKG_ITEM_DINING_1",
                        "DINING",
                        "餐饮",
                        "餐饮家庭套餐（城堡餐厅）",
                        1,
                        46400L,
                        39000L,
                        null,
                        "城堡餐厅",
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "MEMBER_COUPON",
                        "支付成功发会员券，POS核销",
                        null,
                        "HKP-PKG-1088-DINING-CASTLE",
                        false
                ),
                new com.example.hellokitty.adminconfig.dto.ticket.TicketProductView.PackageItem(
                        "PKG_ITEM_FAST_PASS_4",
                        "FAST_PASS",
                        "设备速享",
                        "80元速享卡（设备）",
                        3,
                        8000L,
                        0L,
                        null,
                        "园内设备处",
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "APK",
                        "无需发券，扫主二维码核销",
                        "TICKET_WORLD_TOUR_ANGEL_FAST_PASS",
                        null,
                        true
                )
        ));

        Map<String, Object> detail = repository.order("PKG-1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> packageItems = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(packageItems).hasSize(2);
        assertThat(packageItems.get(0).get("unitSettlePriceCent")).isEqualTo(39000L);
        assertThat(packageItems.get(0).get("unitOriginalPriceCent")).isEqualTo(46400L);
        assertThat(packageItems.get(0).get("canRefund")).isEqualTo(true);
        assertThat(packageItems.get(1).get("gift")).isEqualTo(true);
        assertThat(packageItems.get(1).get("unitSettlePriceCent")).isEqualTo(0L);
        assertThat(packageItems.get(1).get("canRefund")).isEqualTo(false);
        assertThat(packageItems.get(1).get("canRefundText")).isEqualTo("赠送项目不退款");
        assertThat(packageItems.get(1).get("refundableQuantity")).isEqualTo(0);
    }

    @Test
    void fullyReturnedZhiyoubaoTicketWithoutMoneyRefundShouldBeSelectableForManualRefund() {
        String orderNo = "HKP-TKT-RETURNED-AWAITING-MONEY";
        stubFullyReturnedTicket(orderNo, true);

        Map<String, Object> item = firstOrderItem(repository.order(orderNo));

        assertThat(item.get("refundedQuantity")).isEqualTo(1);
        assertThat(item.get("refundableQuantity")).isEqualTo(1);
        assertThat(item.get("canRefund")).isEqualTo(true);
        assertThat(item.get("canAfterSale")).isEqualTo(true);
        verify(orderClient, never()).createRefundApplication(anyString(), anyString(), anyString(), any());
        verify(orderClient, never()).refund(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void returnedTicketBlockedByMoneyRefundOrUnsupportedAssetShouldRemainUnavailable() {
        String orderNo = "HKP-TKT-RETURNED-REFUND-BLOCKED";
        stubFullyReturnedTicket(orderNo, false);

        Map<String, Object> item = firstOrderItem(repository.order(orderNo));

        assertThat(item.get("refundedQuantity")).isEqualTo(1);
        assertThat(item.get("refundableQuantity")).isEqualTo(0);
        assertThat(item.get("canRefund")).isEqualTo(false);
    }

    @Test
    void partiallyReturnedTicketShouldKeepRemainingTicketQuantity() {
        String orderNo = "HKP-TKT-PARTLY-RETURNED";
        when(mapper.findOrderByIdentity(orderNo)).thenReturn(ticketOrderRow(orderNo, "{}", "", "", ""));
        when(mapper.findOrderItems(orderNo)).thenReturn(List.of(new OrderItemRow(
                "HKP-LINE-PART", "1", "HKP-TKT-SKU", "ticket", "普通门票", "singleDay", "HKP",
                10000L, 2, 20000L, "{}"
        )));
        when(mapper.countOpenFulfillmentsByLine(orderNo, "1")).thenReturn(1);
        when(mapper.countRefundedFulfillmentsByLine(orderNo, "1")).thenReturn(1);

        Map<String, Object> item = firstOrderItem(repository.order(orderNo));

        assertThat(item.get("refundedQuantity")).isEqualTo(1);
        assertThat(item.get("refundableQuantity")).isEqualTo(1);
        verify(mapper, never()).isFullyReturnedZhiyoubaoOrderAwaitingMoney(orderNo);
    }

    @Test
    void returnedNonTicketItemShouldNotBeOpenedForTicketMoneyCompensation() {
        when(mapper.findOrderByIdentity("HKP-MALL-RETURNED")).thenReturn(orderRow(
                "PAID", "paid", "paid", "NONE", 0L, null, null
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of(ticketItem("HKP-MALL-LINE", "商城商品", "{}")));
        when(mapper.countRefundedFulfillmentsByLine("ORD-1", "1")).thenReturn(1);

        Map<String, Object> item = firstOrderItem(repository.order("HKP-MALL-RETURNED"));

        assertThat(item.get("refundableQuantity")).isEqualTo(0);
        verify(mapper, never()).isFullyReturnedZhiyoubaoOrderAwaitingMoney(anyString());
    }

    private void stubFullyReturnedTicket(String orderNo, boolean moneyCompensationAllowed) {
        when(mapper.findOrderByIdentity(orderNo)).thenReturn(ticketOrderRow(orderNo, "{}", "", "", ""));
        when(mapper.findOrderItems(orderNo)).thenReturn(List.of(ticketItem("HKP-LINE-RETURNED", "普通门票", "{}")));
        when(mapper.countOpenFulfillmentsByLine(orderNo, "1")).thenReturn(0);
        when(mapper.countRefundedFulfillmentsByLine(orderNo, "1")).thenReturn(1);
        when(mapper.isFullyReturnedZhiyoubaoOrderAwaitingMoney(orderNo)).thenReturn(moneyCompensationAllowed);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> firstOrderItem(Map<String, Object> detail) {
        return ((List<Map<String, Object>>) detail.get("items")).get(0);
    }

    private OrderRow orderRow(
            String orderStatus,
            String frontendOrderStatus,
            String paymentStatus,
            String refundStatus,
            long refundAmountCent,
            String refundNo,
            String payRefundNo
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        return new OrderRow(
                "1",
                "ORD-1",
                "member-openid-001",
                "MALL",
                "mall",
                orderStatus,
                frontendOrderStatus,
                paymentStatus,
                "shipping",
                "WECHAT",
                "PAY-1",
                "4200003140202607169036357052",
                refundStatus,
                refundAmountCent,
                refundNo,
                payRefundNo,
                "WECHAT",
                "miniProgram",
                12000L,
                0L,
                2000L,
                0L,
                10000L,
                null,
                null,
                "[]",
                "{}",
                null,
                null,
                null,
                "张三",
                "13800138000",
                "退款中",
                "",
                now.minusDays(1),
                now,
                now.minusHours(23),
                null
        );
    }

    private OrderRow orderRow(
            String orderStatus,
            String frontendOrderStatus,
            String paymentStatus,
            String refundStatus,
            long refundAmountCent,
            String refundNo,
            String payRefundNo,
            String memberNo,
            String memberName,
            String memberPhone,
            String contactName,
            String contactPhone
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        return new OrderRow(
                "1",
                "ORD-1",
                "member-openid-001",
                "MALL",
                "mall",
                orderStatus,
                frontendOrderStatus,
                paymentStatus,
                "shipping",
                "WECHAT",
                "PAY-1",
                "4200003140202607169036357052",
                refundStatus,
                refundAmountCent,
                refundNo,
                payRefundNo,
                "WECHAT",
                "miniProgram",
                12000L,
                0L,
                2000L,
                0L,
                10000L,
                null,
                null,
                "[]",
                "{}",
                memberNo,
                memberName,
                memberPhone,
                contactName,
                contactPhone,
                "退款中",
                "",
                now.minusDays(1),
                now,
                now.minusHours(23),
                null
        );
    }

    private OrderRow ticketOrderRow(
            String orderNo,
            String contextPayload,
            String memberPhone,
            String contactPhone,
            String remark
    ) {
        OffsetDateTime now = OffsetDateTime.parse("2026-07-14T10:00:00+08:00");
        return new OrderRow(
                "TICKET-1",
                orderNo,
                "member-openid-ticket-001",
                "TICKET",
                "ticket",
                "PAID",
                "paid",
                "paid",
                "pendingVerification",
                "WECHAT",
                "PAY-TICKET-1",
                "4200003140202607169036357052",
                "NONE",
                0L,
                null,
                null,
                "WECHAT",
                "miniProgram",
                10000L,
                0L,
                0L,
                0L,
                10000L,
                null,
                null,
                "[]",
                contextPayload,
                "MBR-TICKET-001",
                "票务会员",
                memberPhone,
                "购票联系人",
                contactPhone,
                remark,
                "",
                now.minusHours(1),
                now,
                now.minusMinutes(50),
                null
        );
    }

    private OrderRow hotelOrderRow(String orderNo, String memberPhone, String contactPhone) {
        OffsetDateTime now = OffsetDateTime.parse("2026-07-16T10:00:00+08:00");
        return new OrderRow(
                "HOTEL-1",
                orderNo,
                "member-openid-hotel-001",
                "HOTEL",
                "hotel",
                "PAID",
                "paid",
                "paid",
                "fulfilled",
                "WECHAT",
                "PAY-HOTEL-1",
                "4200003140202607169036357052",
                "NONE",
                0L,
                null,
                null,
                "WECHAT",
                "miniProgram",
                149900L,
                0L,
                0L,
                0L,
                149900L,
                null,
                null,
                "[]",
                "{}",
                "MBR-HOTEL-001",
                "酒店会员",
                memberPhone,
                "入住联系人",
                contactPhone,
                "",
                "",
                now.minusHours(1),
                now,
                now.minusMinutes(30),
                null
        );
    }

    private OrderItemRow ticketItem(String itemId, String itemName, String attributes) {
        return new OrderItemRow(
                itemId,
                "1",
                "TICKET-SKU-001",
                "ticket",
                itemName,
                "TICKET-CATEGORY",
                "HKP",
                10000L,
                1,
                10000L,
                attributes
        );
    }

    private OrderRiskRow orderRiskRow(String status) {
        return orderRiskRow("RISK-1", status);
    }

    private OrderRiskRow orderRiskRow(String riskId, String status) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T10:00:00+08:00");
        return new OrderRiskRow(
                riskId,
                "ORD-1",
                "ticket",
                "high",
                status,
                "高额退款风险",
                "同订单短时间多次退款",
                "张* / 138****8000",
                8800L,
                now.minusHours(2),
                "财务A",
                "resolved".equals(status) ? "已核实无风险" : "",
                now.minusHours(1),
                now
        );
    }

    private PackageFulfillmentRow packageFulfillmentRow(
            String orderNo,
            String itemNo,
            String itemType,
            String itemName,
            OffsetDateTime updatedAt
    ) {
        return new PackageFulfillmentRow(
                orderNo + "#" + itemNo,
                itemNo,
                itemType,
                itemName,
                1,
                0,
                "LOCAL",
                "LOCAL",
                "WAIT_USE",
                null,
                "{}",
                updatedAt,
                updatedAt
        );
    }

    private AftersaleRow aftersaleRow(String payload) {
        OffsetDateTime now = OffsetDateTime.now();
        return new AftersaleRow(
                "AS-1",
                "ORD-1",
                "hotel",
                "refund",
                "pendingReview",
                payload,
                "客服运营",
                now.minusHours(1),
                now,
                now.minusDays(1),
                "测试会员",
                "13800000000",
                null
        );
    }

    private FeignException feignBadRequest(String body) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "/api/order/orders/ORD-1/refunds",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response response = Response.builder()
                .status(400)
                .reason("Bad Request")
                .request(request)
                .headers(Map.of("content-type", List.of("application/json")))
                .body(body, StandardCharsets.UTF_8)
                .build();
        return FeignException.errorStatus("AdminOrderClient#refund", response);
    }

    private LogisticsRow logisticsRow(String status, String statusText, String payload) {
        return logisticsRow("LOG-1", status, statusText, payload);
    }

    private LogisticsRow logisticsRow(String logisticsId, String status, String statusText, String payload) {
        return new LogisticsRow(
                logisticsId,
                "ORD-1",
                "mall",
                status,
                statusText,
                payload,
                "仓配运营",
                OffsetDateTime.now()
        );
    }

    private ReviewRow reviewRow(String status, String payload) {
        return new ReviewRow(
                "RV-1",
                "ORD-1",
                "ITEM-1",
                "ticket",
                status,
                payload,
                "客服运营",
                OffsetDateTime.now()
        );
    }
}
