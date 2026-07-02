package com.example.hellokitty.xxljob.shenda;

import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import com.example.hellokitty.xxljob.mapper.ShendaMallInventorySyncMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShendaMallInventorySyncServiceTest {

    @Test
    void syncServiceShouldBeCreatedBySpringWhenTestConstructorExists() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ShendaMallInventorySyncProperties.class, ShendaMallInventorySyncProperties::new);
            context.registerBean(ShendaMallInventoryClient.class, () -> mock(ShendaMallInventoryClient.class));
            context.registerBean(H5MallSalesClient.class, () -> mock(H5MallSalesClient.class));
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
    void syncMallShouldUpdateH5SalesCountWhenEnabled() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("disabled");
        properties.setHotelMethodName("disabled");
        properties.setH5SalesSyncEnabled(true);
        properties.setH5MallPageSize(100);
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        H5MallSalesClient h5MallSalesClient = mock(H5MallSalesClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, h5MallSalesClient, mapper);

        when(h5MallSalesClient.searchProducts(0, 100)).thenReturn(Map.of(
                "listSize", 1,
                "productList", List.of(Map.of(
                        "productId", "10707067103",
                        "quantity", "26.000000"
                ))
        ));
        when(mapper.countMatchingMallProduct("10707067103")).thenReturn(1);
        when(mapper.updateMallProductSalesSnapshot("10707067103", 26)).thenReturn(1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.h5SalesSource()).isEqualTo("h5-searchProduct");
        assertThat(result.h5SalesFetchedCount()).isEqualTo(1);
        assertThat(result.h5SalesMatchedCount()).isEqualTo(1);
        assertThat(result.h5SalesUpdatedCount()).isEqualTo(1);
        assertThat(result.h5SalesSkippedCount()).isZero();
        verify(mapper).updateMallProductSalesSnapshot("10707067103", 26);
    }

    @Test
    void syncMallShouldReadH5SalesByPageIndex() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("disabled");
        properties.setHotelMethodName("disabled");
        properties.setH5SalesSyncEnabled(true);
        properties.setH5MallPageSize(2);
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        H5MallSalesClient h5MallSalesClient = mock(H5MallSalesClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        ShendaMallInventorySyncService service = service(properties, client, h5MallSalesClient, mapper);

        when(h5MallSalesClient.searchProducts(0, 2)).thenReturn(Map.of(
                "listSize", 3,
                "productList", List.of(
                        Map.of("productId", "10707067102", "quantity", "18.000000"),
                        Map.of("productId", "10707067103", "quantity", "26.000000")
                )
        ));
        when(h5MallSalesClient.searchProducts(1, 2)).thenReturn(Map.of(
                "listSize", 3,
                "productList", List.of(Map.of(
                        "productId", "9080050461",
                        "quantity", "13.000000"
                ))
        ));
        when(mapper.countMatchingMallProduct("10707067102")).thenReturn(1);
        when(mapper.countMatchingMallProduct("10707067103")).thenReturn(1);
        when(mapper.countMatchingMallProduct("9080050461")).thenReturn(1);
        when(mapper.updateMallProductSalesSnapshot("10707067102", 18)).thenReturn(1);
        when(mapper.updateMallProductSalesSnapshot("10707067103", 26)).thenReturn(1);
        when(mapper.updateMallProductSalesSnapshot("9080050461", 13)).thenReturn(1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.h5SalesFetchedCount()).isEqualTo(3);
        assertThat(result.h5SalesMatchedCount()).isEqualTo(3);
        assertThat(result.h5SalesUpdatedCount()).isEqualTo(3);
        assertThat(result.h5SalesSkippedCount()).isZero();
        verify(h5MallSalesClient).searchProducts(0, 2);
        verify(h5MallSalesClient).searchProducts(1, 2);
        verify(h5MallSalesClient, never()).searchProducts(2, 2);
    }

    @Test
    void syncMallShouldKeepH5SalesSyncBeforeStopDate() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("disabled");
        properties.setHotelMethodName("disabled");
        properties.setH5SalesSyncEnabled(true);
        properties.setH5SalesSyncStopDate(LocalDate.parse("2026-07-15"));
        properties.setH5MallPageSize(100);
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        H5MallSalesClient h5MallSalesClient = mock(H5MallSalesClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-07-14T04:00:00Z"), ZoneId.of("Asia/Shanghai"));
        ShendaMallInventorySyncService service = service(properties, client, h5MallSalesClient, mapper, clock);

        when(h5MallSalesClient.searchProducts(0, 100)).thenReturn(Map.of(
                "listSize", 1,
                "productList", List.of(Map.of(
                        "productId", "9080050461",
                        "quantity", "13.000000"
                ))
        ));
        when(mapper.countMatchingMallProduct("9080050461")).thenReturn(1);
        when(mapper.updateMallProductSalesSnapshot("9080050461", 13)).thenReturn(1);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.h5SalesSource()).isEqualTo("h5-searchProduct");
        assertThat(result.h5SalesUpdatedCount()).isEqualTo(1);
        verify(h5MallSalesClient).searchProducts(0, 100);
    }

    @Test
    void syncMallShouldStopH5SalesSyncOnStopDate() {
        ShendaMallInventorySyncProperties properties = new ShendaMallInventorySyncProperties();
        properties.setMallMethodName("disabled");
        properties.setHotelMethodName("disabled");
        properties.setH5SalesSyncEnabled(true);
        properties.setH5SalesSyncStopDate(LocalDate.parse("2026-07-15"));
        properties.setH5MallPageSize(100);
        ShendaMallInventoryClient client = mock(ShendaMallInventoryClient.class);
        H5MallSalesClient h5MallSalesClient = mock(H5MallSalesClient.class);
        ShendaMallInventorySyncMapper mapper = mock(ShendaMallInventorySyncMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-07-15T00:00:00Z"), ZoneId.of("Asia/Shanghai"));
        ShendaMallInventorySyncService service = service(properties, client, h5MallSalesClient, mapper, clock);

        ShendaMallInventorySyncResult result = service.syncByJobParam(null);

        assertThat(result.h5SalesSource()).isEqualTo("disabled");
        assertThat(result.h5SalesFetchedCount()).isZero();
        verify(h5MallSalesClient, never()).searchProducts(anyInt(), anyInt());
    }

    private ShendaMallInventorySyncService service(
            ShendaMallInventorySyncProperties properties,
            ShendaMallInventoryClient client,
            ShendaMallInventorySyncMapper mapper
    ) {
        return service(properties, client, mock(H5MallSalesClient.class), mapper);
    }

    private ShendaMallInventorySyncService service(
            ShendaMallInventorySyncProperties properties,
            ShendaMallInventoryClient client,
            H5MallSalesClient h5MallSalesClient,
            ShendaMallInventorySyncMapper mapper
    ) {
        return new ShendaMallInventorySyncService(properties, client, h5MallSalesClient, mapper,
                JsonMapper.builder().findAndAddModules().build());
    }

    private ShendaMallInventorySyncService service(
            ShendaMallInventorySyncProperties properties,
            ShendaMallInventoryClient client,
            H5MallSalesClient h5MallSalesClient,
            ShendaMallInventorySyncMapper mapper,
            Clock clock
    ) {
        return new ShendaMallInventorySyncService(properties, client, h5MallSalesClient, mapper,
                JsonMapper.builder().findAndAddModules().build(), clock);
    }

    private Map<String, Object> storageCountResponse(String goodsCode, int leftCount) {
        return Map.of(
                "SUCCESS", "True",
                "DATA", Map.of(
                        "v_sRet", "True",
                        "v_sMsg", "访问成功",
                        "v_sLeftCount", "0",
                        "DATA", List.of(Map.of(
                                "FID", "291048",
                                "GOODSCODE", goodsCode,
                                "STORAGECODE", "001041",
                                "LEFTCOUNT", String.valueOf(leftCount)
                        ))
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
