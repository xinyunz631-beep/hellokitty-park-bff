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

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 深大商城商品和酒店房态库存同步业务。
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
        SyncMethods methods = resolveMethods(jobParam);
        SyncStats mallStats = syncMall(methods.mallMethodName());
        SyncStats hotelStats = syncHotel(methods.hotelMethodName());
        ShendaMallInventorySyncResult result = new ShendaMallInventorySyncResult(
                methods.mallMethodName(),
                methods.hotelMethodName(),
                mallStats.fetchedCount(),
                mallStats.matchedCount(),
                mallStats.updatedCount(),
                mallStats.skippedCount(),
                hotelStats.fetchedCount(),
                hotelStats.matchedCount(),
                hotelStats.updatedCount(),
                hotelStats.skippedCount()
        );
        log.info("shenda.inventory.sync.completed result={}", result);
        return result;
    }

    private SyncStats syncMall(String methodName) {
        if (disabledMethod(methodName)) {
            return SyncStats.empty();
        }
        Map<String, Object> fields = client.callMethod(methodName, Map.of());
        List<ShendaMallInventoryItem> items = extractMallItems(fields);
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
        return new SyncStats(
                items.size(),
                matchedCount,
                updatedCount,
                skippedCount
        );
    }

    private SyncStats syncHotel(String methodName) {
        if (disabledMethod(methodName)) {
            return SyncStats.empty();
        }
        Map<String, Object> fields = client.callMethod(methodName, Map.of());
        List<ShendaMallInventoryItem> items = extractHotelItems(fields);
        int matchedCount = 0;
        int updatedCount = 0;
        int skippedCount = 0;
        for (ShendaMallInventoryItem item : items) {
            LocalDate inventoryDate = parseDate(item.inventoryDate());
            if (!matchesHotelInventory(item, inventoryDate)) {
                skippedCount++;
                continue;
            }
            matchedCount++;
            updatedCount += mapper.updateHotelInventoryDay(
                    text(item.hotelId()),
                    text(item.roomTypeId()),
                    text(item.ratePlanId()),
                    inventoryDate,
                    item.stock()
            );
        }
        return new SyncStats(
                items.size(),
                matchedCount,
                updatedCount,
                skippedCount
        );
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

    private boolean matchesHotelInventory(ShendaMallInventoryItem item, LocalDate inventoryDate) {
        if (inventoryDate == null
                || !StringUtils.hasText(item.hotelId())
                || !StringUtils.hasText(item.roomTypeId())
                || !StringUtils.hasText(item.ratePlanId())) {
            return false;
        }
        int count = mapper.countMatchingHotelInventoryDay(
                text(item.hotelId()),
                text(item.roomTypeId()),
                text(item.ratePlanId()),
                inventoryDate
        );
        return count > 0;
    }

    private List<ShendaMallInventoryItem> extractMallItems(Map<String, Object> fields) {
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
                    "",
                    "",
                    "",
                    "",
                    stock
            ));
        }
        return items;
    }

    private List<ShendaMallInventoryItem> extractHotelItems(Map<String, Object> fields) {
        Object payload = firstValue(fields, "hotelData", "hotelRows", "data", "rows", "list", "items", "OUTPARAMS", "outParams");
        List<Map<String, Object>> rows = normalizeRows(payload);
        List<ShendaMallInventoryItem> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String inventoryNo = text(firstValue(row, "inventoryNo", "inventory_no"));
            String[] inventoryParts = inventoryNo.split("~");
            int availableStock = nonNegativeInt(firstValue(
                    row,
                    "availableStock",
                    "available_stock",
                    "stock",
                    "qty",
                    "quantity",
                    "inventory",
                    "kcsl",
                    "KCSL"
            ));
            items.add(new ShendaMallInventoryItem(
                    "",
                    "",
                    "",
                    "",
                    "",
                    firstNonBlank(
                            text(firstValue(row, "hotelId", "hotel_id", "hotelCode", "hotelNo")),
                            inventoryPart(inventoryParts, 0)
                    ),
                    firstNonBlank(
                            text(firstValue(row, "roomTypeId", "room_type_id", "roomId", "roomCode")),
                            inventoryPart(inventoryParts, 1)
                    ),
                    firstNonBlank(
                            text(firstValue(row, "ratePlanId", "rate_plan_id", "rateCode", "planCode")),
                            inventoryPart(inventoryParts, 2)
                    ),
                    firstNonBlank(
                            text(firstValue(row, "inventoryDate", "inventory_date", "date", "bizDate", "roomDate", "KCRQ", "kcrq")),
                            inventoryPart(inventoryParts, 3)
                    ),
                    availableStock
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

    private LocalDate parseDate(String value) {
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        String normalized = text;
        int spaceIndex = normalized.indexOf(' ');
        if (spaceIndex > 0) {
            normalized = normalized.substring(0, spaceIndex);
        }
        int timeIndex = normalized.indexOf('T');
        if (timeIndex > 0) {
            normalized = normalized.substring(0, timeIndex);
        }
        if (normalized.length() == 8 && normalized.chars().allMatch(Character::isDigit)) {
            normalized = normalized.substring(0, 4) + "-" + normalized.substring(4, 6) + "-" + normalized.substring(6, 8);
        }
        try {
            return LocalDate.parse(normalized);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private String inventoryPart(String[] parts, int index) {
        if (parts == null || index >= parts.length) {
            return "";
        }
        return text(parts[index]);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private boolean disabledMethod(String methodName) {
        return !StringUtils.hasText(methodName)
                || "none".equalsIgnoreCase(methodName.trim())
                || "disabled".equalsIgnoreCase(methodName.trim());
    }

    private SyncMethods resolveMethods(String jobParam) {
        String mallMethodName = firstNonBlank(properties.getMallMethodName());
        String hotelMethodName = firstNonBlank(properties.getHotelMethodName());
        if (!StringUtils.hasText(jobParam)) {
            return new SyncMethods(mallMethodName, hotelMethodName);
        }
        boolean keyed = false;
        for (String token : jobParam.split("[,;\\n]")) {
            String text = token.trim();
            int index = text.indexOf('=');
            if (index <= 0) {
                continue;
            }
            keyed = true;
            String key = text.substring(0, index).trim();
            String value = text.substring(index + 1).trim();
            if ("mall".equalsIgnoreCase(key) || "mallMethodName".equalsIgnoreCase(key)) {
                mallMethodName = value;
            } else if ("hotel".equalsIgnoreCase(key) || "hotelMethodName".equalsIgnoreCase(key)) {
                hotelMethodName = value;
            }
        }
        if (!keyed && StringUtils.hasText(jobParam)) {
            mallMethodName = jobParam.trim();
        }
        return new SyncMethods(mallMethodName, hotelMethodName);
    }

    private record SyncMethods(String mallMethodName, String hotelMethodName) {
    }

    private record SyncStats(int fetchedCount, int matchedCount, int updatedCount, int skippedCount) {

        private static SyncStats empty() {
            return new SyncStats(0, 0, 0, 0);
        }
    }
}
