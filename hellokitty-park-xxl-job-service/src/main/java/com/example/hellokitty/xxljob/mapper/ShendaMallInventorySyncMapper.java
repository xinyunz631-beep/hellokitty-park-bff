package com.example.hellokitty.xxljob.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 深大商城库存增量同步持久化接口。
 */
@Mapper
public interface ShendaMallInventorySyncMapper {

    int updateInventoryRecord(
            @Param("inventoryId") String inventoryId,
            @Param("spuId") String spuId,
            @Param("skuId") String skuId,
            @Param("stock") int stock
    );

    int updateSkuStock(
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
}
