package com.example.hellokitty.xxljob.shenda;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import com.example.hellokitty.xxljob.mapper.ShendaMallInventorySyncMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 深大商城商品和酒店房态库存同步业务。
 */
@Service
public class ShendaMallInventorySyncService {

    private static final Logger log = LoggerFactory.getLogger(ShendaMallInventorySyncService.class);

    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {
    };

    private static final String LEGACY_MALL_STOCK_METHOD = "MALL_GOODS_STOCK_QUERY";

    private static final String LEGACY_HOTEL_STOCK_METHOD = "HOTEL_ROOM_STOCK_QUERY";

    private static final String STORAGE_COUNT_METHOD = "getStorageCountInfo";

    private static final DateTimeFormatter SHENDA_CURSOR_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final int SHENDA_PAGE_SIZE = 100;

    private static final int SHENDA_MAX_PAGES = 50;

    private static final String GOODS_DETAIL_METHOD = "getJxcGoodsInfoByGoodsCode";

    private static final String DISABLED_METHOD = "disabled";

    private static final String BUSINESS_SCENE_MALL = "MALL";

    private static final String BUSINESS_SCENE_DINING = "DINING";

    private static final Set<String> GOODS_CODE_METHODS = Set.of(
            GOODS_DETAIL_METHOD,
            "getLocationGoodsSellPrice",
            "getAllGoodsSellPrice"
    );

    private final ShendaMallInventorySyncProperties properties;

    private final ShendaMallInventoryClient client;

    private final ShendaMallInventorySyncMapper mapper;

    private final ObjectMapper objectMapper;

