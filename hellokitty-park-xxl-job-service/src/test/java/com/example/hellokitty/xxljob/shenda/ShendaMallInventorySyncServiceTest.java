package com.example.hellokitty.xxljob.shenda;

import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import com.example.hellokitty.xxljob.mapper.ShendaMallInventorySyncMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShendaMallInventorySyncServiceTest {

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

    private ShendaMallInventorySyncService service(
            ShendaMallInventorySyncProperties properties,
            ShendaMallInventoryClient client,
            ShendaMallInventorySyncMapper mapper
    ) {
        return new ShendaMallInventorySyncService(properties, client, mapper,
                JsonMapper.builder().findAndAddModules().build());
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
}
