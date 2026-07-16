package com.example.hellokitty.xxljob.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 门票和酒店库存补足持久化接口。
 */
@Mapper
public interface InventoryReplenishmentMapper {

    int replenishTicketInventoryDays(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("targetStock") int targetStock,
            @Param("operator") String operator
    );

    int insertMissingTicketInventoryDays(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("targetStock") int targetStock,
            @Param("operator") String operator
    );

    int replenishHotelRatePlans(
            @Param("targetStock") int targetStock,
            @Param("hotelPriceCent") long hotelPriceCent,
            @Param("operator") String operator
    );

    int replenishHotelInventoryDays(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("targetStock") int targetStock,
            @Param("hotelPriceCent") long hotelPriceCent,
            @Param("operator") String operator,
            @Param("batchNo") String batchNo
    );

    int insertMissingHotelInventoryDays(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("targetStock") int targetStock,
            @Param("hotelPriceCent") long hotelPriceCent,
            @Param("operator") String operator,
            @Param("batchNo") String batchNo
    );
}
