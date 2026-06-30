package com.example.hellokitty.xxljob.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 深大商城/酒店库存增量同步持久化接口。
 */
@Mapper
public interface ShendaMallInventorySyncMapper {

    int updateInventoryRecord(
            @Param("inventoryId") String inventoryId,
            @Param("spuId") String spuId,
            @Param("skuId") String skuId,
            @Param("productCode") String productCode,
            @Param("barcode") String barcode,
            @Param("stock") int stock
    );

    int updateSkuStock(
            @Param("spuId") String spuId,
            @Param("skuId") String skuId,
            @Param("productCode") String productCode,
            @Param("barcode") String barcode,
            @Param("stock") int stock
    );

    int updateProductSkuSnapshot(
            @Param("spuId") String spuId,
            @Param("skuId") String skuId,
            @Param("productCode") String productCode,
            @Param("barcode") String barcode,
            @Param("stock") int stock
    );

    int countMatchingLocalItem(
            @Param("spuId") String spuId,
            @Param("skuId") String skuId,
            @Param("productCode") String productCode,
            @Param("barcode") String barcode
    );

    int updateHotelInventoryDay(
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("inventoryDate") LocalDate inventoryDate,
            @Param("availableStock") int availableStock
    );

    int countMatchingHotelInventoryDay(
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("inventoryDate") LocalDate inventoryDate
    );

    List<String> listShendaMallGoodsCodes(@Param("limit") int limit);
}
