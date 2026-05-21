package com.example.hellokitty.thirdparty.client;

import com.example.hellokitty.thirdparty.dto.InventoryCheckRequest;
import com.example.hellokitty.thirdparty.dto.InventoryCheckResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 外部库存系统的 Feign 客户端。
 */
@FeignClient(name = "external-inventory-api", url = "${external.inventory.url:http://localhost:19090}")
public interface InventoryExternalClient {

    /**
     * 调用外部库存系统检查指定 SKU 是否可履约。
     */
    @PostMapping("/api/inventory/check")
    InventoryCheckResponse checkInventory(@RequestBody InventoryCheckRequest request);
}
