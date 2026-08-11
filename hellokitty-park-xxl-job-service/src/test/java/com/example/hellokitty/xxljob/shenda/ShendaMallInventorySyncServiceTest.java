package com.example.hellokitty.xxljob.shenda;

import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import com.example.hellokitty.xxljob.mapper.ShendaMallInventorySyncMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShendaMallInventorySyncServiceTest {

    @Test
    void syncServiceShouldBeCreatedBySpringWhenTestConstructorExists() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ShendaMallInventorySyncProperties.class, ShendaMallInventorySyncProperties::new);
            context.registerBean(ShendaMallInventoryClient.class, () -> mock(ShendaMallInventoryClient.class));
            context.registerBean(ShendaMallInventorySyncMapper.class, () -> mock(ShendaMallInventorySyncMapper.class));
            context.registerBean(ObjectMapper.class, () -> JsonMapper.builder().findAndAddModules().build());
            context.registerBean(ShendaMallInventorySyncService.class);

            context.refresh();

            assertThat(context.getBean(ShendaMallInventorySyncService.class)).isNotNull();
        }
    }

    @Test
    void syncMallShouldUseStorageCountMethodAndParseUppercaseData() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setStorageCode("001041");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041")))
                .thenReturn(storageCountResponse("11012009607", 15));
        when(mapper.countMatchingLocalItem("", "", "11012009607", "")).thenReturn(1);
        when(mapper.updateInventoryRecord("", "", "", "11012009607", "", 15)).thenReturn(1);
        when(mapper.updateSkuStock("", "", "11012009607", "", 15)).thenReturn(1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallMethodName()).isEqualTo("getStorageCountInfo");
        assertThat(result.hotelMethodName()).isEqualTo("disabled");
        assertThat(result.mallFetchedCount()).isEqualTo(1);
        assertThat(result.mallMatchedCount()).isEqualTo(1);
        assertThat(result.mallUpdatedCount()).isEqualTo(1);
        assertThat(result.mallSkippedCount()).isZero();
        assertThat(result.hotelFetchedCount()).isZero();
    }

    @Test
    void syncMallShouldMapLegacyMethodNamesBeforeCallingShenda() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("MALL_GOODS_STOCK_QUERY");
        properties.setHotelMethodName("HOTEL_ROOM_STOCK_QUERY");
        properties.setStorageCode("001041");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041")))
                .thenReturn(storageCountResponse("11012009607", 15));

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallMethodName()).isEqualTo("getStorageCountInfo");
        assertThat(result.hotelMethodName()).isEqualTo("disabled");
        assertThat(result.mallFetchedCount()).isEqualTo(1);
        assertThat(result.mallSkippedCount()).isEqualTo(1);
        verify(client, never()).callMethod(eq("MALL_GOODS_STOCK_QUERY"), eq(Map.of()));
        verify(client, never()).callMethod(eq("HOTEL_ROOM_STOCK_QUERY"), eq(Map.of()));
    }

    @Test
    void syncMallShouldInsertMallGoodsMasterAndLocalProduct() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("getJxcGoodsInfo");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getJxcGoodsInfo", Map.of()))
                .thenReturn(goodsInfoResponse("20100066527", "Hello Kitty 发箍", "10702", "50.00"));
        when(mapper.countMatchingLocalItem("", "", "20100066527", "")).thenReturn(0, 1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallFetchedCount()).isEqualTo(1);
        assertThat(result.mallMatchedCount()).isEqualTo(1);
        assertThat(result.mallUpdatedCount()).isZero();
        assertThat(result.mallSkippedCount()).isZero();
        verify(mapper).upsertShendaGoodsMaster(
                eq("20100066527"),
                eq("Hello Kitty 发箍"),
                eq("10702"),
                eq("291048"),
                eq(""),
                eq(5000L),
                eq(""),
                eq("MALL"),
                eq("getJxcGoodsInfo"),
                anyString()
        );
        verify(mapper).upsertMallProductFromShendaMaster("20100066527", 0, false);
        verify(mapper).upsertMallSkuFromShendaMaster("20100066527", 0, false);
        verify(mapper).upsertMallInventoryFromShendaMaster("20100066527", 0, false);
        verify(mapper, never()).updateInventoryRecord(anyString(), anyString(), anyString(), anyString(), anyString(), eq(0));
    }

    @Test
    void syncMallShouldInsertDiningGoodsWhenTypeConfigured() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("getJxcGoodsInfo");
        properties.setHotelMethodName("disabled");
        properties.setDiningGoodsTypeCodes(List.of("20901"));
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getJxcGoodsInfo", Map.of()))
                .thenReturn(goodsInfoResponse("DINING001", "餐饮兑换商品", "20901", "18"));
        when(mapper.countMatchingLocalItem("", "", "DINING001", "")).thenReturn(0, 1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallFetchedCount()).isEqualTo(1);
        assertThat(result.mallMatchedCount()).isEqualTo(1);
        verify(mapper).upsertShendaGoodsMaster(
                eq("DINING001"),
                eq("餐饮兑换商品"),
                eq("20901"),
                eq("291048"),
                eq(""),
                eq(1800L),
                eq(""),
                eq("DINING"),
                eq("getJxcGoodsInfo"),
                anyString()
        );
        verify(mapper).upsertMallProductFromShendaMaster("DINING001", 0, false);
    }

    @Test
    void syncMallShouldSkipUnsupportedGoodsType() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("getJxcGoodsInfo");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getJxcGoodsInfo", Map.of()))
                .thenReturn(goodsInfoResponse("HOTEL001", "酒店套餐", "99999", "188"));

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallFetchedCount()).isZero();
        assertThat(result.mallMatchedCount()).isZero();
        verify(mapper, never()).upsertShendaGoodsMaster(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyLong(),
                anyString(), anyString(), anyString(), anyString()
        );
        verify(mapper, never()).upsertMallProductFromShendaMaster(anyString(), eq(0), eq(false));
    }

    @Test
    void syncMallShouldCreateLocalProductFromMasterBeforeStockUpdate() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setStorageCode("001041");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041")))
                .thenReturn(storageCountResponse("20100066527", 7));
        when(client.callMethod("getJxcGoodsInfoByGoodsCode", Map.of("v_sGoodsCode", "20100066527")))
                .thenReturn(goodsInfoResponse("20100066527", "库存同步补录商品", "10701", "28.50"));
        when(mapper.countMatchingLocalItem("", "", "20100066527", "")).thenReturn(0, 1);
        when(mapper.updateInventoryRecord("", "", "", "20100066527", "", 7)).thenReturn(1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallFetchedCount()).isEqualTo(1);
        assertThat(result.mallMatchedCount()).isEqualTo(1);
        assertThat(result.mallUpdatedCount()).isEqualTo(1);
        verify(client).callMethod("getJxcGoodsInfoByGoodsCode", Map.of("v_sGoodsCode", "20100066527"));
        verify(mapper).upsertShendaGoodsMaster(
                eq("20100066527"),
                eq("库存同步补录商品"),
                eq("10701"),
                eq("291048"),
                eq(""),
                eq(2850L),
                eq(""),
                eq("MALL"),
                eq("getJxcGoodsInfoByGoodsCode"),
                anyString()
        );
        verify(mapper).upsertMallProductFromShendaMaster("20100066527", 7, true);
        verify(mapper).upsertMallSkuFromShendaMaster("20100066527", 7, true);
        verify(mapper).upsertMallInventoryFromShendaMaster("20100066527", 7, true);
        verify(mapper).updateInventoryRecord("", "", "", "20100066527", "", 7);
    }

    @Test
    void syncMallShouldReportInsertedAndUpdatedProducts() throws Exception {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setStorageCode("001041");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041")))
                .thenReturn(storageCountResponse(
                        Map.of("GOODSCODE", "11012009607", "LEFTCOUNT", "15"),
                        Map.of("GOODSCODE", "20100066527", "LEFTCOUNT", "7")
                ));
        when(client.callMethod("getJxcGoodsInfoByGoodsCode", Map.of("v_sGoodsCode", "20100066527")))
                .thenReturn(goodsInfoResponse("20100066527", "库存同步补录商品", "10701", "28.50"));
        when(mapper.countMatchingLocalItem("", "", "11012009607", "")).thenReturn(1);
        when(mapper.countMatchingLocalItem("", "", "20100066527", "")).thenReturn(0, 1);
        when(mapper.updateInventoryRecord("", "", "", "11012009607", "", 15)).thenReturn(1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallFetchedCount()).isEqualTo(2);
        assertThat(result.mallMatchedCount()).isEqualTo(2);
        assertThat(result.mallUpdatedCount()).isEqualTo(1);
        assertThat(result.mallSkippedCount()).isZero();
        assertThat(result.getClass().getMethod("mallInsertedItems").invoke(result))
                .asList()
                .extracting("productCode", "goodsName", "stock")
                .containsExactly(tuple("20100066527", "库存同步补录商品", 7));
        assertThat(result.getClass().getMethod("mallUpdatedItems").invoke(result))
                .asList()
                .extracting("productCode", "goodsName", "stock")
                .containsExactly(tuple("11012009607", "", 15));
    }

    private ShendaMallInventorySyncService service(
            ShendaMallInventorySyncProperties properties,
            ShendaMallInventoryClient client,
            ShendaMallInventorySyncMapper mapper
    ) {
        return new ShendaMallInventorySyncService(properties, client, mapper,
                JsonMapper.builder().findAndAddModules().build());
    }

    @Test
    void syncMallShouldPaginateStorageCountUntilShortPage() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setStorageCode("001041");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041")))
                .thenReturn(storageCountRows("HKPG", 1, 100));
        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041", "v_nStartIndex", "100")))
                .thenReturn(storageCountRows("HKPG", 101, 200));
        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041", "v_nStartIndex", "200")))
                .thenReturn(storageCountRows("HKPG", 201, 250));
        when(mapper.countMatchingLocalItem(any(), any(), any(), any())).thenReturn(1);
        when(mapper.updateInventoryRecord(any(), any(), any(), any(), any(), anyInt())).thenReturn(1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.mallFetchedCount()).isEqualTo(250);
        assertThat(result.mallMatchedCount()).isEqualTo(250);
        verify(client).callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041"));
        verify(client).callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041", "v_nStartIndex", "100"));
        verify(client).callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041", "v_nStartIndex", "200"));
        verify(client, times(3)).callMethod(eq("getStorageCountInfo"), any());
    }

    @Test
    void syncMallShouldFailWithoutUpdatingWhenShendaWrapsBeforeAllRowsReturn() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setStorageCode("001041");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041")))
                .thenReturn(storageCountRowsWithRemaining("HKPG", 1, 100, 150));
        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041", "v_nStartIndex", "100")))
                .thenReturn(storageCountRowsWithRemaining("HKPG", 101, 200, 50));
        // 深大未返回完时回卷第一页，必须整批失败，避免部分库存入库却误报同步成功。
        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041", "v_nStartIndex", "200")))
                .thenReturn(storageCountRowsWithRemaining("HKPG", 1, 100, 150));

        assertThatThrownBy(() -> service.syncByJobParam(null))
                .hasMessageContaining("深大库存分页未完整返回");

        verify(client, times(3)).callMethod(eq("getStorageCountInfo"), any());
        verify(mapper, never()).updateInventoryRecord(any(), any(), any(), any(), any(), anyInt());
        verify(mapper, never()).updateSkuStock(any(), any(), any(), any(), anyInt());
    }

    @Test
    void syncMallShouldFailWhenShortPageStillReportsRemainingRows() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setStorageCode("001041");
        properties.setHotelMethodName("disabled");
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, mapper);

        when(client.callMethod("getStorageCountInfo", Map.of("v_sStorageCode", "001041")))
                .thenReturn(storageCountRowsWithRemaining("HKPG", 1, 20, 5));

        assertThatThrownBy(() -> service.syncByJobParam(null))
                .hasMessageContaining("深大库存分页未完整返回");

        verify(mapper, never()).updateInventoryRecord(any(), any(), any(), any(), any(), anyInt());
    }

    private Map<String, Object> storageCountRows(String prefix, int fromInclusive, int toInclusive) {
        return storageCountRowsWithRemaining(prefix, fromInclusive, toInclusive, null);
    }

    private Map<String, Object> storageCountRowsWithRemaining(
            String prefix,
            int fromInclusive,
            int toInclusive,
            Integer remainingCount
    ) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int index = fromInclusive; index <= toInclusive; index++) {
            rows.add(Map.of(
                    "FID", "291048",
                    "GOODSCODE", prefix + index,
                    "STORAGECODE", "001041",
                    "LEFTCOUNT", "1"
            ));
        }
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("v_sRet", "True");
        data.put("v_sMsg", "访问成功");
        if (remainingCount != null) {
            data.put("v_sleftcount", String.valueOf(remainingCount));
        }
        data.put("DATA", rows);
        return Map.of(
                "SUCCESS", "True",
                "DATA", data
        );
    }

    private Map<String, Object> storageCountResponse(String goodsCode, int leftCount) {
        return storageCountResponse(Map.of(
                "FID", "291048",
                "GOODSCODE", goodsCode,
                "STORAGECODE", "001041",
                "LEFTCOUNT", String.valueOf(leftCount)
        ));
    }

    private Map<String, Object> storageCountResponse(Map<String, Object>... rows) {
        return Map.of(
                "SUCCESS", "True",
                "DATA", Map.of(
                        "v_sRet", "True",
                        "v_sMsg", "访问成功",
                        "v_sLeftCount", "0",
                        "DATA", List.of(rows)
                )
        );
    }

    private Map<String, Object> goodsInfoResponse(String goodsCode, String goodsName, String goodsType, String sellPrice) {
        return Map.of(
                "SUCCESS", "True",
                "DATA", Map.of(
                        "v_sRet", "True",
                        "v_sMsg", "访问成功",
                        "DATA", List.of(Map.of(
                                "FID", "291048",
                                "GOODSCODE", goodsCode,
                                "GOODSNAME", goodsName,
                                "GOODSTYPE", goodsType,
                                "SELLPRICE", sellPrice
                        ))
                )
        );
    }
}
