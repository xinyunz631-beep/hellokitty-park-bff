package com.example.hellokitty.order.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 订单服务读取后台可售商品、票务库存和酒店房态配置。
 */
@Mapper
public interface OrderCatalogMapper {

    CatalogItemRow findTicketItem(
            @Param("productCode") String productCode,
            @Param("skuId") String skuId,
            @Param("visitDate") LocalDate visitDate
    );

    CatalogItemRow findMallItem(
            @Param("itemId") String itemId,
            @Param("skuId") String skuId,
            @Param("channel") String channel
    );

    List<CatalogItemRow> findHotelNightItems(
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("checkInDate") LocalDate checkInDate,
            @Param("checkOutDate") LocalDate checkOutDate
    );

    String findOrderItemImage(
            @Param("sceneType") String sceneType,
            @Param("itemId") String itemId,
            @Param("skuId") String skuId,
            @Param("categoryId") String categoryId
    );

    /**
     * POS 线下同步商品名回填：优先商城标题，其次深大商品主数据名称。
     */
    String findPosCatalogItemName(@Param("itemId") String itemId);

    /**
     * POS 同步时主数据缺失，按深大商品详情补录名称，供后续订单明细回填。
     */
    int upsertPosShendaGoodsMaster(
            @Param("goodsCode") String goodsCode,
            @Param("goodsName") String goodsName,
            @Param("goodsType") String goodsType,
            @Param("externalFid") String externalFid,
            @Param("model") String model,
            @Param("sellPriceCent") Long sellPriceCent,
            @Param("brandName") String brandName,
            @Param("businessScene") String businessScene,
            @Param("sourceMethod") String sourceMethod,
            @Param("rawPayload") String rawPayload
    );

    int increaseMallProductSales(
            @Param("productCode") String productCode,
            @Param("quantity") int quantity
    );

    int decreaseMallProductSales(
            @Param("productCode") String productCode,
            @Param("quantity") int quantity
    );

    record CatalogItemRow(
            String inventoryKey,
            String itemId,
            String skuId,
            String itemName,
            String itemType,
            String categoryId,
            String brandId,
            long unitPriceCent,
            int availableStock,
            String dailySaleStartTime,
            String dailySaleEndTime,
            String attributes
    ) {
    }
}
