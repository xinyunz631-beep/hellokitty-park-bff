package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryAuditLogView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryBatchUpdateResult;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventorySaleabilityCheckRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventorySaleabilityCheckView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelSharedRecords;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelInventoryAuditLogRow;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelInventoryRow;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelRoomRow;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HotelAdminRepositoryTest {

    private final HotelAdminMapper mapper = mock(HotelAdminMapper.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HotelAdminRepository repository = new HotelAdminRepository(mapper, objectMapper);

    @Test
    void updateInventoryBatchShouldPersistRowsAndAuditLogs() {
        when(mapper.findRoomsForInventory(null, null)).thenReturn(List.of(roomRow("HOTEL-A", "ROOM-A", "PLAN-A")));
        when(mapper.findInventoryRows(eq("HOTEL-A"), eq(null), eq(null), eq(LocalDate.parse("2026-06-22")), eq(LocalDate.parse("2026-06-22")), eq(null)))
                .thenReturn(List.of(inventoryRow("HOTEL-A~ROOM-A~PLAN-A~2026-06-22", 10000L, 2, 0, 0, "onSale")));
        when(mapper.upsertInventoryDay(
                eq("HOTEL-A~ROOM-A~PLAN-A~2026-06-22"),
                eq("HOTEL-A"),
                eq("ROOM-A"),
                eq("PLAN-A"),
                eq(LocalDate.parse("2026-06-22")),
                eq(12000L),
                eq(15000L),
                eq(5),
                eq(0),
                eq(0),
                eq(0),
                eq("restricted"),
                eq(true),
                eq(true),
                eq(false),
                eq(2),
                eq(4),
                eq("批量限制"),
                eq("运营A"),
                any(OffsetDateTime.class)
        )).thenReturn(1);
        when(mapper.insertInventoryAuditLog(
                anyString(),
                anyString(),
                eq("HOTEL-A~ROOM-A~PLAN-A~2026-06-22"),
                eq("HOTEL-A"),
                eq("ROOM-A"),
                eq("PLAN-A"),
                eq(LocalDate.parse("2026-06-22")),
                eq("批量房态处理"),
                anyString(),
                anyString(),
                eq("批量限制"),
                eq("运营A"),
                any(OffsetDateTime.class)
        )).thenReturn(1);

        HotelInventoryBatchUpdateResult result = repository.updateInventoryBatch(new HotelInventoryBatchUpdateRequest(
                "HOTEL-A",
                List.of("ROOM-A"),
                List.of("PLAN-A"),
                "2026-06-22",
                "2026-06-22",
                List.of(),
                "set",
                12000L,
                "set",
                15000L,
                "set",
                5,
                "restricted",
                true,
                true,
                false,
                2,
                4,
                "批量限制",
                "运营A"
        ));

        assertThat(result.affectedDays()).isEqualTo(1);
        assertThat(result.affectedItems()).isEqualTo(1);
        assertThat(result.batchNo()).startsWith("HOTEL-BATCH-");
        verify(mapper).upsertInventoryDay(
                eq("HOTEL-A~ROOM-A~PLAN-A~2026-06-22"),
                eq("HOTEL-A"),
                eq("ROOM-A"),
                eq("PLAN-A"),
                eq(LocalDate.parse("2026-06-22")),
                eq(12000L),
                eq(15000L),
                eq(5),
                eq(0),
                eq(0),
                eq(0),
                eq("restricted"),
                eq(true),
                eq(true),
                eq(false),
                eq(2),
                eq(4),
                eq("批量限制"),
                eq("运营A"),
                any(OffsetDateTime.class)
        );
        verify(mapper).insertInventoryAuditLog(
                anyString(),
                eq(result.batchNo()),
                eq("HOTEL-A~ROOM-A~PLAN-A~2026-06-22"),
                eq("HOTEL-A"),
                eq("ROOM-A"),
                eq("PLAN-A"),
                eq(LocalDate.parse("2026-06-22")),
                eq("批量房态处理"),
                anyString(),
                anyString(),
                eq("批量限制"),
                eq("运营A"),
                any(OffsetDateTime.class)
        );
    }

    @Test
    void checkInventorySaleabilityShouldReturnUnavailableWhenStockInsufficient() {
        when(mapper.findRoomRowByIdentity("ROOM-A")).thenReturn(roomRow("HOTEL-A", "ROOM-A", "PLAN-A"));
        when(mapper.findInventoryRows(
                eq("HOTEL-A"),
                eq("ROOM-A"),
                eq("PLAN-A"),
                eq(LocalDate.parse("2026-07-01")),
                eq(LocalDate.parse("2026-07-01")),
                eq(null)
        )).thenReturn(List.of(inventoryRow("HOTEL-A~ROOM-A~PLAN-A~2026-07-01", 19900L, 1, 0, 0, "onSale")));

        HotelInventorySaleabilityCheckView result = repository.checkInventorySaleability(new HotelInventorySaleabilityCheckRequest(
                "HOTEL-A",
                "ROOM-A",
                "PLAN-A",
                "2026-07-01",
                "2026-07-02",
                2,
                2,
                0
        ));

        assertThat(result.available()).isFalse();
        assertThat(result.unavailableReason()).contains("可售库存不足");
        assertThat(result.minAvailableStock()).isEqualTo(1);
        assertThat(result.nights()).hasSize(1);
        assertThat(result.nights().get(0).price()).isEqualTo(19900L);
    }

    @Test
    void parseApiTimeShouldAcceptDateOnlyAsShanghaiStartOfDay() {
        OffsetDateTime dateOnly = invokeParseApiTime("2026-09-01");
        assertThat(dateOnly.getOffset()).isEqualTo(ZoneOffset.ofHours(8));
        assertThat(dateOnly.toLocalDate()).isEqualTo(LocalDate.parse("2026-09-01"));
        assertThat(dateOnly.toLocalTime()).isEqualTo(LocalTime.MIDNIGHT);

        OffsetDateTime minutePrecision = invokeParseApiTime("2026-09-01 08:30");
        assertThat(minutePrecision.toLocalTime()).isEqualTo(LocalTime.of(8, 30));

        try {
            invokeParseApiTime("09/01/2026");
            throw new AssertionError("expected ADMIN_HOTEL_TIME_INVALID");
        } catch (BizException exception) {
            assertThat(exception.code()).isEqualTo("ADMIN_HOTEL_TIME_INVALID");
        }
    }

    private OffsetDateTime invokeParseApiTime(String value) {
        try {
            Method method = HotelAdminRepository.class.getDeclaredMethod("parseApiTime", String.class);
            method.setAccessible(true);
            return (OffsetDateTime) method.invoke(repository, value);
        } catch (InvocationTargetException exception) {
            if (exception.getCause() instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException(exception.getCause());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Test
    void findInventoryAuditLogsShouldMapRealAuditRows() {
        when(mapper.countInventoryAuditLogs(
                eq("HOTEL-A"),
                eq("ROOM-A"),
                eq("PLAN-A"),
                eq(LocalDate.parse("2026-06-20")),
                eq(LocalDate.parse("2026-06-22"))
        )).thenReturn(1L);
        when(mapper.findInventoryAuditLogRows(
                eq("HOTEL-A"),
                eq("ROOM-A"),
                eq("PLAN-A"),
                eq(LocalDate.parse("2026-06-20")),
                eq(LocalDate.parse("2026-06-22")),
                anyInt(),
                eq(0)
        )).thenReturn(List.of(new HotelInventoryAuditLogRow(
                "1",
                "HOTEL-LOG-1",
                "HOTEL-BATCH-1",
                "HOTEL-A~ROOM-A~PLAN-A~2026-06-22",
                "HOTEL-A",
                "乐园酒店",
                "ROOM-A",
                "豪华大床房",
                "PLAN-A",
                "标准价",
                LocalDate.parse("2026-06-22"),
                "批量房态处理",
                "调整前",
                "调整后",
                "运营A",
                OffsetDateTime.parse("2026-06-22T10:00:00+08:00"),
                "备注"
        )));

        List<HotelInventoryAuditLogView> result = repository.findInventoryAuditLogs(
                "HOTEL-A",
                "ROOM-A",
                "PLAN-A",
                "2026-06-20",
                "2026-06-22",
                1,
                20
        ).list();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).auditId()).isEqualTo("HOTEL-LOG-1");
        assertThat(result.get(0).bizObject()).contains("乐园酒店", "豪华大床房", "标准价", "2026-06-22");
        assertThat(result.get(0).operator()).isEqualTo("运营A");
    }

    private HotelRoomRow roomRow(String hotelId, String roomTypeId, String ratePlanId) {
        return new HotelRoomRow(
                "1",
                roomTypeId,
                hotelId,
                "乐园酒店",
                "room",
                "physical",
                "豪华大床房",
                "湖景",
                null,
                "[]",
                null,
                null,
                null,
                null,
                2,
                0,
                2,
                1,
                "2大1小",
                null,
                "[]",
                "[]",
                1,
                ratePlansJson(roomTypeId, ratePlanId),
                "[]",
                "published",
                "[\"miniProgram\"]",
                OffsetDateTime.parse("2026-06-20T10:00:00+08:00"),
                null,
                "运营A",
                OffsetDateTime.parse("2026-06-20T10:00:00+08:00")
        );
    }

    private HotelInventoryRow inventoryRow(String inventoryNo, long price, int totalStock, int soldStock, int lockedStock, String saleStatus) {
        return new HotelInventoryRow(
                "1",
                inventoryNo,
                "HOTEL-A",
                "乐园酒店",
                "ROOM-A",
                "豪华大床房",
                "PLAN-A",
                "标准价",
                LocalDate.parse(inventoryNo.substring(inventoryNo.lastIndexOf('~') + 1)),
                price,
                15000L,
                totalStock,
                soldStock,
                lockedStock,
                0,
                saleStatus,
                false,
                false,
                false,
                1,
                3,
                null,
                "运营A",
                OffsetDateTime.parse("2026-06-20T10:00:00+08:00")
        );
    }

    private String ratePlansJson(String roomTypeId, String ratePlanId) {
        try {
            return objectMapper.writeValueAsString(List.of(new HotelSharedRecords.RatePlan(
                    ratePlanId,
                    roomTypeId,
                    "标准价",
                    "standard",
                    "perRoomNight",
                    null,
                    null,
                    "按规则取消",
                    "freeBeforeDeadline",
                    "按规则入住",
                    null,
                    10000L,
                    15000L,
                    2,
                    List.of(),
                    null,
                    null,
                    List.of(),
                    "长期有效",
                    0,
                    1,
                    3,
                    List.of(),
                    List.of("miniProgram"),
                    "onSale"
            )));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
