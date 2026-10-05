package com.example.hellokitty.order.runtime.ticket;

import com.example.hellokitty.order.mapper.TicketRuntimeMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketRuntimeRepositoryInventoryUsageTest {

    private static final String PRODUCT = "HKP-INVENTORY-USAGE";
    private static final String SKU = PRODUCT + "_standard";
    private static final LocalDate DATE = LocalDate.parse("2026-10-05");
    private static final String INVENTORY = PRODUCT + "~" + SKU + "~" + DATE + "~default";

    @Test
    void singleCalendarShouldExposeSoldAndLockedUsageWithoutChangingConfiguredTotal() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeMapper.TicketProductRow product = product();
        when(mapper.findProductsForInventory(PRODUCT)).thenReturn(List.of(product));
        when(mapper.findInventoryRows(eq(PRODUCT), isNull(), eq(DATE), eq(DATE), isNull(), isNull()))
                .thenReturn(List.of(row(100, 10, 6, 1)));

        TicketInventoryDayView day = repository(mapper).findInventoryDays(
                PRODUCT, null, DATE.toString(), DATE.toString(), "published", "onSale", 1, 30
        ).list().get(0);

        assertThat(day.totalStock()).isEqualTo(100);
        assertThat(day.soldStock()).isEqualTo(10);
        assertThat(day.lockedStock()).isEqualTo(6);
        assertThat(day.availableStock()).isEqualTo(83);
        verify(mapper, never()).upsertInventoryDay(any(), any(), any(), any(), any(), anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    void batchCalendarShouldExposeTheSameUsageInSkuAndDaySummary() {
        TicketRuntimeMapper mapper = batchMapper(row(10, 9, 0, 0));

        TicketCalendarBatchResponse.CalendarDayView day = batch(repository(mapper));

        assertThat(day.availableStock()).isEqualTo(1);
        assertThat(day.saleStatus()).isEqualTo("ON_SALE");
        TicketCalendarBatchResponse.SkuInventoryView sku = day.skuInventories().get(0);
        assertThat(sku.totalStock()).isEqualTo(10);
        assertThat(sku.soldStock()).isEqualTo(9);
        assertThat(sku.lockedStock()).isZero();
        assertThat(sku.availableStock()).isEqualTo(day.availableStock());
    }

    @Test
    void batchCalendarShouldClampConsumedInventoryAndReportSoldOut() {
        TicketRuntimeMapper mapper = batchMapper(row(10, 9, 2, 1));

        TicketCalendarBatchResponse.CalendarDayView day = batch(repository(mapper));

        assertThat(day.availableStock()).isZero();
        assertThat(day.saleStatus()).isEqualTo("SOLD_OUT");
        assertThat(day.skuInventories().get(0).availableStock()).isZero();
        assertThat(day.skuInventories().get(0).soldStock()).isEqualTo(9);
        assertThat(day.skuInventories().get(0).lockedStock()).isEqualTo(2);
    }

    @Test
    void singleDayUpdateShouldWriteStaticCountersAndProtectConsumedTotalThenReturnDisplayUsage() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeMapper.TicketProductRow product = product();
        when(mapper.findProductRowByIdentity(PRODUCT)).thenReturn(product);
        when(mapper.findStoredInventoryRowByNo(INVENTORY)).thenReturn(row(10, 2, 1, 0));
        when(mapper.findInventoryRowByNo(INVENTORY)).thenReturn(row(10, 5, 3, 0), row(8, 5, 3, 0));
        when(mapper.upsertInventoryDay(eq(INVENTORY), eq(PRODUCT), eq(SKU), eq(DATE), isNull(),
                eq(108800L), eq(8), eq(2), eq(1), eq(0), eq("published"), eq("onSale"), isNull(), eq("HKP-ops"), any()))
                .thenReturn(1);

        TicketInventoryDayView saved = repository(mapper).updateInventoryDay(INVENTORY,
                new TicketInventoryDayUpdateRequest(108800L, 1, 0, "published", "onSale", null, "HKP-ops"));

        verify(mapper).upsertInventoryDay(eq(INVENTORY), eq(PRODUCT), eq(SKU), eq(DATE), isNull(),
                eq(108800L), eq(8), eq(2), eq(1), eq(0), eq("published"), eq("onSale"), isNull(), eq("HKP-ops"), any());
        assertThat(saved.totalStock()).isEqualTo(8);
        assertThat(saved.soldStock()).isEqualTo(5);
        assertThat(saved.lockedStock()).isEqualTo(3);
        assertThat(saved.availableStock()).isZero();
    }

    @Test
    void batchUpdateShouldUseDisplayedConsumptionOnlyForMinimumTotalWithoutPersistingCounters() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        when(mapper.findInventoryRowByNo(INVENTORY)).thenReturn(row(10, 5, 3, 0));
        when(mapper.updateExistingInventoryDay(eq(INVENTORY), eq(108800L), eq(8), eq(0),
                eq("published"), eq("onSale"), isNull(), eq("HKP-ops"), any())).thenReturn(1);

        TicketInventoryBatchUpdateResponse response = repository(mapper).updateInventoryBatch(new TicketInventoryBatchUpdateRequest(
                List.of(new TicketInventoryBatchUpdateRequest.Item(
                        null, INVENTORY, null, null, null, null, null, null, null, 1, null, null, null, null, null
                )), "HKP-ops"
        ));

        assertThat(response.updatedCount()).isEqualTo(1);
        verify(mapper).updateExistingInventoryDay(eq(INVENTORY), eq(108800L), eq(8), eq(0),
                eq("published"), eq("onSale"), isNull(), eq("HKP-ops"), any());
        verify(mapper, never()).upsertInventoryDay(any(), any(), any(), any(), any(), anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any());
    }

    private static TicketRuntimeMapper batchMapper(TicketRuntimeMapper.TicketInventoryRow row) {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeMapper.TicketProductRow product = product();
        when(mapper.findProductsForInventoryBatch(List.of(PRODUCT))).thenReturn(List.of(product));
        when(mapper.findInventoryRowsByProductCodes(eq(List.of(PRODUCT)), isNull(), eq(DATE), eq(DATE), isNull(), isNull()))
                .thenReturn(List.of(row));
        return mapper;
    }

    private static TicketCalendarBatchResponse.CalendarDayView batch(TicketRuntimeRepository repository) {
        return repository.findInventoryCalendarBatch(new TicketCalendarBatchRequest(
                "miniProgram", List.of(PRODUCT), DATE.toString(), DATE.toString(), DATE.toString(), true
        )).calendars().get(0).days().get(0);
    }

    private static TicketRuntimeRepository repository(TicketRuntimeMapper mapper) {
        return new TicketRuntimeRepository(mapper, JsonMapper.builder().findAndAddModules().build());
    }

    private static TicketRuntimeMapper.TicketProductRow product() {
        TicketRuntimeMapper.TicketProductRow product = mock(TicketRuntimeMapper.TicketProductRow.class);
        when(product.productCode()).thenReturn(PRODUCT);
        when(product.publishStatus()).thenReturn("published");
        when(product.channels()).thenReturn("[\"miniProgram\"]");
        when(product.minPrice()).thenReturn(108800L);
        when(product.skuRules()).thenReturn("[{\"id\":\"" + SKU + "\",\"variantCode\":\"" + SKU
                + "\",\"name\":\"HKP标准票\",\"basePrice\":108800,\"minQuantity\":1,\"maxQuantity\":10,"
                + "\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]");
        return product;
    }

    private static TicketRuntimeMapper.TicketInventoryRow row(int total, int sold, int locked, int safety) {
        return new TicketRuntimeMapper.TicketInventoryRow(
                "HKP-INV-ROW", INVENTORY, PRODUCT, SKU, DATE, null, 108800L, total, sold, locked, safety,
                "published", "onSale", null, "HKP-ops", OffsetDateTime.parse("2026-10-05T10:00:00+08:00")
        );
    }
}
