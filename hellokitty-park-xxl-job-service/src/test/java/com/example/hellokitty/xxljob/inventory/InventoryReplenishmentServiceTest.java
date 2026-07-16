package com.example.hellokitty.xxljob.inventory;

import com.example.hellokitty.xxljob.config.InventoryReplenishmentProperties;
import com.example.hellokitty.xxljob.mapper.InventoryReplenishmentMapper;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InventoryReplenishmentServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-07-06T01:02:03.004Z"),
            ZoneId.of("Asia/Shanghai")
    );

    @Test
    void replenishShouldUseDefaultWindowsAndCallMapper() {
        InventoryReplenishmentProperties properties = new InventoryReplenishmentProperties();
        InventoryReplenishmentMapper mapper = mock(InventoryReplenishmentMapper.class);
        InventoryReplenishmentService service = new InventoryReplenishmentService(properties, mapper, FIXED_CLOCK);

        LocalDate startDate = LocalDate.parse("2026-07-06");
        LocalDate ticketEndDate = LocalDate.parse("2027-01-01");
        LocalDate hotelEndDate = LocalDate.parse("2026-09-03");
        when(mapper.replenishTicketInventoryDays(startDate, ticketEndDate, 99999, "xxl-job-inventory-replenishment"))
                .thenReturn(3);
        when(mapper.insertMissingTicketInventoryDays(startDate, ticketEndDate, 99999, "xxl-job-inventory-replenishment"))
                .thenReturn(4);
        when(mapper.replenishHotelRatePlans(99999, 100000L, "xxl-job-inventory-replenishment")).thenReturn(5);
        when(mapper.replenishHotelInventoryDays(startDate, hotelEndDate, 99999, 100000L,
                "xxl-job-inventory-replenishment",
                "HINV-AUTO-20260706090203004")).thenReturn(6);
        when(mapper.insertMissingHotelInventoryDays(startDate, hotelEndDate, 99999, 100000L,
                "xxl-job-inventory-replenishment",
                "HINV-AUTO-20260706090203004")).thenReturn(7);

        InventoryReplenishmentResult result = service.replenishByJobParam("");

        assertThat(result.ticketUpdatedCount()).isEqualTo(3);
        assertThat(result.ticketInsertedCount()).isEqualTo(4);
        assertThat(result.hotelRatePlanUpdatedCount()).isEqualTo(5);
        assertThat(result.hotelInventoryUpdatedCount()).isEqualTo(6);
        assertThat(result.hotelInventoryInsertedCount()).isEqualTo(7);
        assertThat(result.hotelPriceCent()).isEqualTo(100000L);
        assertThat(result.batchNo()).isEqualTo("HINV-AUTO-20260706090203004");
    }

    @Test
    void replenishShouldAllowJobParamOverride() {
        InventoryReplenishmentProperties properties = new InventoryReplenishmentProperties();
        InventoryReplenishmentMapper mapper = mock(InventoryReplenishmentMapper.class);
        InventoryReplenishmentService service = new InventoryReplenishmentService(properties, mapper, FIXED_CLOCK);

        InventoryReplenishmentResult result = service.replenishByJobParam(
                "startDate=2026-07-10,targetStock=88888,ticketDays=2,hotelEndDate=2026-07-15," +
                        "hotelPriceCent=120000,operator=HKP-OPS"
        );

        assertThat(result.ticketStartDate()).isEqualTo(LocalDate.parse("2026-07-10"));
        assertThat(result.ticketEndDate()).isEqualTo(LocalDate.parse("2026-07-11"));
        assertThat(result.hotelEndDate()).isEqualTo(LocalDate.parse("2026-07-15"));
        assertThat(result.targetStock()).isEqualTo(88888);
        assertThat(result.hotelPriceCent()).isEqualTo(120000L);
        verify(mapper).replenishTicketInventoryDays(
                LocalDate.parse("2026-07-10"),
                LocalDate.parse("2026-07-11"),
                88888,
                "HKP-OPS"
        );
        verify(mapper).replenishHotelRatePlans(88888, 120000L, "HKP-OPS");
        verify(mapper).replenishHotelInventoryDays(
                LocalDate.parse("2026-07-10"),
                LocalDate.parse("2026-07-15"),
                88888,
                120000L,
                "HKP-OPS",
                "HINV-AUTO-20260706090203004"
        );
    }

    @Test
    void replenishShouldSkipHotelAfterFixedContractEndDate() {
        InventoryReplenishmentProperties properties = new InventoryReplenishmentProperties();
        InventoryReplenishmentMapper mapper = mock(InventoryReplenishmentMapper.class);
        InventoryReplenishmentService service = new InventoryReplenishmentService(properties, mapper, FIXED_CLOCK);

        LocalDate startDate = LocalDate.parse("2026-09-01");
        LocalDate ticketEndDate = LocalDate.parse("2028-07-06");
        when(mapper.replenishTicketInventoryDays(startDate, ticketEndDate, 99999, "hkp-ops")).thenReturn(3);
        when(mapper.insertMissingTicketInventoryDays(startDate, ticketEndDate, 99999, "hkp-ops")).thenReturn(4);

        InventoryReplenishmentResult result = service.replenishByJobParam(
                "startDate=2026-09-01,ticketEndDate=2028-07-06,hotelEndDate=2026-08-31,operator=hkp-ops"
        );

        assertThat(result.ticketUpdatedCount()).isEqualTo(3);
        assertThat(result.ticketInsertedCount()).isEqualTo(4);
        assertThat(result.hotelRatePlanUpdatedCount()).isZero();
        assertThat(result.hotelInventoryUpdatedCount()).isZero();
        assertThat(result.hotelInventoryInsertedCount()).isZero();
        verify(mapper, never()).replenishHotelRatePlans(99999, 100000L, "hkp-ops");
        verify(mapper, never()).replenishHotelInventoryDays(
                startDate,
                LocalDate.parse("2026-08-31"),
                99999,
                100000L,
                "hkp-ops",
                "HINV-AUTO-20260706090203004"
        );
        verify(mapper, never()).insertMissingHotelInventoryDays(
                startDate,
                LocalDate.parse("2026-08-31"),
                99999,
                100000L,
                "hkp-ops",
                "HINV-AUTO-20260706090203004"
        );
    }
}
