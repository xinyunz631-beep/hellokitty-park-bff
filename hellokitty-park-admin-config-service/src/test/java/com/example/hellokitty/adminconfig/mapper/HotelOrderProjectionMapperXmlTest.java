package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HotelOrderProjectionMapperXmlTest {

    @Test
    void listDetailAndExportSourceShouldProjectCompletedHotelWithoutReplacingRawStatus() throws IOException {
        Configuration configuration = mapperConfiguration();
        for (String method : List.of("findOrders", "findOrderByIdentity")) {
            String sql = sql(configuration, method);
            assertThat(sql).contains("HOTEL_BOOKING", "make_date(", "THEN 'fulfilled'", "THEN 'completed'");
            assertThat(sql).contains("hotel_room_dates.check_out_date > CURRENT_DATE");
            assertThat(sql).containsPattern("\\bo\\.order_status\\s*,");
            assertThat(sql).doesNotContain("UPDATE park_order", "${dateText}");
        }
    }

    @Test
    void completedOrderFilterCountAndListSummaryShouldUseSameHotelProjection() throws IOException {
        Configuration configuration = mapperConfiguration();
        String count = sql(configuration, "countOrders");
        String summary = sql(configuration, "orderListSummary");

        assertThat(count).contains("HOTEL_BOOKING", "hotel_room_dates.check_out_date > CURRENT_DATE", "THEN 'fulfilled'");
        assertThat(summary).contains("summary_rows.frontend_order_status = 'fulfilled'", "HOTEL_BOOKING");
        assertThat(count).containsPattern("END\\s+IN\\s*\\(\\s*\\?\\s*\\)");
    }

    @Test
    void workbenchPendingCountShouldKeepMissingBookingPendingAndExcludeProjectedCompletion() throws IOException {
        String sql = sql(mapperConfiguration(), "workbenchSummary");

        assertThat(sql).contains("AND NOT COALESCE((", "'HOTEL'");
        assertThat(sql).contains("hotel_booking.fulfillment_status", "), '')");
        assertThat(sql).contains("o.order_status IN ('PAID', 'FULFILLING', 'WAIT_USE', 'PART_USED')");
    }

    @Test
    void hotelStayReadShouldExpandSafeDatesAndProtectUnpaidOrAbnormalReservations() throws IOException {
        Configuration configuration = mapperConfiguration();
        for (String method : List.of("countHotelStays", "findHotelStays")) {
            String sql = sql(configuration, method);
            assertThat(sql).contains("i.attributes ->> 'checkInDate'", "i.attributes ->> 'checkOutDate'", "make_date(");
            assertThat(sql).contains("WHEN paid_at IS NULL OR order_status IN ('PENDING_PAYMENT', 'PAYING') THEN 'pending'");
            assertThat(sql).contains("WHEN COALESCE(has_reservation_exception, FALSE) THEN 'exception'");
            assertThat(sql).contains("CURRENT_DATE >= check_out_date::date THEN 'checkedOut'");
            assertThat(sql).doesNotContain("${dateText}", "UPDATE park_order");
        }
    }

    private static Configuration mapperConfiguration() throws IOException {
        Configuration configuration = new Configuration();
        try (InputStream stream = HotelOrderProjectionMapperXmlTest.class.getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            new XMLMapperBuilder(stream, configuration, "mapper/OrderAdminMapper.xml", configuration.getSqlFragments()).parse();
        }
        return configuration;
    }

    private static String sql(Configuration configuration, String method) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("businessType", "hotel");
        parameters.put("businessTypes", List.of("hotel"));
        parameters.put("orderStatuses", List.of("fulfilled"));
        parameters.put("identity", "HKP-HOTEL-PROJECTION-001");
        parameters.put("limit", 20);
        parameters.put("offset", 0);
        return configuration.getMappedStatement(OrderAdminMapper.class.getName() + "." + method)
                .getBoundSql(parameters).getSql();
    }
}