    @Autowired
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
        SyncStats mallStats = syncMall(methods.mallMethodName(), methods.storageCode(), methods.locationCode());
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
                hotelStats.skippedCount(),
                mallStats.insertedItems(),
                mallStats.updatedItems()
        );
        log.info("shenda.inventory.sync.completed result={}", result);
        return result;
    }

    private SyncStats syncMall(String methodName, String storageCode, String locationCode) {
        if (disabledMethod(methodName)) {
            return SyncStats.empty();
        }
        List<ShendaMallInventoryItem> items = mallItems(methodName, storageCode, locationCode);
        int matchedCount = 0;
        int updatedCount = 0;
        int skippedCount = 0;
        List<ShendaMallInventoryChangedItem> insertedItems = new ArrayList<>();
        List<ShendaMallInventoryChangedItem> updatedItems = new ArrayList<>();
        for (ShendaMallInventoryItem item : items) {
            MallItemSyncOutcome localItem = ensureLocalMallItem(methodName, item);
            if (!localItem.matched()) {
                skippedCount++;
                continue;
            }
            matchedCount++;
            if (localItem.inserted()) {
                insertedItems.add(changedItem(item, localItem.goodsName()));
            }
            if (item.stockPresent()) {
                int itemUpdated = updateStockIfChanged(item);
                updatedCount += itemUpdated;
                if (itemUpdated > 0) {
                    updatedItems.add(changedItem(item, localItem.goodsName()));
                }
            }
        }
        return new SyncStats(
                items.size(),
                matchedCount,
                updatedCount,
                skippedCount,
                insertedItems,
                updatedItems
        );
    }

    private SyncStats syncHotel(String methodName) {
        if (disabledMethod(methodName)) {
            return SyncStats.empty();
        }
        Map<String, Object> fields = successfulFields(methodName, client.callMethod(methodName, Map.of()));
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
                skippedCount,
                List.of(),
                List.of()
        );
    }

    private int updateStockIfChanged(ShendaMallInventoryItem item) {
        int inventoryUpdated = mapper.updateInventoryRecord(
                text(item.inventoryId()),
                text(item.spuId()),
                text(item.skuId()),
                text(item.productCode()),
                text(item.barcode()),
                item.stock()
        );
        int skuUpdated = mapper.updateSkuStock(
                text(item.spuId()),
                text(item.skuId()),
                text(item.productCode()),
                text(item.barcode()),
                item.stock()
        );
        int productSnapshotUpdated = mapper.updateProductSkuSnapshot(
                text(item.spuId()),
                text(item.skuId()),
                text(item.productCode()),
                text(item.barcode()),
                item.stock()
        );
        return Math.max(productSnapshotUpdated, Math.max(inventoryUpdated, skuUpdated));
    }

    private List<ShendaMallInventoryItem> mallItems(String methodName, String storageCode, String locationCode) {
        if (GOODS_CODE_METHODS.contains(methodName)) {
            List<String> goodsCodes = mapper.listShendaMallGoodsCodes(Math.max(1, properties.getGoodsCodeLimit()));
            List<ShendaMallInventoryItem> items = new ArrayList<>();
            for (String goodsCode : goodsCodes) {
                Map<String, Object> fields = successfulFields(
                        methodName,
                        client.callMethod(methodName, mallMethodParams(methodName, storageCode, locationCode, goodsCode))
                );
                items.addAll(extractMallItems(fields, methodName, locationCode));
            }
            return items;
        }
        String cursorTime = STORAGE_COUNT_METHOD.equals(methodName)
                ? SHENDA_CURSOR_TIME_FORMATTER.format(LocalDateTime.now(ZoneId.systemDefault()))
                : "";
        Map<String, Object> firstPageParams = mallMethodParams(methodName, storageCode, locationCode, "");
        if (StringUtils.hasText(cursorTime)) {
            firstPageParams.put("v_sTime", cursorTime);
        }
        Map<String, Object> fields = successfulFields(methodName, client.callMethod(methodName, firstPageParams));
        MallInventoryPage firstPage = mallInventoryPage(fields, methodName, locationCode);
        if (firstPage.items().size() < SHENDA_PAGE_SIZE) {
            ensurePageComplete(methodName, 0, firstPage);
            return firstPage.items();
        }
        return mallItemsPaged(methodName, storageCode, locationCode, cursorTime, firstPage);
    }

    /**
     * 深大库存 METHOD 用同一个 v_sTime 维护服务端游标，每次重复请求返回下一页；
     * 若每页重新生成 v_sTime，游标会重置并再次返回第一页。同步期间固定游标时间，
     * 直到剩余条数归零，并对重复页、短页残留和最大页数做完整性保护。
     */
    private List<ShendaMallInventoryItem> mallItemsPaged(String methodName,
                                                         String storageCode,
                                                         String locationCode,
                                                         String cursorTime,
                                                         MallInventoryPage firstPage) {
        List<ShendaMallInventoryItem> items = new ArrayList<>();
        Set<String> pageFirstRowKeys = new HashSet<>();
        Set<String> seenItemKeys = new HashSet<>();
        MallInventoryPage page = firstPage;
        for (int pageIndex = 0; pageIndex < SHENDA_MAX_PAGES; pageIndex++) {
            if (pageIndex > 0) {
                Map<String, Object> params = mallMethodParams(methodName, storageCode, locationCode, "");
                if (StringUtils.hasText(cursorTime)) {
                    params.put("v_sTime", cursorTime);
                }
                Map<String, Object> fields = successfulFields(methodName, client.callMethod(methodName, params));
                page = mallInventoryPage(fields, methodName, locationCode);
            }
            List<ShendaMallInventoryItem> pageItems = page.items();
            if (pageItems.isEmpty()) {
                ensurePageComplete(methodName, pageIndex, page);
                break;
            }
            if (!pageFirstRowKeys.add(itemKey(pageItems.get(0)))) {
                throw incompletePagination(methodName, pageIndex, page.remainingCount(), "深大返回重复页");
            }
            for (ShendaMallInventoryItem item : pageItems) {
                if (seenItemKeys.add(itemKey(item))) {
                    items.add(item);
                }
            }
            if (pageItems.size() < SHENDA_PAGE_SIZE) {
                ensurePageComplete(methodName, pageIndex, page);
                break;
            }
            if (pageIndex == SHENDA_MAX_PAGES - 1) {
                throw incompletePagination(methodName, pageIndex, page.remainingCount(), "超过最大翻页次数");
            }
        }
        return items;
    }

    private MallInventoryPage mallInventoryPage(
            Map<String, Object> fields,
            String methodName,
            String locationCode
    ) {
        return new MallInventoryPage(
                extractMallItems(fields, methodName, locationCode),
                remainingCount(fields)
        );
    }

    private Integer remainingCount(Map<String, Object> fields) {
        Object dataPayload = firstValue(fields, "DATA", "data");
        if (!(dataPayload instanceof Map<?, ?> map)) {
            return null;
        }
        Object value = firstValue(
                toStringMap(map),
                "v_sleftcount",
                "v_sLeftCount",
                "V_SLEFTCOUNT",
                "leftCount",
                "LEFTCOUNT"
        );
        if (value == null) {
            return null;
        }
        try {
            return Math.max(0, new BigDecimal(String.valueOf(value).trim()).intValue());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void ensurePageComplete(String methodName, int pageIndex, MallInventoryPage page) {
        if (page.remainingCount() != null && page.remainingCount() > 0) {
            throw incompletePagination(methodName, pageIndex, page.remainingCount(), "深大仍报告存在剩余数据");
        }
    }

    private BizException incompletePagination(
            String methodName,
            int pageIndex,
            Integer remainingCount,
            String reason
    ) {
        log.error(
                "shenda.inventory.sync.pagination-incomplete methodName={} pageIndex={} remainingCount={} reason={}",
                methodName,
                pageIndex,
                remainingCount,
                reason
        );
        return new BizException(
                "XXL_SHENDA_INVENTORY_PAGINATION_INCOMPLETE",
                "深大库存分页未完整返回，已取消本次同步：" + reason
        );
    }

    private String itemKey(ShendaMallInventoryItem item) {
        return text(item.productCode()) + "|" + text(item.skuId()) + "|" + text(item.barcode()) + "|" + text(item.inventoryId());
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

    private MallItemSyncOutcome ensureLocalMallItem(String methodName, ShendaMallInventoryItem item) {
        String productCode = text(item.productCode());
        if (!StringUtils.hasText(productCode)) {
            return MallItemSyncOutcome.notMatched();
        }
        String goodsName = text(item.goodsName());
        if (StringUtils.hasText(item.businessScene()) && StringUtils.hasText(item.goodsName())) {
            upsertGoodsMaster(methodName, item);
        }
        boolean localExists = matchesLocalItem(item);
        if (!localExists && STORAGE_COUNT_METHOD.equals(methodName)) {
            ShendaMallInventoryItem hydratedItem = hydrateMallGoodsMasterByCode(productCode);
            if (hydratedItem != null && StringUtils.hasText(hydratedItem.goodsName())) {
                goodsName = hydratedItem.goodsName();
            }
        }
        if (!localExists) {
            mapper.upsertMallProductFromShendaMaster(productCode, item.stock(), item.stockPresent());
            mapper.upsertMallSkuFromShendaMaster(productCode, item.stock(), item.stockPresent());
            mapper.upsertMallInventoryFromShendaMaster(productCode, item.stock(), item.stockPresent());
        }
        boolean matched = matchesLocalItem(item);
        return new MallItemSyncOutcome(matched, !localExists && matched, goodsName);
    }

    private ShendaMallInventoryItem hydrateMallGoodsMasterByCode(String productCode) {
        try {
            Map<String, Object> fields = successfulFields(
                    GOODS_DETAIL_METHOD,
                    client.callMethod(GOODS_DETAIL_METHOD, mallMethodParams(GOODS_DETAIL_METHOD, "", "", productCode))
            );
            for (ShendaMallInventoryItem detail : extractMallItems(fields, GOODS_DETAIL_METHOD, "", BUSINESS_SCENE_MALL)) {
                if (productCode.equals(text(detail.productCode()))
                        && StringUtils.hasText(detail.goodsName())
                        && StringUtils.hasText(detail.businessScene())) {
                    upsertGoodsMaster(GOODS_DETAIL_METHOD, detail);
                    return detail;
                }
            }
        } catch (RuntimeException exception) {
            log.warn("shenda.inventory.sync.detail-load-failed productCode={}", productCode, exception);
        }
        return null;
    }

    private void upsertGoodsMaster(String methodName, ShendaMallInventoryItem item) {
        mapper.upsertShendaGoodsMaster(
                text(item.productCode()),
                text(item.goodsName()),
                text(item.goodsType()),
                text(item.externalFid()),
                text(item.model()),
                item.sellPriceCent(),
                text(item.brandName()),
                text(item.businessScene()),
                text(methodName),
                text(item.rawPayload())
        );
    }

    private ShendaMallInventoryChangedItem changedItem(ShendaMallInventoryItem item, String goodsName) {
        return new ShendaMallInventoryChangedItem(
                text(item.productCode()),
                firstNonBlank(goodsName, item.goodsName()),
                item.stock()
        );
    }

    private List<ShendaMallInventoryItem> extractMallItems(
            Map<String, Object> fields,
            String methodName,
            String locationCode
    ) {
        return extractMallItems(fields, methodName, locationCode, "");
    }

    private List<ShendaMallInventoryItem> extractMallItems(
            Map<String, Object> fields,
            String methodName,
            String locationCode,
            String forcedBusinessScene
    ) {
        Object payload = firstValue(fields, "DATA", "data", "rows", "list", "items", "OUTPARAMS", "outParams");
        List<Map<String, Object>> rows = normalizeRows(payload);
        List<ShendaMallInventoryItem> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String productCode = text(firstValue(row, "productCode", "goodsCode", "GOODSCODE", "itemCode", "barcode"));
            String goodsName = text(firstValue(row, "goodsName", "GOODSNAME", "productName", "name", "title"));
            String goodsType = text(firstValue(row, "goodsType", "GOODSTYPE", "typeCode", "TYPECODE"));
            String externalFid = text(firstValue(row, "externalFid", "fid", "FID"));
            String model = text(firstValue(row, "model", "MODEL", "spec", "specification"));
            String brandName = text(firstValue(row, "brandName", "brand", "BRAND"));
            String businessScene = firstNonBlank(
                    forcedBusinessScene,
                    resolveBusinessScene(row, locationClassifyingMethod(methodName) ? locationCode : "", goodsType)
            );
            Object stockValue = firstValue(
                    row,
                    "stock",
                    "qty",
                    "quantity",
                    "inventory",
                    "kcsl",
                    "KCSL",
                    "leftCount",
                    "LEFTCOUNT"
            );
            boolean stockPresent = stockValue != null;
            if (!stockPresent
                    && !StringUtils.hasText(goodsName)
                    && !StringUtils.hasText(goodsType)
                    && !StringUtils.hasText(externalFid)) {
                continue;
            }
            if (StringUtils.hasText(goodsName) && !StringUtils.hasText(businessScene)) {
                log.debug("shenda.inventory.sync.skip.unsupported-goods methodName={} productCode={} goodsType={}",
                        methodName, productCode, goodsType);
                continue;
            }
            int stock = stockPresent ? nonNegativeInt(stockValue) : 0;
            items.add(new ShendaMallInventoryItem(
                    text(firstValue(row, "inventoryId", "inventory_id", "storeSkuId")),
                    text(firstValue(row, "spuId", "spu_id", "productId", "goodsId")),
                    text(firstValue(row, "skuId", "sku_id", "skuCode", "skuNo")),
                    productCode,
                    text(firstValue(row, "barcode", "barCode", "goodsBarcode", "BARCODE")),
                    goodsName,
                    goodsType,
                    externalFid,
                    model,
                    amountCent(firstValue(row, "sellPrice", "SELLPRICE", "price", "PRICE")),
                    brandName,
                    businessScene,
                    writeJson(row),
                    "",
                    "",
                    "",
                    "",
                    stock,
                    stockPresent
            ));
        }
        return items;
    }

    private List<ShendaMallInventoryItem> extractHotelItems(Map<String, Object> fields) {
        Object payload = firstValue(fields, "hotelData", "hotelRows", "DATA", "data", "rows", "list", "items", "OUTPARAMS", "outParams");
        List<Map<String, Object>> rows = normalizeRows(payload);
        List<ShendaMallInventoryItem> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String inventoryNo = text(firstValue(row, "inventoryNo", "inventory_no", "INVENTORYNO"));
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
                    "KCSL",
                    "leftCount",
                    "LEFTCOUNT"
            ));
            items.add(new ShendaMallInventoryItem(
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    0,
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
                    availableStock,
                    true
            ));
        }
        return items;
    }

    private String resolveBusinessScene(Map<String, Object> row, String fallbackLocationCode, String goodsType) {
        String explicitScene = text(firstValue(
                row,
                "businessScene",
                "business_scene",
                "scene",
                "SCENE",
                "category",
                "CATEGORY"
        ));
        String mappedScene = mapBusinessScene(explicitScene);
        if (StringUtils.hasText(mappedScene)) {
            return mappedScene;
        }
        String rowLocationCode = firstNonBlank(
                text(firstValue(row, "locationCode", "LOCATIONCODE", "v_sLocationCode")),
                fallbackLocationCode
        );
        if (normalizedSet(properties.getDiningLocationCodes()).contains(rowLocationCode)) {
            return BUSINESS_SCENE_DINING;
        }
        if (normalizedSet(properties.getMallLocationCodes()).contains(rowLocationCode)) {
            return BUSINESS_SCENE_MALL;
        }
        String normalizedGoodsType = text(goodsType);
        if (normalizedSet(properties.getDiningGoodsTypeCodes()).contains(normalizedGoodsType)) {
            return BUSINESS_SCENE_DINING;
        }
        if (normalizedSet(properties.getMallGoodsTypeCodes()).contains(normalizedGoodsType)) {
            return BUSINESS_SCENE_MALL;
        }
        return "";
    }

    private boolean locationClassifyingMethod(String methodName) {
        return "getLocationGoodsInfo".equals(methodName)
                || "getLocationGoodsSellPrice".equals(methodName)
                || "getAllGoodsSellPrice".equals(methodName);
    }

    private String mapBusinessScene(String value) {
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return "";
        }
        if ("DINING".equalsIgnoreCase(text)
                || "restaurant".equalsIgnoreCase(text)
                || "catering".equalsIgnoreCase(text)
                || text.contains("餐饮")) {
            return BUSINESS_SCENE_DINING;
        }
        if ("MALL".equalsIgnoreCase(text) || "mall".equalsIgnoreCase(text) || text.contains("商城") || text.contains("商品")) {
            return BUSINESS_SCENE_MALL;
        }
        return "";
    }

    private Set<String> normalizedSet(List<String> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        Set<String> result = new HashSet<>();
        for (String value : values) {
            if (!StringUtils.hasText(value)) {
                continue;
            }
            for (String token : value.split(",")) {
                String text = text(token);
                if (StringUtils.hasText(text)) {
                    result.add(text);
                }
            }
        }
        return result;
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
            Map<String, Object> stringMap = toStringMap(map);
            Object nestedPayload = firstValue(
                    stringMap,
                    "DATA",
                    "data",
                    "ROWS",
                    "rows",
                    "LIST",
                    "list",
                    "ITEMS",
                    "items",
                    "OUTPARAMS",
                    "outParams"
            );
            if (nestedPayload != null && nestedPayload != payload) {
                return normalizeRows(nestedPayload);
            }
            return List.of(stringMap);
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

    private Map<String, Object> mallMethodParams(
            String methodName,
            String storageCode,
            String locationCode,
            String goodsCode
    ) {
        Map<String, Object> params = new LinkedHashMap<>();
        if (STORAGE_COUNT_METHOD.equals(methodName)) {
            params.put("v_sStorageCode", requireText(storageCode, "深大仓库库存同步缺少 storageCode"));
        }
        if ("getLocationGoodsInfo".equals(methodName)
                || "getLocationGoodsSellPrice".equals(methodName)
                || "getAllGoodsSellPrice".equals(methodName)) {
            params.put("v_sLocationCode", requireText(locationCode, "深大门店商品同步缺少 locationCode"));
        }
        if (GOODS_CODE_METHODS.contains(methodName)) {
            params.put("v_sGoodsCode", requireText(goodsCode, "深大按商品编码查询缺少 goodsCode"));
        }
        return params;
    }

    private Map<String, Object> successfulFields(String methodName, Map<String, Object> fields) {
        if (fields == null) {
            throw new BizException("XXL_SHENDA_METHOD_FAILED", "深大 METHOD 无响应");
        }
        String success = text(firstValue(fields, "SUCCESS", "success"));
        Object dataPayload = firstValue(fields, "DATA", "data");
        Map<String, Object> dataFields = dataPayload instanceof Map<?, ?> map ? toStringMap(map) : Map.of();
        String ret = text(firstValue(dataFields, "v_sRet", "V_SRET", "v_sret"));
        if (isFalse(success) || isFalse(ret)) {
            throw new BizException(
                    "XXL_SHENDA_METHOD_FAILED",
                    firstNonBlank(
                            text(firstValue(fields, "MESSAGE", "message", "v_sMsg", "V_SMSG")),
                            text(firstValue(dataFields, "v_sMsg", "V_SMSG", "message", "MESSAGE")),
                            "深大 METHOD 调用失败：" + methodName
                    )
            );
        }
        return fields;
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
            BigDecimal decimal = new BigDecimal(String.valueOf(value).trim());
            return Math.max(0, decimal.setScale(0, RoundingMode.DOWN).intValue());
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private long amountCent(Object value) {
        String raw = text(value);
        if (!StringUtils.hasText(raw)) {
            return 0;
        }
        try {
            return new BigDecimal(raw)
                    .movePointRight(2)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValue();
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JacksonException exception) {
            throw new BizException("XXL_SHENDA_INVENTORY_PARSE_FAILED", "深大商品原始数据序列化失败");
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

    private String requireText(String value, String message) {
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            throw new BizException("XXL_SHENDA_INVENTORY_PARAM_MISSING", message);
        }
        return text;
    }

    private boolean isFalse(String value) {
        return "false".equalsIgnoreCase(text(value)) || "0".equals(text(value));
    }

    private boolean disabledMethod(String methodName) {
        return !StringUtils.hasText(methodName)
                || "none".equalsIgnoreCase(methodName.trim())
                || "disabled".equalsIgnoreCase(methodName.trim());
    }

    private SyncMethods resolveMethods(String jobParam) {
        String mallMethodName = firstNonBlank(properties.getMallMethodName());
        String hotelMethodName = firstNonBlank(properties.getHotelMethodName());
        String storageCode = firstNonBlank(properties.getStorageCode());
        String locationCode = firstNonBlank(properties.getLocationCode());
        if (!StringUtils.hasText(jobParam)) {
            return new SyncMethods(normalizeMallMethod(mallMethodName), normalizeHotelMethod(hotelMethodName),
                    storageCode, locationCode);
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
            } else if ("storage".equalsIgnoreCase(key) || "storageCode".equalsIgnoreCase(key)) {
                storageCode = value;
            } else if ("location".equalsIgnoreCase(key) || "locationCode".equalsIgnoreCase(key)) {
                locationCode = value;
            }
        }
        if (!keyed && StringUtils.hasText(jobParam)) {
            mallMethodName = jobParam.trim();
        }
        return new SyncMethods(normalizeMallMethod(mallMethodName), normalizeHotelMethod(hotelMethodName),
                storageCode, locationCode);
    }

    private String normalizeMallMethod(String methodName) {
        if (LEGACY_MALL_STOCK_METHOD.equalsIgnoreCase(text(methodName))) {
            return STORAGE_COUNT_METHOD;
        }
        return firstNonBlank(methodName, STORAGE_COUNT_METHOD);
    }

    private String normalizeHotelMethod(String methodName) {
        if (LEGACY_HOTEL_STOCK_METHOD.equalsIgnoreCase(text(methodName))) {
            return DISABLED_METHOD;
        }
        return firstNonBlank(methodName, DISABLED_METHOD);
    }

    private record SyncMethods(String mallMethodName, String hotelMethodName, String storageCode, String locationCode) {
    }

    private record MallInventoryPage(List<ShendaMallInventoryItem> items, Integer remainingCount) {

        private MallInventoryPage {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    private record SyncStats(
            int fetchedCount,
            int matchedCount,
            int updatedCount,
            int skippedCount,
            List<ShendaMallInventoryChangedItem> insertedItems,
            List<ShendaMallInventoryChangedItem> updatedItems
    ) {

        private static SyncStats empty() {
            return new SyncStats(0, 0, 0, 0, List.of(), List.of());
        }

        private SyncStats {
            insertedItems = insertedItems == null ? List.of() : List.copyOf(insertedItems);
            updatedItems = updatedItems == null ? List.of() : List.copyOf(updatedItems);
        }
    }

    private record MallItemSyncOutcome(boolean matched, boolean inserted, String goodsName) {

        private static MallItemSyncOutcome notMatched() {
            return new MallItemSyncOutcome(false, false, "");
        }
    }

}
