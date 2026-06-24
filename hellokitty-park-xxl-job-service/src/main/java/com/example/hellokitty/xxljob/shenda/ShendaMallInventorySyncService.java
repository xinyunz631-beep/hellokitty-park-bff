package com.example.hellokitty.xxljob.shenda;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import com.example.hellokitty.xxljob.mapper.ShendaMallInventorySyncMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 深大商城商品基础信息库存同步业务。
 */
@Service
public class ShendaMallInventorySyncService {

    private static final Logger log = LoggerFactory.getLogger(ShendaMallInventorySyncService.class);

    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {
    };

    private final ShendaMallInventorySyncProperties properties;

    private final ShendaMallInventoryClient client;

    private final ShendaMallInventorySyncMapper mapper;

    private final ObjectMapper objectMapper;

    public ShendaMallInventorySyncService(
            ShendaMallInventorySyncProperties properties,
            ShendaMallInventoryClient client,
            ShendaMallInventorySyncMapper mapper,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.client = client;
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ShendaMallInventorySyncResult syncByJobParam(String jobParam) {
        String methodName = StringUtils.hasText(jobParam) ? jobParam.trim() : properties.getMethodName();
        Map<String, Object> fields = client.callMethod(methodName, Map.of());
        List<ShendaMallInventoryItem> items = extractItems(fields);
        int matchedCount = 0;
        int updatedCount = 0;
        int skippedCount = 0;
        for (ShendaMallInventoryItem item : items) {
            if (!matchesLocalItem(item)) {
                skippedCount++;
                continue;
            }
            matchedCount++;
            updatedCount += updateStockIfChanged(item);
        }
        ShendaMallInventorySyncResult result = new ShendaMallInventorySyncResult(
                methodName,
                items.size(),
                matchedCount,
                updatedCount,
                skippedCount
        );
        log.info("shenda.mall.inventory.sync.completed result={}", result);
        return result;
    }

    private int updateStockIfChanged(ShendaMallInventoryItem item) {
        int updated = mapper.updateInventoryRecord(
                text(item.inventoryId()),
                text(item.spuId()),
                text(item.skuId()),
                item.stock()
        );
        if (updated > 0) {
            return updated;
        }
        return mapper.updateSkuStock(
                text(item.spuId()),
                text(item.skuId()),
                text(item.productCode()),
                text(item.barcode()),
                item.stock()
        );
    }

    private boolean matchesLocalItem(ShendaMallInventoryItem item) {
        int count = mapper.countMatchingLocalItem(
                text(item.spuId()),
                text(item.skuId()),
                text(item.productCode()),
                text(item.barcode())
        );
        return count > 0;
    }

    private List<ShendaMallInventoryItem> extractItems(Map<String, Object> fields) {
        Object payload = firstValue(fields, "data", "rows", "list", "items", "OUTPARAMS", "outParams");
        List<Map<String, Object>> rows = normalizeRows(payload);
        List<ShendaMallInventoryItem> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            int stock = nonNegativeInt(firstValue(row, "stock", "qty", "quantity", "inventory", "kcsl", "KCSL"));
            items.add(new ShendaMallInventoryItem(
                    text(firstValue(row, "inventoryId", "inventory_id", "storeSkuId")),
                    text(firstValue(row, "spuId", "spu_id", "productId", "goodsId")),
                    text(firstValue(row, "skuId", "sku_id", "skuCode", "skuNo")),
                    text(firstValue(row, "productCode", "goodsCode", "itemCode", "barcode")),
                    text(firstValue(row, "barcode", "barCode", "goodsBarcode")),
                    stock
            ));
        }
        return items;
    }

    private List<Map<String, Object>> normalizeRows(Object payload) {
        if (payload instanceof Collection<?> collection) {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Object item : collection) {
                if (item instanceof Map<?, ?> map) {
                    rows.add(toStringMap(map));
                }
            }
            return rows;
        }
        if (payload instanceof Map<?, ?> map) {
            return normalizeRows(firstValue(toStringMap(map), "data", "rows", "list", "items"));
        }
        if (payload instanceof String text && StringUtils.hasText(text)) {
            try {
                return objectMapper.readValue(text, LIST_MAP_TYPE);
            } catch (JacksonException exception) {
                throw new BizException("XXL_SHENDA_INVENTORY_PARSE_FAILED", "深大库存响应解析失败");
            }
        }
        return List.of();
    }

    private Map<String, Object> toStringMap(Map<?, ?> map) {
        Map<String, Object> next = new LinkedHashMap<>();
        map.forEach((key, value) -> next.put(String.valueOf(key), value));
        return next;
    }

    private Object firstValue(Map<String, Object> fields, String... keys) {
        if (fields == null) {
            return null;
        }
        for (String key : keys) {
            Object value = fields.get(key);
            if (value != null && StringUtils.hasText(String.valueOf(value))) {
                return value;
            }
        }
        return null;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private int nonNegativeInt(Object value) {
        if (value == null) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(String.valueOf(value).trim()));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
