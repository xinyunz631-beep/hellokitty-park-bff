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

    int upsertShendaGoodsMaster(
            @Param("goodsCode") String goodsCode,
            @Param("goodsName") String goodsName,
            @Param("goodsType") String goodsType,
            @Param("externalFid") String externalFid,
            @Param("model") String model,
            @Param("sellPriceCent") long sellPriceCent,
            @Param("brandName") String brandName,
            @Param("businessScene") String businessScene,
            @Param("sourceMethod") String sourceMethod,
            @Param("rawPayload") String rawPayload
    );

    int upsertMallProductFromShendaMaster(
            @Param("productCode") String productCode,
            @Param("stock") int stock,
            @Param("stockPresent") boolean stockPresent
    );

    int upsertMallSkuFromShendaMaster(
            @Param("productCode") String productCode,
            @Param("stock") int stock,
            @Param("stockPresent") boolean stockPresent
    );

    int upsertMallInventoryFromShendaMaster(
            @Param("productCode") String productCode,
            @Param("stock") int stock,
            @Param("stockPresent") boolean stockPresent
    );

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

    int countMatchingMallProduct(@Param("productCode") String productCode);

    int updateMallProductSalesSnapshot(
            @Param("productCode") String productCode,
            @Param("salesCount") int salesCount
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
