package com.example.hellokitty.order.runtime.ticket;

import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.order.runtime.verifier.TicketVerificationResponse;
import com.example.hellokitty.order.runtime.verifier.VerifyCouponRequest;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryDayUpdateRequest;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryDayView;
import com.example.hellokitty.order.runtime.ticket.TicketProductAuditActionRequest;
import com.example.hellokitty.order.runtime.ticket.TicketProductAuditView;
import com.example.hellokitty.order.runtime.ticket.TicketProductStatusUpdateRequest;
import com.example.hellokitty.order.runtime.ticket.TicketProductUpsertRequest;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketInventoryRow;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketInstanceOperationLogRow;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketInstanceRow;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketProductRow;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketVerificationRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ticket.TicketValidityGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 管理后台票务商品和库存配置仓库。
 */
@Repository
public class TicketRuntimeRepository {

    private static final Logger log = LoggerFactory.getLogger(TicketRuntimeRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Pattern CLOCK_TIME_PATTERN = Pattern.compile("^(?:[01]\\d|2[0-3]):[0-5]\\d$");

    private static final String DEFAULT_DAILY_SALE_START_TIME = "00:00";

    private static final String DEFAULT_DAILY_SALE_END_TIME = "16:00";

    private static final String DEFAULT_ENTRY_TIME_TEXT = "10:00-16:00";

    private static final String AUDIT_ID_SUFFIX = "_AUDIT";

    private static final Set<String> PRODUCT_TYPES = Set.of(
            "singleDay",
            "sameDay",
            "doubleDay",
            "annualPass",
            "combo",
            "night",
            "channel",
            "monthPass",
            "activityPass",
            "multiUseCard",
            "fastPass",
            "mascot",
            "package"
    );

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final Set<String> SALE_STATUSES = Set.of("onSale", "soldOut", "closed", "restricted");

    private static final Set<String> TICKET_INSTANCE_STATUSES = Set.of("unused", "used", "partiallyUsed", "refunded", "voided", "expired");

    private static final Set<String> TICKET_INSTANCE_VOIDABLE_STATUSES = Set.of("unused", "partiallyUsed");

    private static final int MAX_CALENDAR_BATCH_PRODUCTS = 20;

    private static final int MAX_CALENDAR_BATCH_RANGE_DAYS = 62;

    private static final int MIN_BOOKING_WINDOW_FALLBACK_DAYS = 60;

    private static final int MAX_BOOKING_WINDOW_DAYS = 180;

    private static final int MAX_CHECKOUT_AVAILABLE_DATES_ITEMS = 20;

    private static final int MAX_CHECKOUT_AVAILABLE_DATES_RANGE_DAYS = 180;

    /** 当日 2 日票与提前/次日 2 日票配对映射（复用现网 3 对 2 日票编码）。 */
    private static final Map<String, String> SAME_DAY_TO_ADVANCE_PRODUCT_CODE = Map.of(
            "10943", "10940",
            "10944", "10941",
            "10945", "10942"
    );

    private static final Map<String, String> ADVANCE_TO_SAME_DAY_PRODUCT_CODE = Map.of(
            "10940", "10943",
            "10941", "10944",
            "10942", "10945"
    );

    private static final DateTimeFormatter DAILY_SALE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final String MINI_PROGRAM_CHANNEL = "miniProgram";

    private static final TypeReference<List<TicketProductView.ImageAsset>> IMAGE_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<TicketProductView.TicketAddon>> ADDON_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<TicketProductView.AuditRecord>> AUDIT_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<TicketProductView.SkuRule>> SKU_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<TicketProductView.PackageItem>> PACKAGE_ITEM_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {
    };

    private final TicketRuntimeMapper ticketAdminMapper;

    private final ObjectMapper objectMapper;

    private final Clock clock;

    @Autowired
    public TicketRuntimeRepository(TicketRuntimeMapper ticketAdminMapper, ObjectMapper objectMapper) {
        this(ticketAdminMapper, objectMapper, Clock.system(DEFAULT_ZONE));
    }

    TicketRuntimeRepository(TicketRuntimeMapper ticketAdminMapper, ObjectMapper objectMapper, Clock clock) {
        this.ticketAdminMapper = ticketAdminMapper;
        this.objectMapper = objectMapper;
        this.clock = clock == null ? Clock.system(DEFAULT_ZONE) : clock;
    }

    public PageResult<TicketProductView> findProducts(
            String keyword,
            String publishStatus,
            String productType,
            String channel,
            int page,
            int size
    ) {
        return findProducts(keyword, publishStatus, productType, null, channel, null, page, size);
    }

    public PageResult<TicketProductView> findProducts(
            String keyword,
            String publishStatus,
            String productType,
            String categorySection,
            String channel,
            int page,
            int size
    ) {
        return findProducts(keyword, publishStatus, productType, categorySection, channel, null, page, size);
    }

    public PageResult<TicketProductView> findProducts(
            String keyword,
            String publishStatus,
            String productType,
            String categorySection,
            String channel,
            LocalDate visitDate,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        String normalizedProductType = normalizeOptionalProductType(productType);
        String normalizedCategorySection = trimToNull(categorySection);
        String normalizedChannel = trimToNull(channel);
        long total = ticketAdminMapper.countProducts(
                trimToNull(keyword),
                normalizedPublishStatus,
                null,
                normalizedProductType,
                normalizedCategorySection,
                normalizedChannel,
                visitDate
        );
        List<TicketProductView> list = ticketAdminMapper.findProductRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        null,
                        normalizedProductType,
                        normalizedCategorySection,
                        normalizedChannel,
                        visitDate,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProductView)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<TicketProductView> findProductsByPublishStatuses(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String channel,
            int page,
            int size
    ) {
        return findProductsByPublishStatuses(keyword, publishStatuses, productType, null, channel, null, page, size);
    }

    public PageResult<TicketProductView> findProductsByPublishStatuses(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String categorySection,
            String channel,
            int page,
            int size
    ) {
        return findProductsByPublishStatuses(keyword, publishStatuses, productType, categorySection, channel, null, page, size);
    }

    public PageResult<TicketProductView> findProductsByPublishStatuses(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String categorySection,
            String channel,
            LocalDate visitDate,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        List<String> normalizedPublishStatuses = normalizeOptionalPublishStatuses(publishStatuses);
        String normalizedProductType = normalizeOptionalProductType(productType);
        String normalizedCategorySection = trimToNull(categorySection);
        String normalizedChannel = trimToNull(channel);
        long total = ticketAdminMapper.countProducts(
                trimToNull(keyword),
                null,
                normalizedPublishStatuses,
                normalizedProductType,
                normalizedCategorySection,
                normalizedChannel,
                visitDate
        );
        List<TicketProductView> list = ticketAdminMapper.findProductRows(
                        trimToNull(keyword),
                        null,
                        normalizedPublishStatuses,
                        normalizedProductType,
                        normalizedCategorySection,
                        normalizedChannel,
                        visitDate,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProductView)
                .toList();
        return new PageResult<>(total, list);
    }

    public TicketProductView findProduct(String identity) {
        TicketProductRow row = resolveProduct(identity);
        return toProductView(row);
    }

    public TicketProductView upsertProduct(TicketProductUpsertRequest request) {
        return upsertProduct(null, request);
    }

    public TicketProductView upsertProduct(String identity, TicketProductUpsertRequest request) {
        TicketProductRow existing = StringUtils.hasText(identity) ? resolveProduct(identity) : null;
        if (existing != null && "published".equals(existing.publishStatus())) {
            throw new BizException("TICKET_PRODUCT_PUBLISHED_LOCKED", "已发布票务商品不允许编辑商品正文，请先下线后再调整；价格库存请走库存接口维护");
        }
        String requestedProductCode = trimToNull(request.productCode());
        String productCode = firstText(requestedProductCode, existing == null ? null : existing.productCode());
        if (!StringUtils.hasText(productCode)) {
            productCode = generateProductCode();
        }
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        if (existing == null) {
            existing = ticketAdminMapper.findProductRowByIdentity(productCode);
        }
        if (existing != null && "published".equals(existing.publishStatus())) {
            throw new BizException("TICKET_PRODUCT_PUBLISHED_LOCKED", "已发布票务商品不允许编辑商品正文，请先下线后再调整；价格库存请走库存接口维护");
        }
        String dailySaleStartTime = normalizeDailySaleTime(request.dailySaleStartTime(), DEFAULT_DAILY_SALE_START_TIME);
        String dailySaleEndTime = normalizeDailySaleTime(request.dailySaleEndTime(), DEFAULT_DAILY_SALE_END_TIME);
        validateDailySaleWindow(dailySaleStartTime, dailySaleEndTime);
        String productType = normalizeProductType(request.productType());
        String categorySection = defaultText(request.categorySection(), "ticket");
        String fulfillmentType = normalizeFulfillmentType(request.fulfillmentType(), productType, categorySection);
        boolean realNameRequired = request.realNameRequired() == null
                ? defaultRealNameRequired(productType, categorySection, fulfillmentType)
                : request.realNameRequired();
        List<String> requiredFields = defaultList(
                request.requiredFields(),
                defaultRequiredFields(productType, categorySection, fulfillmentType)
        );
        String travelerSlotMode = defaultText(
                request.travelerSlotMode(),
                defaultTravelerSlotMode(productType, categorySection, fulfillmentType)
        );
        List<String> verificationMethods = defaultList(
                request.verificationMethods(),
                defaultVerificationMethods(productType, categorySection, fulfillmentType)
        );
        List<String> entryMethods = defaultList(
                request.entryMethods(),
                defaultEntryMethods(productType, categorySection, fulfillmentType)
        );
        Map<String, Object> cardRule = defaultCardRule(request.cardRule(), productType, fulfillmentType, entryMethods);
        List<TicketProductView.AuditRecord> audits = existing == null
                ? new ArrayList<>()
                : new ArrayList<>(readList(existing.auditRecords(), AUDIT_LIST_TYPE, List.of()));
        audits.add(new TicketProductView.AuditRecord(
                "TICKET_AUDIT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                existing == null ? "新增商品" : "编辑商品",
                operator,
                formatTime(now),
                "管理后台保存票务商品配置"
        ));
        int affected = ticketAdminMapper.upsertProduct(
                productCode,
                requireText(request.title(), "title"),
                trimToNull(request.subtitle()),
                productType,
                categorySection,
                resolveClassifyName(request.classifyName(), existing == null ? null : existing.classifyName(), productType, categorySection),
                defaultText(request.admissionMode(), "dateOnly"),
                defaultText(request.capacityMode(), "limited"),
                fulfillmentType,
                realNameRequired,
                writeJson(requiredFields, List.of()),
                travelerSlotMode,
                writeJson(verificationMethods, List.of()),
                writeJson(entryMethods, List.of()),
                defaultText(request.usageInstructionHtml(), request.notice()),
                writeJson(cardRule, Map.of()),
                writeJson(request.coverImages(), List.of()),
                writeJson(request.tags(), List.of()),
                trimToNull(request.badgeText()),
                value(request.minPrice()),
                Math.max(value(request.maxPrice()), value(request.minPrice())),
                defaultText(request.stockMode(), "daily"),
                parseApiTime(request.saleStartAt()),
                parseApiTime(request.saleEndAt()),
                dailySaleStartTime,
                dailySaleEndTime,
                parseDate(request.visitStartAt()),
                parseDate(request.visitEndAt()),
                writeJson(request.blackoutDates(), List.of()),
                defaultText(request.entryTimeText(), DEFAULT_ENTRY_TIME_TEXT),
                defaultText(request.entryAddress(), "乐园主入口"),
                defaultText(request.servicePhone(), "400-668-2026"),
                defaultText(request.notice(), "<p>按购票规则购买和入园。</p>"),
                defaultText(request.refundRule(), "<p>按乐园票务退改规则处理。</p>"),
                request.offlineSaleEnabled() == null || request.offlineSaleEnabled(),
                trimToNull(request.offlineIssueMode()),
                writeJson(request.posTerminalScope(), List.of()),
                writeJson(request.gateDeviceScope(), List.of()),
                writeJson(request.verificationChannels(), List.of("ticketCode", "idCard")),
                request.idCardVerificationRequired() == null || request.idCardVerificationRequired(),
                Boolean.TRUE.equals(request.memberCodeVerificationRequired()),
                request.manualFallbackEnabled() == null || request.manualFallbackEnabled(),
                writeJson(request.addons(), List.of()),
                writeJson(audits, List.of()),
                writeJson(normalizeSkuRules(productCode, request.skuRules(), productType, categorySection, fulfillmentType), List.of()),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(firstText(request.effectiveAt(), request.saleStartAt())),
                parseApiTime(firstText(request.expiredAt(), request.saleEndAt())),
                operator,
                now
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存票务商品失败");
        }
        return findProduct(productCode);
    }

    public TicketProductView updateProductStatus(String identity, TicketProductStatusUpdateRequest request) {
        TicketProductRow product = resolveProduct(identity);
        String publishStatus = normalizePublishStatus(request.publishStatus());
        validateProductReadyForPublish(product, publishStatus);
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        String auditRecords = appendAuditRecord(product, statusAuditAction(publishStatus), operator, request.remark(), now);
        int affected = ticketAdminMapper.updateProductStatus(
                product.productCode(),
                publishStatus,
                auditRecords,
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_TICKET_PRODUCT_NOT_FOUND", "票务商品不存在");
        }
        return findProduct(product.productCode());
    }

    public TicketProductView submitProductReview(String identity, TicketProductAuditActionRequest request) {
        return updateProductStatus(
                identity,
                new TicketProductStatusUpdateRequest("pendingReview", requestOperator(request), requestRemark(request, "提交票务商品发布审核"))
        );
    }

    public PageResult<TicketProductAuditView> audits(String keyword, String auditStatus, int page, int size) {
        List<TicketProductAuditView> filtered = ticketAdminMapper.findProductRows(
                        trimToNull(keyword),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        1000,
                        0
                )
                .stream()
                .map(this::toAuditView)
                .filter(view -> matchesAuditStatus(view.auditStatus(), auditStatus))
                .toList();
        PageWindow window = pageWindow(page, size);
        int from = Math.min(window.offset(), filtered.size());
        int to = Math.min(from + window.limit(), filtered.size());
        return new PageResult<>(filtered.size(), filtered.subList(from, to));
    }

    public TicketProductAuditView audit(String auditId) {
        return toAuditView(resolveAuditProduct(auditId));
    }

    public TicketProductView approveAudit(String auditId, TicketProductAuditActionRequest request) {
        TicketProductRow product = resolveAuditProduct(auditId);
        ensurePendingAudit(product);
        return updateProductStatus(
                product.productCode(),
                new TicketProductStatusUpdateRequest("published", requestOperator(request), requestRemark(request, "票务商品审核通过"))
        );
    }

    public TicketProductView rejectAudit(String auditId, TicketProductAuditActionRequest request) {
        TicketProductRow product = resolveAuditProduct(auditId);
        ensurePendingAudit(product);
        return updateProductStatus(
                product.productCode(),
                new TicketProductStatusUpdateRequest("draft", requestOperator(request), requestRemark(request, "票务商品审核驳回"))
        );
    }

    public PageResult<TicketInventoryDayView> findInventoryDays(
            String productId,
            String skuId,
            String startDate,
            String endDate,
            String publishStatus,
            String saleStatus,
            int page,
            int size
    ) {
        LocalDate start = parseDateOrDefault(startDate, LocalDate.now(DEFAULT_ZONE));
        LocalDate end = parseDateOrDefault(endDate, start.plusDays(30));
        if (end.isBefore(start)) {
            throw new BizException("ADMIN_TICKET_INVENTORY_DATE_INVALID", "endDate 不能早于 startDate");
        }
        if (end.isAfter(start.plusDays(370))) {
            end = start.plusDays(370);
        }
        String normalizedProduct = trimToNull(productId);
        String normalizedSku = trimToNull(skuId);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        String normalizedSaleStatus = normalizeOptionalSaleStatus(saleStatus);
        List<TicketInventoryRow> persistedRows = ticketAdminMapper.findInventoryRows(
                normalizedProduct,
                normalizedSku,
                start,
                end,
                null,
                null
        );
        Map<String, TicketInventoryDayView> persisted = new LinkedHashMap<>();
        for (TicketInventoryRow row : persistedRows) {
            persisted.put(row.inventoryNo(), toInventoryView(row));
        }
        List<TicketInventoryDayView> result = new ArrayList<>();
        List<TicketProductRow> products = ticketAdminMapper.findProductsForInventory(normalizedProduct);
        for (TicketProductRow product : products) {
            List<TicketProductView.SkuRule> skuRules = readList(product.skuRules(), SKU_LIST_TYPE, defaultSkuRules(product.productCode(), product.minPrice()));
            List<String> blackoutDates = readList(product.blackoutDates(), STRING_LIST_TYPE, List.of());
            for (TicketProductView.SkuRule skuRule : skuRules) {
                if (normalizedSku != null && !normalizedSku.equals(skuRule.id())) {
                    continue;
                }
                LocalDate cursor = start;
                while (!cursor.isAfter(end)) {
                    String inventoryNo = buildInventoryNo(product.productCode(), skuRule.id(), cursor, null);
                    TicketInventoryDayView view = persisted.getOrDefault(
                            inventoryNo,
                            synthesizeInventoryDay(product, skuRule, cursor, blackoutDates)
                    );
                    if (matchesInventory(view, normalizedPublishStatus, normalizedSaleStatus)) {
                        result.add(view);
                    }
                    cursor = cursor.plusDays(1);
                }
            }
        }
        result.sort(Comparator.comparing(TicketInventoryDayView::date)
                .thenComparing(TicketInventoryDayView::productId)
                .thenComparing(TicketInventoryDayView::skuId));
        PageWindow window = pageWindow(page, size);
        int from = Math.min(window.offset(), result.size());
        int to = Math.min(from + window.limit(), result.size());
        return new PageResult<>(result.size(), result.subList(from, to));
    }

    public TicketCalendarBatchResponse findInventoryCalendarBatch(TicketCalendarBatchRequest request) {
        List<String> productCodes = normalizeCalendarBatchProductCodes(request == null ? List.of() : request.safeProductCodes());
        LocalDate start = resolveCalendarBatchStartDate(request);
        LocalDate end = resolveCalendarBatchEndDate(request, start);
        validateCalendarBatchDateRange(start, end);
        boolean includeSkuInventory = request != null && request.includeSkuInventoryEnabled();

        List<TicketProductRow> productRows = ticketAdminMapper.findProductsForInventoryBatch(productCodes);
        Map<String, TicketProductRow> productMap = new LinkedHashMap<>();
        for (TicketProductRow productRow : productRows) {
            productMap.putIfAbsent(productRow.productCode(), productRow);
        }

        List<TicketInventoryRow> persistedRows = ticketAdminMapper.findInventoryRowsByProductCodes(
                productCodes,
                null,
                start,
                end,
                null,
                null
        );
        Map<String, TicketInventoryDayView> persisted = new LinkedHashMap<>();
        for (TicketInventoryRow row : persistedRows) {
            persisted.put(row.inventoryNo(), toInventoryView(row));
        }

        List<TicketCalendarBatchResponse.ProductCalendarView> calendars = new ArrayList<>();
        for (String productCode : productCodes) {
            calendars.add(buildCalendarBatchProduct(
                    productCode,
                    productMap.get(productCode),
                    start,
                    end,
                    persisted,
                    includeSkuInventory
            ));
        }
        return new TicketCalendarBatchResponse(nextCalendarBatchTraceId(), calendars);
    }

    public TicketBookingWindowView findBookingWindow() {
        LocalDate today = LocalDate.now(clock);
        LocalDate minFallbackEnd = today.plusDays(MIN_BOOKING_WINDOW_FALLBACK_DAYS - 1L);
        LocalDate maxAllowedEnd = today.plusDays(MAX_BOOKING_WINDOW_DAYS - 1L);
        LocalDate maxSaleableDate = ticketAdminMapper.findMaxSaleableVisitDate(
                MINI_PROGRAM_CHANNEL,
                today,
                maxAllowedEnd
        );
        LocalDate effectiveEnd;
        if (maxSaleableDate == null) {
            effectiveEnd = minFallbackEnd;
        } else if (maxSaleableDate.isBefore(minFallbackEnd)) {
            effectiveEnd = minFallbackEnd;
        } else if (maxSaleableDate.isAfter(maxAllowedEnd)) {
            effectiveEnd = maxAllowedEnd;
        } else {
            effectiveEnd = maxSaleableDate;
        }
        int availableDays = (int) ChronoUnit.DAYS.between(today, effectiveEnd) + 1;
        return new TicketBookingWindowView(
                today.toString(),
                today.toString(),
                effectiveEnd.toString(),
                availableDays,
                maxSaleableDate == null ? null : maxSaleableDate.toString()
        );
    }

    public TicketCheckoutAvailableDatesResponse findCheckoutAvailableDates(
            TicketCheckoutAvailableDatesRequest request
    ) {
        if (request == null || request.safeItems().isEmpty()) {
            throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "结算日期反查至少需要一个票品");
        }
        List<TicketCheckoutAvailableDatesRequest.Item> rawItems = request.safeItems();
        if (rawItems.size() > MAX_CHECKOUT_AVAILABLE_DATES_ITEMS) {
            throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED",
                    "单次最多查询 " + MAX_CHECKOUT_AVAILABLE_DATES_ITEMS + " 个票品");
        }
        List<CheckoutDateRequestItem> parsedItems = new ArrayList<>(rawItems.size());
        Set<String> productCodeSet = new LinkedHashSet<>();
        for (TicketCheckoutAvailableDatesRequest.Item item : rawItems) {
            if (item == null) {
                throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "票品项不能为空");
            }
            String productCode = trimToNull(item.productCode());
            if (productCode == null) {
                throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "productCode 不能为空");
            }
            if (item.quantity() == null || item.quantity() < 1) {
                throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "quantity 必须为大于 0 的整数");
            }
            String requestedSku = trimToNull(firstText(item.skuId(), item.variantCode()));
            parsedItems.add(new CheckoutDateRequestItem(productCode, requestedSku, item.quantity()));
            productCodeSet.add(productCode);
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate startDate = resolveCheckoutDateBound(request.startDate(), today, "startDate");
        LocalDate endDate;
        if (StringUtils.hasText(request.endDate())) {
            endDate = parseCheckoutDate(request.endDate(), "endDate");
        } else {
            TicketBookingWindowView window = findBookingWindow();
            endDate = LocalDate.parse(window.endDate());
        }
        if (endDate.isBefore(startDate)) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", "endDate 不能早于 startDate");
        }
        long spanDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (spanDays > MAX_CHECKOUT_AVAILABLE_DATES_RANGE_DAYS) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID",
                    "日期跨度不能超过 " + MAX_CHECKOUT_AVAILABLE_DATES_RANGE_DAYS + " 天");
        }

        Set<String> queryProductCodeSet = new LinkedHashSet<>(productCodeSet);
        for (String productCode : productCodeSet) {
            String pairedAdvance = SAME_DAY_TO_ADVANCE_PRODUCT_CODE.get(productCode);
            if (pairedAdvance != null) {
                queryProductCodeSet.add(pairedAdvance);
            }
            String pairedSameDay = ADVANCE_TO_SAME_DAY_PRODUCT_CODE.get(productCode);
            if (pairedSameDay != null) {
                queryProductCodeSet.add(pairedSameDay);
            }
        }
        List<String> productCodes = List.copyOf(queryProductCodeSet);
        List<TicketProductRow> productRows = ticketAdminMapper.findProductsForInventoryBatch(productCodes);
        Map<String, CheckoutProductContext> productContexts = new LinkedHashMap<>();
        for (TicketProductRow row : productRows) {
            if (row != null && StringUtils.hasText(row.productCode())) {
                productContexts.putIfAbsent(row.productCode(), buildCheckoutProductContext(row));
            }
        }

        // 规范化 variantCode -> skuId 并合并相同 (productCode, skuId) 的购买数量。
        Map<String, CheckoutDateRequestItem> mergedItemsMap = new LinkedHashMap<>();
        for (CheckoutDateRequestItem item : parsedItems) {
            CheckoutProductContext context = productContexts.get(item.productCode());
            String canonicalSkuId = resolveCanonicalSkuId(context, item.skuId());
            String mergeKey = item.productCode() + "::" + (canonicalSkuId == null ? "" : canonicalSkuId);
            CheckoutDateRequestItem existing = mergedItemsMap.get(mergeKey);
            if (existing == null) {
                mergedItemsMap.put(mergeKey, new CheckoutDateRequestItem(item.productCode(), canonicalSkuId, item.quantity()));
            } else {
                mergedItemsMap.put(mergeKey, new CheckoutDateRequestItem(
                        item.productCode(),
                        canonicalSkuId,
                        existing.quantity() + item.quantity()
                ));
            }
        }
        List<CheckoutDateRequestItem> mergedItems = List.copyOf(mergedItemsMap.values());

        List<TicketInventoryRow> persistedRows = ticketAdminMapper.findInventoryRowsByProductCodes(
                productCodes,
                null,
                startDate,
                endDate,
                null,
                null
        );
        Map<String, Map<LocalDate, List<TicketInventoryDayView>>> inventoryByProductDate = new LinkedHashMap<>();
        for (TicketInventoryRow row : persistedRows) {
            if (row == null || row.inventoryDate() == null || !StringUtils.hasText(row.productCode())) {
                continue;
            }
            inventoryByProductDate
                    .computeIfAbsent(row.productCode(), ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(row.inventoryDate(), ignored -> new ArrayList<>())
                    .add(toInventoryView(row));
        }
        for (Map<LocalDate, List<TicketInventoryDayView>> byDate : inventoryByProductDate.values()) {
            for (List<TicketInventoryDayView> rows : byDate.values()) {
                rows.sort(Comparator.comparingLong(TicketInventoryDayView::price)
                        .thenComparing(view -> defaultText(view.skuId(), "")));
            }
        }

        LocalDateTime nowDateTime = LocalDateTime.now(clock);
        LocalTime nowTime = nowDateTime.toLocalTime();
        List<TicketCheckoutAvailableDatesResponse.DayView> days = new ArrayList<>((int) spanDays);
        LocalDate cursor = startDate;
        while (!cursor.isAfter(endDate)) {
            days.add(evaluateCheckoutDay(
                    cursor,
                    today,
                    nowDateTime,
                    nowTime,
                    mergedItems,
                    productContexts,
                    inventoryByProductDate
            ));
            cursor = cursor.plusDays(1);
        }
        return new TicketCheckoutAvailableDatesResponse(
                today.toString(),
                startDate.toString(),
                endDate.toString(),
                days
        );
    }

    public TicketInventoryDayView updateInventoryDay(String identity, TicketInventoryDayUpdateRequest request) {
        InventoryIdentity inventoryIdentity = parseInventoryIdentity(identity);
        TicketProductRow product = resolveProduct(inventoryIdentity.productCode());
        TicketProductView.SkuRule skuRule = findSku(product, inventoryIdentity.skuId());
        TicketInventoryRow existing = ticketAdminMapper.findStoredInventoryRowByNo(identity);
        TicketInventoryRow displayed = ticketAdminMapper.findInventoryRowByNo(identity);
        int soldStock = existing == null ? 0 : existing.soldStock();
        int lockedStock = existing == null ? 0 : existing.lockedStock();
        int consumedStock = displayed == null ? soldStock + lockedStock : displayed.soldStock() + displayed.lockedStock();
        int totalStock = Math.max(value(request.totalStock()), consumedStock);
        int safetyStock = Math.max(value(request.safetyStock()), 0);
        int affected = ticketAdminMapper.upsertInventoryDay(
                identity,
                product.productCode(),
                skuRule.id(),
                inventoryIdentity.date(),
                inventoryIdentity.timeSlot(),
                value(request.price()),
                totalStock,
                soldStock,
                lockedStock,
                safetyStock,
                normalizePublishStatus(request.publishStatus()),
                normalizeSaleStatus(request.saleStatus()),
                trimToNull(request.restrictionReason()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存票务库存日历失败");
        }
        TicketInventoryRow row = ticketAdminMapper.findInventoryRowByNo(identity);
        if (row == null) {
            throw new IllegalStateException("保存票务库存日历后无法读取");
        }
        return toInventoryView(row);
    }

    public TicketInventoryBatchUpdateResponse updateInventoryBatch(TicketInventoryBatchUpdateRequest request) {
        if (request == null || request.safeItems().isEmpty()) {
            return new TicketInventoryBatchUpdateResponse(0, 0, List.of());
        }
        int updatedCount = 0;
        int skippedCount = 0;
        List<TicketInventoryBatchUpdateResponse.FailedItem> failedItems = new ArrayList<>();
        List<TicketInventoryBatchUpdateRequest.Item> items = request.safeItems();
        for (int index = 0; index < items.size(); index++) {
            TicketInventoryBatchUpdateRequest.Item item = items.get(index);
            try {
                boolean updated = updateInventoryBatchItem(item, request.operator());
                if (updated) {
                    updatedCount++;
                } else {
                    skippedCount++;
                }
            } catch (BizException exception) {
                failedItems.add(failedItem(index, item, exception.code(), exception.getMessage()));
            } catch (RuntimeException exception) {
                failedItems.add(failedItem(index, item, "ADMIN_TICKET_INVENTORY_BATCH_ITEM_FAILED", exception.getMessage()));
            }
        }
        return new TicketInventoryBatchUpdateResponse(updatedCount, skippedCount, failedItems);
    }

    public PageResult<Map<String, Object>> instances(
            String ticketNo,
            String orderNo,
            String productId,
            String status,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedTicketNo = trimToNull(ticketNo);
        String normalizedOrderNo = trimToNull(orderNo);
        String normalizedProductId = trimToNull(productId);
        String normalizedStatus = normalizeOptionalTicketInstanceStatus(status);
        long total = ticketAdminMapper.countTicketInstances(
                normalizedTicketNo,
                normalizedOrderNo,
                normalizedProductId,
                normalizedStatus
        );
        List<Map<String, Object>> list = ticketAdminMapper.findTicketInstances(
                        normalizedTicketNo,
                        normalizedOrderNo,
                        normalizedProductId,
                        normalizedStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(row -> toTicketInstance(row, false))
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> instance(String ticketNo) {
        TicketInstanceRow row = resolveTicketInstance(ticketNo);
        return toTicketInstance(row, true);
    }

    public Map<String, Object> voidInstance(String ticketNo, Map<String, Object> request) {
        TicketInstanceRow row = resolveTicketInstance(ticketNo);
        Map<String, Object> payload = mutable(request);
        String reason = requireText(text(payload.get("reason")), "reason");
        if (reason.length() > 512) {
            throw new BizException("ADMIN_TICKET_INSTANCE_VOID_REASON_TOO_LONG", "作废原因不能超过 512 个字符");
        }
        if (!TICKET_INSTANCE_VOIDABLE_STATUSES.contains(row.status())) {
            throw new BizException("ADMIN_TICKET_INSTANCE_VOID_STATUS_INVALID", "当前票码状态不允许作废");
        }
        String operator = normalizeOperator(text(payload.get("operator")));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = ticketAdminMapper.updateTicketInstanceVoided(row.ticketNo(), operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_TICKET_INSTANCE_NOT_FOUND", "票码实例不存在");
        }
        insertTicketInstanceOperationLog(
                row,
                "void",
                operator,
                "admin",
                row.verifyPoint(),
                row.status(),
                "voided",
                reason,
                reason,
                Map.of("reason", reason),
                now
        );
        return toTicketInstance(resolveTicketInstance(row.ticketNo()), true);
    }

    public Map<String, Object> resendInstance(String ticketNo) {
        TicketInstanceRow row = resolveTicketInstance(ticketNo);
        String operator = "当前用户";
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = ticketAdminMapper.updateTicketInstanceResent(row.ticketNo(), operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_TICKET_INSTANCE_NOT_FOUND", "票码实例不存在");
        }
        insertTicketInstanceOperationLog(
                row,
                "resend",
                operator,
                "admin",
                row.verifyPoint(),
                row.status(),
                row.status(),
                "补发票码",
                "补发票码",
                Map.of("ticketNo", row.ticketNo()),
                now
        );
        return toTicketInstance(resolveTicketInstance(row.ticketNo()), true);
    }

    public PageResult<Map<String, Object>> verifications(String keyword, String status, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedKeyword = trimToNull(keyword);
        String normalizedStatus = normalizeVerificationStatus(status);
        long total = ticketAdminMapper.countTicketVerificationRows(normalizedKeyword, normalizedStatus, null, null, null);
        List<Map<String, Object>> list = ticketAdminMapper.findTicketVerificationRows(
                normalizedKeyword,
                normalizedStatus,
                null,
                null,
                null,
                window.limit(),
                window.offset()
                )
                .stream()
                .map(this::toTicketVerificationRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<Map<String, Object>> annualCards(
            String keyword,
            String mobile,
            String idCard,
            String orderNo,
            String memberNo,
            String externalUserId,
            String cardNo,
            String status,
            String productCode,
            String createdAtStart,
            String createdAtEnd,
            String activatedAtStart,
            String activatedAtEnd,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeAnnualCardStatus(status);
        OffsetDateTime createdStart = parseApiTime(createdAtStart);
        OffsetDateTime createdEnd = parseApiTime(createdAtEnd);
        OffsetDateTime activatedStart = parseApiTime(activatedAtStart);
        OffsetDateTime activatedEnd = parseApiTime(activatedAtEnd);
        long total = ticketAdminMapper.countAnnualCards(
                trimToNull(keyword),
                trimToNull(mobile),
                trimToNull(idCard),
                trimToNull(orderNo),
                trimToNull(memberNo),
                trimToNull(externalUserId),
                trimToNull(cardNo),
                normalizedStatus,
                trimToNull(productCode),
                createdStart,
                createdEnd,
                activatedStart,
                activatedEnd
        );
        List<Map<String, Object>> list = ticketAdminMapper.findAnnualCards(
                        trimToNull(keyword),
                        trimToNull(mobile),
                        trimToNull(idCard),
                        trimToNull(orderNo),
                        trimToNull(memberNo),
                        trimToNull(externalUserId),
                        trimToNull(cardNo),
                        normalizedStatus,
                        trimToNull(productCode),
                        createdStart,
                        createdEnd,
                        activatedStart,
                        activatedEnd,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toAnnualCardView)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> annualCard(String identity) {
        Map<String, Object> row = ticketAdminMapper.findAnnualCardByIdentity(requireText(identity, "cardId"));
        if (row == null) {
            throw new BizException("ADMIN_TICKET_ANNUAL_CARD_NOT_FOUND", "年卡资产不存在");
        }
        return toAnnualCardView(row);
    }

    public Map<String, Object> activateAnnualCard(String identity, Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        if (!Boolean.TRUE.equals(payload.get("faceCaptureConfirmed"))) {
            throw new BizException("ADMIN_TICKET_ANNUAL_CARD_FACE_CONFIRM_REQUIRED", "请先确认线下录脸已完成");
        }
        Map<String, Object> before = annualCard(identity);
        if (!"PENDING_ACTIVATION".equals(text(before.get("status")))) {
            throw new BizException("ADMIN_TICKET_ANNUAL_CARD_STATUS_INVALID", "仅待激活年卡可以激活");
        }
        String operator = normalizeOperator(text(payload.get("operator")));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        Map<String, Object> cardRule = mapValue(before.get("cardRuleSnapshot"));
        // 年卡有效期按自然日计算：从激活当天 00:00:00 起，至有效截止日 23:59:59
        OffsetDateTime validFrom = now.toLocalDate().atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
        OffsetDateTime validTo = annualCardValidTo(validFrom, cardRule);
        int affected = ticketAdminMapper.activateAnnualCard(
                identity,
                trimToNull(text(payload.get("physicalCardNo"))),
                trimToNull(text(payload.get("activationStoreId"))),
                trimToNull(text(payload.get("activationStoreName"))),
                operator,
                validFrom,
                validTo,
                trimToNull(text(payload.get("remark"))),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_TICKET_ANNUAL_CARD_STATUS_INVALID", "年卡已被激活或状态已变化，请刷新后重试");
        }
        ticketAdminMapper.updateAnnualCardFulfillmentActivated(identity, now);
        return annualCard(identity);
    }

    public Map<String, Object> miniProgramAnnualCards(String memberNo, String externalUserId, String status, int page, int size) {
        PageResult<Map<String, Object>> result = annualCards(
                null,
                null,
                null,
                null,
                memberNo,
                externalUserId,
                null,
                status,
                null,
                null,
                null,
                null,
                null,
                page,
                size
        );
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("list", result.list());
        response.put("total", result.total());
        response.put("statusCounts", annualCardStatusCounts(memberNo, externalUserId));
        return response;
    }

    public Map<String, Object> manualVerify(Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        String ticketNo = requireText(firstText(text(payload.get("ticketNo")), text(payload.get("couponCode"))), "ticketNo");
        String verifyPoint = defaultText(firstText(text(payload.get("verifyPoint")), text(payload.get("deviceNo"))), "admin-console");
        String operator = normalizeOperator(text(payload.get("operator")));
        String remark = defaultText(text(payload.get("remark")), "后台人工核销");
        TicketInstanceRow updatedRow = verifyTicketInstance(
                ticketNo,
                verifyPoint,
                operator,
                "admin",
                "后台人工核销",
                remark,
                payload
        );
        return toTicketInstance(updatedRow, true);
    }

    public TicketVerificationResponse deviceVerify(VerifyCouponRequest request) {
        String ticketNo = requireText(text(request.couponCode()), "couponCode");
        String deviceNo = requireText(text(request.deviceNo()), "deviceNo");
        String operator = resolveOperatorName(request, deviceNo);
        TicketInstanceRow updatedRow = verifyTicketInstance(
                ticketNo,
                deviceNo,
                operator,
                "device",
                "商米设备核销",
                "商米设备核销",
                Map.of("ticketNo", ticketNo, "deviceNo", deviceNo)
        );
        TicketVerificationRow row = ticketAdminMapper.findLatestTicketVerificationRow(updatedRow.ticketNo(), deviceNo);
        return row == null
                ? new TicketVerificationResponse(
                updatedRow.ticketNo(),
                updatedRow.ticketNo(),
                firstText(updatedRow.productName(), "快速通票码"),
                "SUCCESS",
                operator,
                OffsetDateTime.now(DEFAULT_ZONE).toInstant().toEpochMilli(),
                "核销成功",
                "SUCCESS"
        )
                : toDeviceVerificationRecord(row);
    }

    public List<TicketVerificationResponse> deviceVerificationRecords(
            String deviceNo,
            LocalDate verificationDate,
            int page,
            int pageSize
    ) {
        String normalizedDeviceNo = requireText(trimToNull(deviceNo), "deviceNo");
        LocalDate targetDate = verificationDate == null ? LocalDate.now(DEFAULT_ZONE) : verificationDate;
        OffsetDateTime verifiedAtStart = targetDate.atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
        OffsetDateTime verifiedAtEnd = targetDate.plusDays(1).atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
        PageWindow window = pageWindow(page, Math.min(pageSize, 100));
        return ticketAdminMapper.findTicketVerificationRows(
                        null,
                        null,
                        normalizedDeviceNo,
                        verifiedAtStart,
                        verifiedAtEnd,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toDeviceVerificationRecord)
                .toList();
    }

    private TicketInstanceRow verifyTicketInstance(
            String ticketNo,
            String verifyPoint,
            String operator,
            String operatorType,
            String reason,
            String remark,
            Map<String, Object> payload
    ) {
        TicketInstanceRow row = resolveTicketInstance(ticketNo);
        if (!TICKET_INSTANCE_VOIDABLE_STATUSES.contains(row.status())) {
            throw new BizException("ADMIN_TICKET_INSTANCE_VERIFY_STATUS_INVALID", "当前票码状态不允许核销");
        }
        if (row.remainingUseTimes() <= 0) {
            throw new BizException("ADMIN_TICKET_INSTANCE_VERIFY_TIMES_EMPTY", "票码剩余核销次数不足");
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        TicketValidityGuard.ensureWithinValidityWindow(row.visitDate(), row.validStartAt(), row.validEndAt(), now);
        String afterStatus = row.remainingUseTimes() <= 1 ? "used" : "partiallyUsed";
        int affected = ticketAdminMapper.updateTicketInstanceVerified(row.ticketNo(), afterStatus, verifyPoint, operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_TICKET_INSTANCE_VERIFY_FAILED", "票码核销失败，请刷新后重试");
        }
        insertTicketInstanceOperationLog(
                row,
                "verify",
                operator,
                operatorType,
                verifyPoint,
                row.status(),
                afterStatus,
                reason,
                remark,
                payload,
                now
        );
        TicketInstanceRow updatedRow = resolveTicketInstance(row.ticketNo());
        syncLocalFastPassVerification(updatedRow, now);
        return updatedRow;
    }

    private void syncLocalFastPassVerification(TicketInstanceRow row, OffsetDateTime now) {
        VerificationTransition ticketTransition = transitionByUsage(row.usedTimes(), row.totalUseTimes());
        ticketAdminMapper.updateLocalFulfillmentAfterVerify(
                row.ticketNo(),
                ticketTransition.fulfillmentStatus(),
                ticketTransition.ticketStatus(),
                row.usedTimes(),
                row.totalUseTimes(),
                now
        );
        List<TicketInstanceRow> orderRows = ticketAdminMapper.findTicketInstances(null, row.orderNo(), null, null, 200, 0);
        int totalUseTimes = orderRows.stream().mapToInt(TicketInstanceRow::totalUseTimes).sum();
        int usedTimes = orderRows.stream().mapToInt(TicketInstanceRow::usedTimes).sum();
        VerificationTransition orderTransition = transitionByUsage(usedTimes, totalUseTimes);
        ticketAdminMapper.updateLocalOrderStatusAfterVerify(
                row.orderNo(),
                orderTransition.orderStatus(),
                orderTransition.fulfillmentStatus(),
                now
        );
        syncPackageFulfillmentAfterLocalVerify(row.orderNo(), row.orderItemId(), orderRows);
    }

    /**
     * 本地快速通票码核销后，按 PKG-{itemNo}-{seq} 回写套餐明细已用数量与状态。
     * 小程序套餐明细读 park_package_fulfillment，不回写会一直显示待使用。
     */
    private void syncPackageFulfillmentAfterLocalVerify(
            String orderNo,
            String orderItemId,
            List<TicketInstanceRow> orderRows
    ) {
        String packageItemNo = packageItemNoFromOrderItemId(orderItemId);
        if (!StringUtils.hasText(packageItemNo) || orderRows == null || orderRows.isEmpty()) {
            return;
        }
        String prefix = "PKG-" + packageItemNo + "-";
        int quantity = 0;
        int usedQuantity = 0;
        for (TicketInstanceRow ticket : orderRows) {
            String itemId = ticket == null ? null : ticket.orderItemId();
            if (!StringUtils.hasText(itemId) || !itemId.startsWith(prefix)) {
                continue;
            }
            quantity++;
            if (ticket.remainingUseTimes() <= 0 || "used".equalsIgnoreCase(ticket.status())) {
                usedQuantity++;
            }
        }
        if (quantity <= 0) {
            return;
        }
        String status = usedQuantity >= quantity ? "USED" : (usedQuantity > 0 ? "PARTIAL" : "UNUSED");
        ticketAdminMapper.updatePackageFulfillmentAfterLocalVerify(orderNo, packageItemNo, usedQuantity, status);
    }

    private String packageItemNoFromOrderItemId(String orderItemId) {
        if (!StringUtils.hasText(orderItemId) || !orderItemId.startsWith("PKG-")) {
            return null;
        }
        int lastDash = orderItemId.lastIndexOf('-');
        if (lastDash <= 4) {
            return null;
        }
        String itemNo = orderItemId.substring(4, lastDash);
        return StringUtils.hasText(itemNo) ? itemNo : null;
    }

    private boolean updateInventoryBatchItem(TicketInventoryBatchUpdateRequest.Item item, String defaultOperator) {
        if (item == null) {
            throw new BizException("ADMIN_TICKET_INVENTORY_BATCH_ITEM_INVALID", "库存批量更新项不能为空");
        }
        if (!hasInventoryBatchUpdates(item)) {
            return false;
        }
        String inventoryNo = resolveBatchInventoryNo(item);
        TicketInventoryRow existing = ticketAdminMapper.findInventoryRowByNo(inventoryNo);
        if (existing == null) {
            return false;
        }
        int minimumStock = existing.soldStock() + existing.lockedStock();
        int totalStock = item.totalStock() == null
                ? existing.totalStock()
                : Math.max(item.totalStock(), minimumStock);
        int safetyStock = item.safetyStock() == null
                ? existing.safetyStock()
                : Math.max(item.safetyStock(), 0);
        int affected = ticketAdminMapper.updateExistingInventoryDay(
                inventoryNo,
                item.price() == null ? existing.price() : Math.max(item.price(), 0L),
                totalStock,
                safetyStock,
                item.publishStatus() == null ? existing.publishStatus() : normalizePublishStatus(item.publishStatus()),
                item.saleStatus() == null ? existing.saleStatus() : normalizeSaleStatus(item.saleStatus()),
                item.restrictionReason() == null ? existing.restrictionReason() : trimToNull(item.restrictionReason()),
                normalizeOperator(firstText(item.operator(), defaultOperator)),
                OffsetDateTime.now()
        );
        return affected > 0;
    }

    private boolean hasInventoryBatchUpdates(TicketInventoryBatchUpdateRequest.Item item) {
        return item.price() != null
                || item.totalStock() != null
                || item.safetyStock() != null
                || item.publishStatus() != null
                || item.saleStatus() != null
                || item.restrictionReason() != null;
    }

    private String resolveBatchInventoryNo(TicketInventoryBatchUpdateRequest.Item item) {
        String inventoryNo = firstText(item.inventoryNo(), item.id());
        if (StringUtils.hasText(inventoryNo)) {
            return inventoryNo;
        }
        String productCode = requireText(firstText(item.productCode(), item.productId()), "productCode");
        String skuId = requireText(item.skuId(), "skuId");
        LocalDate date = parseDate(requireText(firstText(item.date(), item.inventoryDate()), "date"));
        return buildInventoryNo(productCode, skuId, date, item.timeSlot());
    }

    private TicketInventoryBatchUpdateResponse.FailedItem failedItem(
            int index,
            TicketInventoryBatchUpdateRequest.Item item,
            String code,
            String message
    ) {
        return new TicketInventoryBatchUpdateResponse.FailedItem(
                index,
                item == null ? null : firstText(item.inventoryNo(), item.id()),
                item == null ? null : firstText(item.productCode(), item.productId()),
                item == null ? null : item.skuId(),
                item == null ? null : firstText(item.date(), item.inventoryDate()),
                code,
                StringUtils.hasText(message) ? message : "库存批量更新失败"
        );
    }

    private TicketProductView toProductView(TicketProductRow row) {
        List<TicketProductView.SkuRule> skuRules = readList(row.skuRules(), SKU_LIST_TYPE, defaultSkuRules(row.productCode(), row.minPrice()));
        List<TicketProductView.AuditRecord> audits = readList(row.auditRecords(), AUDIT_LIST_TYPE, List.of());
        if (audits.isEmpty()) {
            audits = List.of(new TicketProductView.AuditRecord(
                    row.productCode() + "_sync",
                    "同步配置",
                    row.operator(),
                    formatTime(row.updatedAt()),
                    "同步票务商品配置"
            ));
        }
        return new TicketProductView(
                row.id(),
                row.productCode(),
                displayFamilyPackageTitle(row.productCode(), row.title()),
                displayFamilyPackageSubtitle(row.productCode(), row.subtitle()),
                row.productType(),
                row.categorySection(),
                row.classifyName(),
                TicketProductView.resolveDisplaySection(row.productType(), row.categorySection(), row.classifyName()),
                row.admissionMode(),
                row.capacityMode(),
                row.fulfillmentType(),
                row.realNameRequired(),
                readList(row.requiredFields(), STRING_LIST_TYPE, defaultRequiredFields(row.productType(), row.categorySection(), row.fulfillmentType())),
                defaultText(row.travelerSlotMode(), defaultTravelerSlotMode(row.productType(), row.categorySection(), row.fulfillmentType())),
                readList(row.verificationMethods(), STRING_LIST_TYPE, defaultVerificationMethods(row.productType(), row.categorySection(), row.fulfillmentType())),
                readList(row.entryMethods(), STRING_LIST_TYPE, defaultEntryMethods(row.productType(), row.categorySection(), row.fulfillmentType())),
                defaultText(row.usageInstructionHtml(), row.notice()),
                readMap(row.cardRule(), defaultCardRule(null, row.productType(), row.fulfillmentType(),
                        defaultEntryMethods(row.productType(), row.categorySection(), row.fulfillmentType()))),
                readList(row.coverImages(), IMAGE_LIST_TYPE, List.of()),
                readList(row.tags(), STRING_LIST_TYPE, List.of()),
                row.badgeText(),
                row.minPrice(),
                row.maxPrice(),
                row.stockMode(),
                formatTime(row.saleStartAt()),
                formatTime(row.saleEndAt()),
                defaultText(row.dailySaleStartTime(), DEFAULT_DAILY_SALE_START_TIME),
                defaultText(row.dailySaleEndTime(), DEFAULT_DAILY_SALE_END_TIME),
                formatDate(row.visitStartAt()),
                formatDate(row.visitEndAt()),
                readList(row.blackoutDates(), STRING_LIST_TYPE, List.of()),
                defaultText(row.entryTimeText(), DEFAULT_ENTRY_TIME_TEXT),
                row.entryAddress(),
                row.servicePhone(),
                row.notice(),
                row.refundRule(),
                row.offlineSaleEnabled(),
                row.offlineIssueMode(),
                readList(row.posTerminalScope(), STRING_LIST_TYPE, List.of()),
                readList(row.gateDeviceScope(), STRING_LIST_TYPE, List.of()),
                readList(row.verificationChannels(), STRING_LIST_TYPE, List.of()),
                row.idCardVerificationRequired(),
                row.memberCodeVerificationRequired(),
                row.manualFallbackEnabled(),
                readList(row.addons(), ADDON_LIST_TYPE, List.of()),
                audits,
                displayFamilyPackageSkuRules(row.productCode(), row.title(), skuRules),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt()),
                readList(row.packageItems(), PACKAGE_ITEM_LIST_TYPE, List.of()),
                TicketProductView.buildPackageInfo(
                        row.productType(),
                        row.minPrice(),
                        formatTime(row.saleEndAt()),
                        row.refundRule(),
                        readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                        readList(row.packageItems(), PACKAGE_ITEM_LIST_TYPE, List.of()),
                        null
                )
        );
    }

    private TicketProductAuditView toAuditView(TicketProductRow row) {
        TicketProductView product = toProductView(row);
        TicketProductView.AuditRecord submitted = latestAudit(product.auditRecords(), "提交审核");
        TicketProductView.AuditRecord reviewed = latestReviewAudit(product.auditRecords());
        TicketProductView.AuditRecord rejected = latestAudit(product.auditRecords(), "退回修改");
        String auditStatus = auditStatus(row.publishStatus(), rejected);
        return new TicketProductAuditView(
                auditId(row.productCode()),
                row.id(),
                row.productCode(),
                row.title(),
                row.productType(),
                row.categorySection(),
                auditStatus,
                row.publishStatus(),
                submitted == null ? row.operator() : submitted.operator(),
                submitted == null ? null : submitted.operatedAt(),
                reviewed == null ? null : reviewed.operator(),
                reviewed == null ? null : reviewed.operatedAt(),
                rejected == null ? null : rejected.remark(),
                auditChecks(row, product),
                product.channels(),
                product.updatedAt(),
                product
        );
    }

    private List<TicketProductAuditView.CheckItem> auditChecks(TicketProductRow row, TicketProductView product) {
        List<TicketProductAuditView.CheckItem> checks = new ArrayList<>();
        checks.add(check(
                "basic",
                "商品基础信息",
                StringUtils.hasText(product.title()) && product.coverImages() != null && !product.coverImages().isEmpty(),
                "商品标题和图片已配置",
                "商品标题或图片未配置"
        ));
        checks.add(check(
                "sku",
                "票种规则",
                product.skuRules() != null && !product.skuRules().isEmpty(),
                "票种规则已配置",
                "缺少票种规则"
        ));
        checks.add(check(
                "channel",
                "售卖渠道",
                product.channels() != null && !product.channels().isEmpty(),
                "售卖渠道已配置",
                "缺少售卖渠道"
        ));
        List<TicketProductView.SkuRule> skuRules = product.skuRules() == null ? List.of() : product.skuRules();
        boolean realNameReady = skuRules.stream().allMatch(rule ->
                "noRealName".equals(rule.travelerSlotMode())
                        || (rule.requiredFields() != null && !rule.requiredFields().isEmpty())
                        || rule.mobileRequired()
                        || rule.certificateRequired()
        );
        checks.add(check("traveler", "实名核验", realNameReady, "实名或免实名规则已配置", "缺少实名或免实名规则"));
        boolean requiresZhiyoubao = requiresZhiyoubaoGoodsCode(
                row.productType(),
                row.categorySection(),
                row.fulfillmentType()
        );
        boolean zhiyoubaoReady = !requiresZhiyoubao
                || skuRules.stream().allMatch(rule -> StringUtils.hasText(rule.zhiyoubaoGoodsCode()));
        checks.add(check(
                "zhiyoubao",
                "智游宝商品编码",
                zhiyoubaoReady,
                requiresZhiyoubao ? "智游宝商品编码已配置" : "当前履约类型无需智游宝商品编码",
                "存在票种缺少智游宝商品编码"
        ));
        List<TicketInventoryRow> inventoryRows = ticketAdminMapper.findInventoryRows(
                row.productCode(),
                null,
                null,
                null,
                null,
                null
        );
        checks.add(check("inventory", "价格库存", !inventoryRows.isEmpty(), "已配置库存日历", "未找到持久化库存日历"));
        return checks;
    }

    private TicketProductAuditView.CheckItem check(
            String code,
            String name,
            boolean passed,
            String successMessage,
            String failureMessage
    ) {
        return new TicketProductAuditView.CheckItem(
                code,
                name,
                passed ? "passed" : "failed",
                passed ? "info" : "error",
                passed ? successMessage : failureMessage
        );
    }

    private TicketInventoryDayView toInventoryView(TicketInventoryRow row) {
        int availableStock = Math.max(row.totalStock() - row.soldStock() - row.lockedStock() - row.safetyStock(), 0);
        return new TicketInventoryDayView(
                row.inventoryNo(),
                row.productCode(),
                row.skuId(),
                row.inventoryDate().toString(),
                row.price(),
                row.totalStock(),
                row.soldStock(),
                row.lockedStock(),
                availableStock,
                row.safetyStock(),
                row.publishStatus(),
                row.timeSlot(),
                row.saleStatus(),
                row.restrictionReason(),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private Map<String, Object> toTicketInstance(TicketInstanceRow row, boolean withOperationLogs) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("ticketNo", row.ticketNo());
        view.put("orderNo", row.orderNo());
        view.put("orderItemId", row.orderItemId());
        view.put("productId", firstText(row.productId(), row.productCode()));
        view.put("productCode", row.productCode());
        view.put("productName", row.productName());
        view.put("skuId", row.skuId());
        view.put("skuName", row.skuName());
        view.put("memberNo", row.memberNo());
        view.put("memberNameMasked", row.memberNameMasked());
        view.put("holderNameMasked", row.holderNameMasked());
        view.put("holderMobileMasked", row.holderMobileMasked());
        view.put("holderIdCardMasked", row.holderIdCardMasked());
        view.put("visitDate", formatDate(row.visitDate()));
        view.put("validStartAt", formatTime(row.validStartAt()));
        view.put("validEndAt", formatTime(row.validEndAt()));
        view.put("status", row.status());
        view.put("totalUseTimes", row.totalUseTimes());
        view.put("remainingUseTimes", row.remainingUseTimes());
        view.put("usedTimes", row.usedTimes());
        view.put("refundStatus", row.refundStatus());
        view.put("channel", row.channel());
        view.put("verifyPoint", row.verifyPoint());
        view.put("lastVerifiedAt", formatTime(row.lastVerifiedAt()));
        view.put("issuedAt", formatTime(row.issuedAt()));
        view.put("voidedAt", formatTime(row.voidedAt()));
        view.put("refundedAt", formatTime(row.refundedAt()));
        view.put("expiredAt", formatTime(row.expiredAt()));
        view.put("lastResendAt", formatTime(row.lastResendAt()));
        view.put("resendCount", row.resendCount());
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        if (withOperationLogs) {
            List<Map<String, Object>> logs = ticketAdminMapper.findTicketInstanceOperationLogs(row.ticketNo())
                    .stream()
                    .map(this::toTicketInstanceOperationLog)
                    .toList();
            view.put("operationLogs", logs);
        }
        return view;
    }

    private Map<String, Object> toTicketInstanceOperationLog(TicketInstanceOperationLogRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("logId", row.logId());
        view.put("ticketNo", row.ticketNo());
        view.put("orderNo", row.orderNo());
        view.put("operationType", row.operationType());
        view.put("operationStatus", row.operationStatus());
        view.put("operatorType", row.operatorType());
        view.put("operatorName", row.operatorName());
        view.put("verifyPoint", row.verifyPoint());
        view.put("beforeStatus", row.beforeStatus());
        view.put("afterStatus", row.afterStatus());
        view.put("reason", row.reason());
        view.put("remark", row.remark());
        view.put("operatedAt", formatTime(row.operatedAt()));
        return view;
    }

    private Map<String, Object> toTicketVerificationRecord(TicketVerificationRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("verificationNo", row.logId());
        view.put("couponCode", row.ticketNo());
        view.put("couponName", row.productName());
        view.put("status", toFrontendVerificationStatus(row.operationStatus()));
        view.put("operatorName", row.operatorName());
        view.put("verifiedAt", formatTime(row.operatedAt()));
        view.put("message", firstText(row.remark(), row.reason(), "核销成功"));
        view.put("ticketNo", row.ticketNo());
        view.put("orderNo", row.orderNo());
        view.put("productName", row.productName());
        view.put("verifyPoint", row.verifyPoint());
        view.put("beforeStatus", row.beforeStatus());
        view.put("afterStatus", row.afterStatus());
        return view;
    }

    private Map<String, Object> toAnnualCardView(Map<String, Object> row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        row.forEach((key, value) -> {
            if (!key.endsWith("Json")) {
                view.put(key, value);
            }
        });
        copyJsonValue(view, row, "entryMethodsJson", "entryMethods", List.of());
        copyJsonValue(view, row, "cardRuleSnapshotJson", "cardRuleSnapshot", Map.of());
        copyJsonValue(view, row, "sourceOrderSnapshotJson", "sourceOrderSnapshot", Map.of());
        copyJsonValue(view, row, "memberSnapshotJson", "memberSnapshot", Map.of());
        copyJsonValue(view, row, "activationLogsJson", "activationLogs", List.of());
        copyJsonValue(view, row, "statusLogsJson", "statusLogs", List.of());
        view.put("entryMethods", view.getOrDefault("entryMethods", List.of()));
        view.put("usageInstructionSummary", defaultText(text(view.get("usageInstructionSummary")), "按年卡使用说明入园"));
        return view;
    }

    private void copyJsonValue(
            Map<String, Object> view,
            Map<String, Object> row,
            String sourceKey,
            String targetKey,
            Object defaultValue
    ) {
        Object raw = row.get(sourceKey);
        if (raw == null) {
            view.put(targetKey, defaultValue);
            return;
        }
        try {
            view.put(targetKey, objectMapper.readValue(String.valueOf(raw), Object.class));
        } catch (Exception exception) {
            view.put(targetKey, defaultValue);
        }
    }

    private TicketVerificationResponse toDeviceVerificationRecord(TicketVerificationRow row) {
        return new TicketVerificationResponse(
                row.logId(),
                row.ticketNo(),
                firstText(row.productName(), "快速通票码"),
                toFrontendVerificationStatus(row.operationStatus()),
                firstText(row.operatorName(), deviceOperatorName(row.verifyPoint())),
                row.operatedAt() == null ? 0L : row.operatedAt().toInstant().toEpochMilli(),
                firstText(row.remark(), row.reason(), "核销成功"),
                effectiveVerificationStatus(row)
        );
    }

    private TicketInventoryDayView synthesizeInventoryDay(
            TicketProductRow product,
            TicketProductView.SkuRule skuRule,
            LocalDate date,
            List<String> blackoutDates
    ) {
        boolean blackout = blackoutDates.contains(date.toString());
        String publishStatus = product.publishStatus();
        String saleStatus = blackout ? "restricted" : "published".equals(publishStatus) ? "onSale" : "closed";
        String inventoryNo = buildInventoryNo(product.productCode(), skuRule.id(), date, null);
        return new TicketInventoryDayView(
                inventoryNo,
                product.productCode(),
                skuRule.id(),
                date.toString(),
                skuRule.basePrice() > 0 ? skuRule.basePrice() : product.minPrice(),
                0,
                0,
                0,
                0,
                0,
                publishStatus,
                null,
                saleStatus,
                blackout ? "黑名单日期不可售" : null,
                product.operator(),
                formatTime(product.updatedAt())
        );
    }

    private TicketCalendarBatchResponse.ProductCalendarView buildCalendarBatchProduct(
            String productCode,
            TicketProductRow product,
            LocalDate startDate,
            LocalDate endDate,
            Map<String, TicketInventoryDayView> persisted,
            boolean includeSkuInventory
    ) {
        if (product == null) {
            return new TicketCalendarBatchResponse.ProductCalendarView(
                    productCode,
                    "NOT_SALEABLE",
                    "票务商品不存在",
                    List.of()
            );
        }
        if (!visibleInMiniProgram(product)) {
            return new TicketCalendarBatchResponse.ProductCalendarView(
                    productCode,
                    "NOT_SALEABLE",
                    "票务商品对当前渠道不可见",
                    List.of()
            );
        }
        if (!"published".equals(product.publishStatus())) {
            return new TicketCalendarBatchResponse.ProductCalendarView(
                    productCode,
                    "NOT_SALEABLE",
                    "票务商品未发布",
                    List.of()
            );
        }
        List<TicketProductView.SkuRule> skuRules = readList(
                product.skuRules(),
                SKU_LIST_TYPE,
                defaultSkuRules(product.productCode(), product.minPrice())
        );
        if (skuRules.isEmpty()) {
            return new TicketCalendarBatchResponse.ProductCalendarView(
                    productCode,
                    "NOT_SALEABLE",
                    "票务商品暂无可售票种",
                    List.of()
            );
        }
        Map<String, String> variantCodesBySkuId = new LinkedHashMap<>();
        for (TicketProductView.SkuRule skuRule : skuRules) {
            variantCodesBySkuId.put(skuRule.id(), skuRule.variantCode());
        }
        List<String> blackoutDates = readList(product.blackoutDates(), STRING_LIST_TYPE, List.of());
        List<TicketCalendarBatchResponse.CalendarDayView> days = new ArrayList<>();
        LocalDate cursor = startDate;
        while (!cursor.isAfter(endDate)) {
            List<TicketInventoryDayView> skuDays = new ArrayList<>();
            for (TicketProductView.SkuRule skuRule : skuRules) {
                String inventoryNo = buildInventoryNo(product.productCode(), skuRule.id(), cursor, null);
                TicketInventoryDayView dayView = persisted.getOrDefault(
                        inventoryNo,
                        synthesizeInventoryDay(product, skuRule, cursor, blackoutDates)
                );
                skuDays.add(dayView);
            }
            days.add(summarizeCalendarBatchDay(cursor, skuDays, variantCodesBySkuId, includeSkuInventory));
            cursor = cursor.plusDays(1);
        }
        return new TicketCalendarBatchResponse.ProductCalendarView(productCode, "SUCCESS", "", days);
    }

    private TicketCalendarBatchResponse.CalendarDayView summarizeCalendarBatchDay(
            LocalDate date,
            List<TicketInventoryDayView> skuDays,
            Map<String, String> variantCodesBySkuId,
            boolean includeSkuInventory
    ) {
        List<TicketCalendarBatchResponse.SkuInventoryView> skuInventories =
                buildSkuInventories(skuDays, variantCodesBySkuId, includeSkuInventory);
        long minAvailablePrice = 0L;
        long minOnSalePrice = 0L;
        int availableStock = 0;
        String restrictionReason = "";
        boolean hasOnSale = false;
        boolean hasAvailable = false;
        for (TicketInventoryDayView skuDay : skuDays) {
            if ("onSale".equals(skuDay.saleStatus())) {
                hasOnSale = true;
                if (skuDay.price() > 0 && (minOnSalePrice <= 0 || skuDay.price() < minOnSalePrice)) {
                    minOnSalePrice = skuDay.price();
                }
                if (skuDay.availableStock() > 0) {
                    hasAvailable = true;
                    availableStock += skuDay.availableStock();
                    if (minAvailablePrice <= 0 || skuDay.price() < minAvailablePrice) {
                        minAvailablePrice = skuDay.price();
                    }
                }
            }
            if (!StringUtils.hasText(restrictionReason) && StringUtils.hasText(skuDay.restrictionReason())) {
                restrictionReason = skuDay.restrictionReason().trim();
            }
        }
        if (hasAvailable) {
            return new TicketCalendarBatchResponse.CalendarDayView(
                    date.toString(),
                    minAvailablePrice,
                    availableStock,
                    "ON_SALE",
                    "",
                    skuInventories
            );
        }
        if (hasOnSale) {
            return new TicketCalendarBatchResponse.CalendarDayView(
                    date.toString(),
                    minOnSalePrice,
                    0,
                    "SOLD_OUT",
                    defaultText(restrictionReason, "当前日期库存不足"),
                    skuInventories
            );
        }
        return new TicketCalendarBatchResponse.CalendarDayView(
                date.toString(),
                0L,
                0,
                "NOT_SALEABLE",
                defaultText(restrictionReason, "当前日期不可售"),
                skuInventories
        );
    }

    private List<TicketCalendarBatchResponse.SkuInventoryView> buildSkuInventories(
            List<TicketInventoryDayView> skuDays,
            Map<String, String> variantCodesBySkuId,
            boolean includeSkuInventory
    ) {
        if (!includeSkuInventory) {
            return null;
        }
        List<TicketCalendarBatchResponse.SkuInventoryView> skuInventories = new ArrayList<>();
        for (TicketInventoryDayView skuDay : skuDays) {
            skuInventories.add(new TicketCalendarBatchResponse.SkuInventoryView(
                    skuDay.skuId(),
                    variantCodesBySkuId.get(skuDay.skuId()),
                    skuDay.price(),
                    skuDay.totalStock(),
                    skuDay.soldStock(),
                    skuDay.lockedStock(),
                    skuDay.availableStock(),
                    skuDay.publishStatus(),
                    skuDay.saleStatus(),
                    skuDay.restrictionReason(),
                    skuDay.timeSlot()
            ));
        }
        return skuInventories;
    }

    private boolean matchesInventory(TicketInventoryDayView view, String publishStatus, String saleStatus) {
        boolean publishMatched = publishStatus == null || publishStatus.equals(view.publishStatus());
        boolean saleMatched = saleStatus == null || saleStatus.equals(view.saleStatus());
        return publishMatched && saleMatched;
    }

    private CheckoutProductContext buildCheckoutProductContext(TicketProductRow row) {
        List<TicketProductView.SkuRule> skuRules = readList(
                row.skuRules(),
                SKU_LIST_TYPE,
                defaultSkuRules(row.productCode(), row.minPrice())
        );
        Map<String, String> skuIdByAlias = new LinkedHashMap<>();
        boolean hasComboSameDay = false;
        boolean hasComboDoubleDay = false;
        boolean hasPackageSameDay = false;
        for (TicketProductView.SkuRule rule : skuRules) {
            if (rule == null) {
                continue;
            }
            if (StringUtils.hasText(rule.id())) {
                skuIdByAlias.put(rule.id().trim(), rule.id().trim());
                if (StringUtils.hasText(rule.variantCode())) {
                    skuIdByAlias.putIfAbsent(rule.variantCode().trim(), rule.id().trim());
                }
            }
            if ("sameDay".equals(rule.dayMode())) {
                hasComboSameDay = true;
            }
            if ("doubleDay".equals(rule.dayMode())) {
                hasComboDoubleDay = true;
            }
            if ("sameDay".equalsIgnoreCase(rule.dayMode())) {
                hasPackageSameDay = true;
            }
        }
        Set<String> blackoutDates = new HashSet<>(readList(row.blackoutDates(), STRING_LIST_TYPE, List.of()));
        List<String> channels = readList(row.channels(), STRING_LIST_TYPE, List.of(MINI_PROGRAM_CHANNEL));
        TicketProductView.PackageInfo packageInfo = TicketProductView.buildPackageInfo(
                row.productType(),
                row.minPrice(),
                formatTime(row.saleEndAt()),
                row.refundRule(),
                channels,
                readList(row.packageItems(), PACKAGE_ITEM_LIST_TYPE, List.of()),
                null
        );
        LocalDateTime saleStartAt = row.saleStartAt() == null
                ? null
                : row.saleStartAt().atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime();
        LocalDateTime saleEndAt = row.saleEndAt() == null
                ? null
                : row.saleEndAt().atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime();
        return new CheckoutProductContext(
                row,
                skuIdByAlias,
                blackoutDates,
                channels.contains(MINI_PROGRAM_CHANNEL),
                saleStartAt,
                saleEndAt,
                hasComboSameDay,
                hasComboDoubleDay,
                hasPackageSameDay,
                packageInfo != null && packageInfo.soldOut()
        );
    }

    private String resolveCanonicalSkuId(CheckoutProductContext context, String requestedSku) {
        if (requestedSku == null || context == null) {
            return requestedSku;
        }
        return context.skuIdByAlias().getOrDefault(requestedSku, requestedSku);
    }

    private TicketCheckoutAvailableDatesResponse.DayView evaluateCheckoutDay(
            LocalDate cursor,
            LocalDate today,
            LocalDateTime nowDateTime,
            LocalTime nowTime,
            List<CheckoutDateRequestItem> items,
            Map<String, CheckoutProductContext> productContexts,
            Map<String, Map<LocalDate, List<TicketInventoryDayView>>> inventoryByProductDate
    ) {
        boolean daySaleable = true;
        boolean allPricesPresent = true;
        long totalPriceCent = 0L;
        int minAvailableStock = Integer.MAX_VALUE;
        String dayReason = "";
        List<TicketCheckoutAvailableDatesResponse.ItemView> dayItems = new ArrayList<>(items.size());

        for (CheckoutDateRequestItem item : items) {
            CheckoutDateRequestItem effectiveItem = resolveEffectiveCheckoutItem(item, cursor, today, productContexts);
            CheckoutProductContext context = productContexts.get(effectiveItem.productCode());
            Map<LocalDate, List<TicketInventoryDayView>> productInventory = inventoryByProductDate.get(effectiveItem.productCode());
            List<TicketInventoryDayView> dayRows = productInventory == null ? List.of() : productInventory.getOrDefault(cursor, List.of());
            TicketInventoryDayView matchedRow = selectCheckoutInventoryRow(dayRows, effectiveItem.skuId(), effectiveItem.quantity());

            String outputSkuId = matchedRow != null
                    ? defaultText(matchedRow.skuId(), "")
                    : defaultText(effectiveItem.skuId(), "");
            Long itemPriceCent = matchedRow != null ? matchedRow.price() : null;
            int rawAvailableStock = matchedRow != null ? Math.max(matchedRow.availableStock(), 0) : 0;

            String ruleFailureReason = evaluateCheckoutItemRuleFailure(context, cursor, today, nowDateTime, nowTime);
            boolean itemSaleable;
            int outputAvailableStock;
            String itemReason;

            if (StringUtils.hasText(ruleFailureReason)) {
                itemSaleable = false;
                outputAvailableStock = 0;
                itemReason = ruleFailureReason;
            } else if (matchedRow == null) {
                itemSaleable = false;
                outputAvailableStock = 0;
                itemReason = "暂未开放";
            } else if (!"published".equals(matchedRow.publishStatus()) || !"onSale".equals(matchedRow.saleStatus())) {
                itemSaleable = false;
                outputAvailableStock = 0;
                itemReason = "soldOut".equals(matchedRow.saleStatus())
                        ? "已售罄"
                        : defaultText(matchedRow.restrictionReason(), "暂未开放");
            } else if (rawAvailableStock <= 0) {
                itemSaleable = false;
                outputAvailableStock = 0;
                itemReason = "已售罄";
            } else if (rawAvailableStock < effectiveItem.quantity()) {
                itemSaleable = false;
                outputAvailableStock = rawAvailableStock;
                itemReason = "库存不足";
            } else {
                itemSaleable = true;
                outputAvailableStock = rawAvailableStock;
                itemReason = "";
            }

            if (!itemSaleable) {
                daySaleable = false;
                if (!StringUtils.hasText(dayReason)) {
                    dayReason = itemReason;
                }
            }
            if (itemPriceCent == null) {
                allPricesPresent = false;
            } else {
                totalPriceCent += itemPriceCent * effectiveItem.quantity();
            }
            minAvailableStock = Math.min(minAvailableStock, outputAvailableStock);

            dayItems.add(new TicketCheckoutAvailableDatesResponse.ItemView(
                    effectiveItem.productCode(),
                    outputSkuId,
                    effectiveItem.quantity(),
                    itemPriceCent,
                    outputAvailableStock,
                    itemSaleable,
                    itemReason
            ));
        }

        if (minAvailableStock == Integer.MAX_VALUE) {
            minAvailableStock = 0;
        }
        return new TicketCheckoutAvailableDatesResponse.DayView(
                cursor.toString(),
                daySaleable,
                allPricesPresent ? totalPriceCent : null,
                minAvailableStock,
                daySaleable ? "" : dayReason,
                dayItems
        );
    }

    private CheckoutDateRequestItem resolveEffectiveCheckoutItem(
            CheckoutDateRequestItem item,
            LocalDate cursor,
            LocalDate today,
            Map<String, CheckoutProductContext> productContexts
    ) {
        String pairedProductCode = null;
        if (cursor.isAfter(today)) {
            pairedProductCode = SAME_DAY_TO_ADVANCE_PRODUCT_CODE.get(item.productCode());
        } else if (cursor.isEqual(today)) {
            pairedProductCode = ADVANCE_TO_SAME_DAY_PRODUCT_CODE.get(item.productCode());
        }
        if (pairedProductCode == null) {
            return item;
        }
        CheckoutProductContext pairedContext = productContexts.get(pairedProductCode);
        if (pairedContext == null
                || pairedContext.row() == null
                || !"published".equals(pairedContext.row().publishStatus())
                || !pairedContext.visibleInMiniProgram()) {
            return item;
        }
        // 切到配对商品时 skuId 置空，由 selectCheckoutInventoryRow 自动匹配当日最低价可售 SKU。
        return new CheckoutDateRequestItem(pairedProductCode, null, item.quantity());
    }

    private TicketInventoryDayView selectCheckoutInventoryRow(
            List<TicketInventoryDayView> dayRows,
            String canonicalSkuId,
            int quantity
    ) {
        if (dayRows == null || dayRows.isEmpty()) {
            return null;
        }
        if (StringUtils.hasText(canonicalSkuId)) {
            TicketInventoryDayView firstMatch = null;
            for (TicketInventoryDayView row : dayRows) {
                if (!canonicalSkuId.equals(row.skuId())) {
                    continue;
                }
                if ("published".equals(row.publishStatus()) && "onSale".equals(row.saleStatus())) {
                    return row;
                }
                if (firstMatch == null) {
                    firstMatch = row;
                }
            }
            return firstMatch;
        }
        TicketInventoryDayView bestOnSaleWithStock = null;
        TicketInventoryDayView bestOnSaleAny = null;
        for (TicketInventoryDayView row : dayRows) {
            if ("published".equals(row.publishStatus()) && "onSale".equals(row.saleStatus())) {
                if (row.availableStock() >= quantity) {
                    return row;
                }
                if (row.availableStock() > 0 && bestOnSaleWithStock == null) {
                    bestOnSaleWithStock = row;
                }
                if (bestOnSaleAny == null) {
                    bestOnSaleAny = row;
                }
            }
        }
        if (bestOnSaleWithStock != null) {
            return bestOnSaleWithStock;
        }
        if (bestOnSaleAny != null) {
            return bestOnSaleAny;
        }
        return dayRows.get(0);
    }

    private String evaluateCheckoutItemRuleFailure(
            CheckoutProductContext context,
            LocalDate cursor,
            LocalDate today,
            LocalDateTime nowDateTime,
            LocalTime nowTime
    ) {
        if (context == null || context.row() == null) {
            return "票务商品不存在";
        }
        TicketProductRow product = context.row();
        if (!"published".equals(product.publishStatus())) {
            return "票务商品未发布";
        }
        if (!context.visibleInMiniProgram()) {
            return "票务商品对当前渠道不可见";
        }
        if (cursor.isBefore(today)) {
            return "游玩日期不能早于今天";
        }
        if (product.visitStartAt() != null && cursor.isBefore(product.visitStartAt())) {
            return "暂未开放";
        }
        if (product.visitEndAt() != null && cursor.isAfter(product.visitEndAt())) {
            return "暂未开放";
        }
        LocalDate saleStartDate = context.saleStartAt() == null ? null : context.saleStartAt().toLocalDate();
        LocalDate saleEndDate = context.saleEndAt() == null ? null : context.saleEndAt().toLocalDate();
        if (saleStartDate != null && cursor.isBefore(saleStartDate)) {
            return "暂未开放";
        }
        if (saleEndDate != null && cursor.isAfter(saleEndDate)) {
            return "暂未开放";
        }
        if (cursor.isEqual(today)) {
            if (context.saleStartAt() != null && nowDateTime.isBefore(context.saleStartAt())) {
                return "暂未开放";
            }
            if (context.saleEndAt() != null && nowDateTime.isAfter(context.saleEndAt())) {
                return "已过当日售卖时间";
            }
        }
        if (context.blackoutDates().contains(cursor.toString())) {
            return "黑名单日期不可售";
        }
        boolean sameDayOnly = "sameDay".equals(product.productType())
                || "当日票".equals(product.badgeText())
                || ("combo".equals(product.productType()) && context.hasComboSameDay());
        boolean advanceOnly = "doubleDay".equals(product.productType())
                || "night".equals(product.productType())
                || ("combo".equals(product.productType()) && context.hasComboDoubleDay())
                || ("package".equalsIgnoreCase(product.productType()) && !context.hasPackageSameDay());
        if (sameDayOnly) {
            if (!cursor.isEqual(today)) {
                return "仅限当天购买";
            }
        } else if (advanceOnly && cursor.isEqual(today)) {
            return "需提前一天购买";
        }
        if (cursor.isEqual(today) && !isTimeInDailySaleWindow(nowTime, product.dailySaleStartTime(), product.dailySaleEndTime())) {
            return "已过当日售卖时间";
        }
        if ("package".equalsIgnoreCase(product.productType())) {
            if (saleEndDate != null && today.isAfter(saleEndDate)) {
                return "套餐售卖已结束";
            }
            if (context.packageSoldOut()) {
                return "套餐子项已售罄";
            }
        }
        return "";
    }

    private boolean isTimeInDailySaleWindow(LocalTime now, String startValue, String endValue) {
        LocalTime start = parseDailySaleClockTime(startValue, DEFAULT_DAILY_SALE_START_TIME);
        LocalTime end = parseDailySaleClockTime(endValue, DEFAULT_DAILY_SALE_END_TIME);
        if (start.equals(end)) {
            return true;
        }
        if (start.isBefore(end)) {
            return !now.isBefore(start) && now.isBefore(end);
        }
        return !now.isBefore(start) || now.isBefore(end);
    }

    private LocalTime parseDailySaleClockTime(String value, String defaultValue) {
        String text = value == null || value.isBlank() ? defaultValue : value.trim();
        String normalized = text.length() >= 5 ? text.substring(0, 5) : defaultValue;
        try {
            return LocalTime.parse(normalized, DAILY_SALE_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            return LocalTime.parse(defaultValue, DAILY_SALE_TIME_FORMATTER);
        }
    }

    private LocalDate resolveCheckoutDateBound(String value, LocalDate defaultValue, String field) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        return parseCheckoutDate(value, field);
    }

    private LocalDate parseCheckoutDate(String value, String field) {
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", field + " 格式不正确");
        }
    }

    private record CheckoutDateRequestItem(
            String productCode,
            String skuId,
            int quantity
    ) {
    }

    private record CheckoutProductContext(
            TicketProductRow row,
            Map<String, String> skuIdByAlias,
            Set<String> blackoutDates,
            boolean visibleInMiniProgram,
            LocalDateTime saleStartAt,
            LocalDateTime saleEndAt,
            boolean hasComboSameDay,
            boolean hasComboDoubleDay,
            boolean hasPackageSameDay,
            boolean packageSoldOut
    ) {
    }

    private TicketProductRow resolveProduct(String identity) {
        TicketProductRow row = ticketAdminMapper.findProductRowByIdentity(requireText(identity, "productId"));
        if (row == null) {
            throw new BizException("ADMIN_TICKET_PRODUCT_NOT_FOUND", "票务商品不存在");
        }
        return row;
    }

    private boolean visibleInMiniProgram(TicketProductRow product) {
        List<String> channels = readList(product.channels(), STRING_LIST_TYPE, List.of(MINI_PROGRAM_CHANNEL));
        return channels.contains(MINI_PROGRAM_CHANNEL);
    }

    private TicketInstanceRow resolveTicketInstance(String ticketNo) {
        TicketInstanceRow row = ticketAdminMapper.findTicketInstanceByNo(requireText(ticketNo, "ticketNo"));
        if (row == null) {
            throw new BizException("ADMIN_TICKET_INSTANCE_NOT_FOUND", "票码实例不存在");
        }
        return row;
    }

    private void insertTicketInstanceOperationLog(
            TicketInstanceRow row,
            String operationType,
            String operator,
            String operatorType,
            String verifyPoint,
            String beforeStatus,
            String afterStatus,
            String reason,
            String remark,
            Map<String, ?> requestSnapshot,
            OffsetDateTime now
    ) {
        String logId = "TICKET_OP_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Map<String, Object> responseSnapshot = Map.of(
                "ticketNo", row.ticketNo(),
                "status", afterStatus,
                "operationType", operationType
        );
        ticketAdminMapper.insertTicketInstanceOperationLog(
                logId,
                row.ticketNo(),
                row.orderNo(),
                operationType,
                operatorType,
                operator,
                verifyPoint,
                beforeStatus,
                afterStatus,
                reason,
                remark,
                writeJson(requestSnapshot, Map.of()),
                writeJson(responseSnapshot, Map.of()),
                now
        );
    }

    private TicketProductView.SkuRule findSku(TicketProductRow product, String skuId) {
        return readList(product.skuRules(), SKU_LIST_TYPE, defaultSkuRules(product.productCode(), product.minPrice()))
                .stream()
                .filter(sku -> sku.id().equals(skuId))
                .findFirst()
                .orElseThrow(() -> new BizException("ADMIN_TICKET_SKU_NOT_FOUND", "票种不存在"));
    }

    private String normalizeFulfillmentType(String requested, String productType, String categorySection) {
        String normalized = trimToNull(requested);
        if (normalized != null) {
            return normalized;
        }
        if ("annualPass".equals(productType)) {
            return "ANNUAL_CARD_ASSET";
        }
        if (isLocalVoucherProduct(productType, categorySection)) {
            return "LOCAL_FAST_PASS_VOUCHER";
        }
        return "TICKET_VOUCHER";
    }

    private boolean defaultRealNameRequired(String productType, String categorySection, String fulfillmentType) {
        return !"LOCAL_FAST_PASS_VOUCHER".equals(fulfillmentType) && !isLocalVoucherProduct(productType, categorySection);
    }

    private List<String> defaultRequiredFields(String productType, String categorySection, String fulfillmentType) {
        if ("ANNUAL_CARD_ASSET".equals(fulfillmentType) || "annualPass".equals(productType)) {
            return List.of("holderName", "holderIdCard", "holderPhone");
        }
        if ("LOCAL_FAST_PASS_VOUCHER".equals(fulfillmentType) || isLocalVoucherProduct(productType, categorySection)) {
            return List.of();
        }
        return List.of("travelerName", "travelerIdCard", "travelerPhone");
    }

    private String defaultTravelerSlotMode(String productType, String categorySection, String fulfillmentType) {
        if ("ANNUAL_CARD_ASSET".equals(fulfillmentType) || "annualPass".equals(productType)) {
            return "annualAdultHolder";
        }
        if ("LOCAL_FAST_PASS_VOUCHER".equals(fulfillmentType) || isLocalVoucherProduct(productType, categorySection)) {
            return "noRealName";
        }
        return "singleTraveler";
    }

    private List<String> defaultVerificationMethods(String productType, String categorySection, String fulfillmentType) {
        if ("ANNUAL_CARD_ASSET".equals(fulfillmentType) || "annualPass".equals(productType)) {
            return List.of("ID_CARD", "PHYSICAL_CARD");
        }
        if ("LOCAL_FAST_PASS_VOUCHER".equals(fulfillmentType) || isLocalVoucherProduct(productType, categorySection)) {
            return List.of("QR_CODE");
        }
        return List.of("ID_CARD", "QR_CODE");
    }

    private List<String> defaultEntryMethods(String productType, String categorySection, String fulfillmentType) {
        return defaultVerificationMethods(productType, categorySection, fulfillmentType);
    }

    private Map<String, Object> defaultCardRule(
            Map<String, Object> requested,
            String productType,
            String fulfillmentType,
            List<String> entryMethods
    ) {
        Map<String, Object> rule = new LinkedHashMap<>();
        if (requested != null) {
            rule.putAll(requested);
        }
        if ("ANNUAL_CARD_ASSET".equals(fulfillmentType) || "annualPass".equals(productType)) {
            rule.putIfAbsent("activationRequired", true);
            rule.putIfAbsent("activationMode", "OFFLINE_FACE_ACTIVATION");
            rule.putIfAbsent("validityStartMode", "ACTIVATED_AT");
            rule.putIfAbsent("validMonths", 12);
            rule.putIfAbsent("entryMethods", entryMethods);
            rule.putIfAbsent("physicalCardSupported", true);
            rule.putIfAbsent("faceActivationRequired", true);
        }
        return rule;
    }

    private boolean requiresZhiyoubaoGoodsCode(String productType, String categorySection, String fulfillmentType) {
        // 年卡下单也要推送智游宝出票；快速通和见面会走本地票码，豁免智游宝编码。
        return ("TICKET_VOUCHER".equals(fulfillmentType) || "ANNUAL_CARD_ASSET".equals(fulfillmentType))
                && !isLocalVoucherProduct(productType, categorySection);
    }

    private boolean isLocalVoucherProduct(String productType, String categorySection) {
        return "fastPass".equals(productType)
                || "fastPass".equals(categorySection)
                || "mascot".equals(productType)
                || "mascot".equals(categorySection)
                || "theater".equals(productType)
                || "theater".equals(categorySection);
    }

    private List<TicketProductView.SkuRule> normalizeSkuRules(
            String productCode,
            List<TicketProductView.SkuRule> skuRules,
            String productType,
            String categorySection,
            String fulfillmentType
    ) {
        if (skuRules == null || skuRules.isEmpty()) {
            return defaultSkuRules(productCode, 0L);
        }
        List<String> defaultRequiredFields = defaultRequiredFields(productType, categorySection, fulfillmentType);
        String defaultTravelerSlotMode = defaultTravelerSlotMode(productType, categorySection, fulfillmentType);
        List<TicketProductView.SkuRule> normalized = new ArrayList<>();
        Set<String> skuIds = new HashSet<>();
        Set<String> variantCodes = new HashSet<>();
        int index = 1;
        for (TicketProductView.SkuRule rule : skuRules) {
            String id = firstText(rule.id(), productCode + "_sku_" + index);
            if (!skuIds.add(id)) {
                throw new BizException("ADMIN_TICKET_SKU_ID_DUPLICATE", "skuRules.id 不能重复");
            }
            String requestedVariantCode = trimToNull(rule.variantCode());
            String variantCode = requestedVariantCode == null ? id : requestedVariantCode;
            if (variantCodes.contains(variantCode)) {
                if (requestedVariantCode != null) {
                    throw new BizException("ADMIN_TICKET_SKU_VARIANT_DUPLICATE", "skuRules.variantCode 不能重复");
                }
                variantCode = generateVariantCode(productCode, index, variantCodes);
            }
            variantCodes.add(variantCode);
            Integer packagePersonCount = normalizePackagePersonCount(productType, rule.packagePersonCount());
            String packageComposition = normalizePackageComposition(productType, rule.packageComposition());
            String dayMode = normalizeComboDayMode(productType, rule.dayMode());
            normalized.add(new TicketProductView.SkuRule(
                    id,
                    productCode,
                    variantCode,
                    requireText(rule.name(), "skuRules.name"),
                    defaultText(rule.audience(), "普通游客"),
                    rule.basePrice(),
                    rule.marketPrice(),
                    Math.max(rule.minQuantity(), 1),
                    Math.max(rule.maxQuantity(), Math.max(rule.minQuantity(), 1)),
                    defaultText(rule.travelerSlotMode(), defaultTravelerSlotMode),
                    defaultList(rule.travelerRoles(), List.of("adult")),
                    defaultList(rule.requiredFields(), defaultRequiredFields),
                    rule.mobileRequired(),
                    rule.certificateRequired(),
                    defaultText(rule.qualificationRule(), "按票务规则购买"),
                    defaultText(rule.verificationMethod(), "idCard"),
                    trimToNull(rule.zhiyoubaoGoodsCode()),
                    rule.offlineIdentityRequired(),
                    defaultText(rule.refundRule(), "按乐园票务退改规则处理"),
                    packagePersonCount,
                    packageComposition,
                    dayMode
            ));
            index++;
        }
        return normalized;
    }

    private Integer normalizePackagePersonCount(String productType, Integer packagePersonCount) {
        // combo 不再强制 packagePersonCount；有值时仅保留正整数。
        if (packagePersonCount == null || packagePersonCount <= 0) {
            return null;
        }
        return packagePersonCount;
    }

    private String normalizePackageComposition(String productType, String packageComposition) {
        // combo 不再强制 packageComposition。
        return trimToNull(packageComposition);
    }

    private String normalizeComboDayMode(String productType, String dayMode) {
        String normalized = trimToNull(dayMode);
        if (normalized == null) {
            return null;
        }
        // 有值时仍限制枚举；combo 不再强制必填。
        if (!Set.of("sameDay", "doubleDay").contains(normalized)) {
            throw new BizException(
                    "ADMIN_TICKET_COMBO_DAY_MODE_INVALID",
                    "套票 dayMode 仅支持 sameDay 或 doubleDay"
            );
        }
        return normalized;
    }

    private void validateProductReadyForPublish(TicketProductRow product, String publishStatus) {
        if (!Set.of("pendingReview", "published").contains(publishStatus)) {
            return;
        }
        if (!StringUtils.hasText(product.classifyName())) {
            throw new BizException("ADMIN_TICKET_CLASSIFY_NAME_MISSING", "票务商品发布前必须配置分类名称 classifyName");
        }
        if (!requiresZhiyoubaoGoodsCode(product.productType(), product.categorySection(), product.fulfillmentType())) {
            return;
        }
        List<String> missingSkuNames = readList(product.skuRules(), SKU_LIST_TYPE, defaultSkuRules(product.productCode(), product.minPrice()))
                .stream()
                .filter(sku -> !StringUtils.hasText(sku.zhiyoubaoGoodsCode()))
                .map(sku -> firstText(sku.name(), sku.id()))
                .toList();
        if (!missingSkuNames.isEmpty()) {
            throw new BizException(
                    "ADMIN_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING",
                    "票务商品发布前必须配置智游宝商品编码：" + String.join("、", missingSkuNames)
            );
        }
    }

    private TicketProductRow resolveAuditProduct(String auditId) {
        String normalizedAuditId = requireText(auditId, "auditId");
        String identity = normalizedAuditId.endsWith(AUDIT_ID_SUFFIX)
                ? normalizedAuditId.substring(0, normalizedAuditId.length() - AUDIT_ID_SUFFIX.length())
                : normalizedAuditId;
        TicketProductRow direct = ticketAdminMapper.findProductRowByIdentity(identity);
        if (direct != null) {
            return direct;
        }
        List<TicketProductRow> rows = ticketAdminMapper.findProductRows(null, null, null, null, null, null, null, 1000, 0);
        for (TicketProductRow row : rows) {
            List<TicketProductView.AuditRecord> audits = readList(row.auditRecords(), AUDIT_LIST_TYPE, List.of());
            if (audits.stream().anyMatch(audit -> normalizedAuditId.equals(audit.id()))) {
                return row;
            }
        }
        throw new BizException("ADMIN_TICKET_AUDIT_NOT_FOUND", "票务审核记录不存在");
    }

    private void ensurePendingAudit(TicketProductRow product) {
        if (!"pendingReview".equals(product.publishStatus())) {
            throw new BizException("ADMIN_TICKET_AUDIT_STATUS_INVALID", "只有待审核票务商品可以执行审核动作");
        }
    }

    private String appendAuditRecord(TicketProductRow product, String action, String operator, String remark, OffsetDateTime now) {
        List<TicketProductView.AuditRecord> audits = new ArrayList<>(readList(product.auditRecords(), AUDIT_LIST_TYPE, List.of()));
        audits.add(new TicketProductView.AuditRecord(
                "TICKET_AUDIT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                action,
                operator,
                formatTime(now),
                defaultText(remark, action)
        ));
        return writeJson(audits, List.of());
    }

    private String statusAuditAction(String publishStatus) {
        return switch (publishStatus) {
            case "pendingReview" -> "提交审核";
            case "published" -> "审核通过";
            case "draft" -> "退回修改";
            case "offline" -> "下线商品";
            case "archived" -> "归档商品";
            default -> "变更状态";
        };
    }

    private String auditStatus(String publishStatus, TicketProductView.AuditRecord rejected) {
        return switch (publishStatus) {
            case "pendingReview" -> "pending";
            case "published" -> "approved";
            case "offline" -> "offline";
            case "archived" -> "archived";
            case "draft" -> rejected == null ? "draft" : "rejected";
            default -> publishStatus;
        };
    }

    private boolean matchesAuditStatus(String current, String expected) {
        String normalizedExpected = trimToNull(expected);
        return !StringUtils.hasText(normalizedExpected) || normalizedExpected.equals(current);
    }

    private TicketProductView.AuditRecord latestReviewAudit(List<TicketProductView.AuditRecord> audits) {
        TicketProductView.AuditRecord approved = latestAudit(audits, "审核通过");
        return approved == null ? latestAudit(audits, "退回修改") : approved;
    }

    private TicketProductView.AuditRecord latestAudit(List<TicketProductView.AuditRecord> audits, String action) {
        if (audits == null || audits.isEmpty()) {
            return null;
        }
        for (int index = audits.size() - 1; index >= 0; index--) {
            TicketProductView.AuditRecord audit = audits.get(index);
            if (audit != null && action.equals(audit.action())) {
                return audit;
            }
        }
        return null;
    }

    private String auditId(String productCode) {
        return productCode + AUDIT_ID_SUFFIX;
    }

    private String requestOperator(TicketProductAuditActionRequest request) {
        return normalizeOperator(request == null ? null : request.operator());
    }

    private String requestRemark(TicketProductAuditActionRequest request, String defaultRemark) {
        return defaultText(request == null ? null : request.remark(), defaultRemark);
    }

    private String generateProductCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
            String candidate = "TICKET_" + LocalDateTime.now(DEFAULT_ZONE).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + "_" + suffix;
            if (ticketAdminMapper.findProductRowByIdentity(candidate) == null) {
                return candidate;
            }
        }
        throw new BizException("ADMIN_TICKET_PRODUCT_CODE_GENERATE_FAILED", "生成票务商品编码失败");
    }

    private String generateVariantCode(String productCode, int index, Set<String> usedVariantCodes) {
        String base = productCode + "_sku_" + index;
        if (!usedVariantCodes.contains(base)) {
            return base;
        }
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = base + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
            if (!usedVariantCodes.contains(candidate)) {
                return candidate;
            }
        }
        throw new BizException("ADMIN_TICKET_SKU_VARIANT_GENERATE_FAILED", "生成票种编码失败");
    }

    private List<TicketProductView.SkuRule> defaultSkuRules(String productCode, long price) {
        String skuId = productCode + "_standard";
        return List.of(new TicketProductView.SkuRule(
                skuId,
                productCode,
                skuId,
                "标准票",
                "普通游客",
                price,
                price,
                1,
                4,
                "singleTraveler",
                List.of("adult"),
                List.of("travelerName", "travelerPhone", "travelerIdCard"),
                true,
                true,
                "按票务规则购买",
                "idCard",
                null,
                true,
                "按乐园票务退改规则处理",
                null,
                null,
                null
        ));
    }

    private InventoryIdentity parseInventoryIdentity(String value) {
        String[] parts = requireText(value, "inventoryId").split("~", -1);
        if (parts.length != 4) {
            throw new BizException("ADMIN_TICKET_INVENTORY_ID_INVALID", "库存日历 ID 不合法");
        }
        LocalDate date = parseDate(parts[2]);
        if (date == null) {
            throw new BizException("ADMIN_TICKET_INVENTORY_ID_INVALID", "库存日历日期不合法");
        }
        return new InventoryIdentity(parts[0], parts[1], date, "default".equals(parts[3]) ? null : parts[3]);
    }

    private String buildInventoryNo(String productCode, String skuId, LocalDate date, String timeSlot) {
        return productCode + "~" + skuId + "~" + date + "~" + (StringUtils.hasText(timeSlot) ? timeSlot.trim() : "default");
    }

    private String writeJson(Object value, Object defaultValue) {
        try {
            return objectMapper.writeValueAsString(value == null ? defaultValue : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_TICKET_JSON_INVALID", "票务配置 JSON 字段不合法");
        }
    }

    private <T> List<T> readList(String value, TypeReference<List<T>> type, List<T> defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            List<T> list = objectMapper.readValue(value, type);
            return list == null ? defaultValue : list;
        } catch (Exception exception) {
            log.warn("解析票务 JSON 字段失败 message={}", exception.getMessage());
            return defaultValue;
        }
    }

    private Map<String, Object> readMap(String value, Map<String, Object> defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            Map<String, Object> map = objectMapper.readValue(value, OBJECT_MAP_TYPE);
            return map == null ? defaultValue : map;
        } catch (Exception exception) {
            log.warn("解析票务 JSON 对象字段失败 message={}", exception.getMessage());
            return defaultValue;
        }
    }

    private String normalizeProductType(String value) {
        String normalized = defaultText(value, "singleDay");
        if (!PRODUCT_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_TICKET_PRODUCT_TYPE_INVALID", "productType 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalProductType(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeProductType(value);
    }

    private String normalizePublishStatus(String value) {
        String normalized = defaultText(value, "draft");
        if (!PUBLISH_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_TICKET_PUBLISH_STATUS_INVALID", "publishStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalPublishStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizePublishStatus(value);
    }

    private List<String> normalizeOptionalPublishStatuses(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        List<String> normalized = values.stream()
                .filter(StringUtils::hasText)
                .map(this::normalizePublishStatus)
                .distinct()
                .toList();
        return normalized.isEmpty() ? null : normalized;
    }

    private String normalizeSaleStatus(String value) {
        String normalized = defaultText(value, "closed");
        if (!SALE_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_TICKET_SALE_STATUS_INVALID", "saleStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalSaleStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeSaleStatus(value);
    }

    private String normalizeOptionalTicketInstanceStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!TICKET_INSTANCE_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_TICKET_INSTANCE_STATUS_INVALID", "票码实例状态不合法");
        }
        return normalized;
    }

    private String normalizeVerificationStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim().toLowerCase();
        return switch (normalized) {
            case "success", "succeeded" -> "success";
            case "failed", "fail" -> "failed";
            case "processing", "pending" -> "processing";
            default -> normalized;
        };
    }

    private String normalizeAnnualCardStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        return switch (normalized) {
            case "PENDING", "PENDING_ACTIVATION" -> "PENDING_ACTIVATION";
            case "ACTIVE", "EXPIRED", "VOID", "REFUNDED" -> normalized;
            default -> throw new BizException("ADMIN_TICKET_ANNUAL_CARD_STATUS_INVALID", "年卡状态不合法");
        };
    }

    static String effectiveVerificationStatus(TicketVerificationRow row) {
        if (isVerificationState(row.fulfillmentStatus(), "REFUNDED")
                || isVerificationState(row.orderStatus(), "REFUNDED")
                || isVerificationState(row.orderRefundStatus(), "REFUNDED")
                || isVerificationState(row.ticketStatus(), "refunded")
                || isVerificationState(row.ticketRefundStatus(), "refunded")
                || isVerificationState(row.ticketRefundStatus(), "success")
                || isVerificationState(row.ticketRefundStatus(), "succeeded")) {
            return "REFUNDED";
        }
        if (isVerificationState(row.ticketStatus(), "voided")) {
            return "VOIDED";
        }
        if (isVerificationState(row.ticketStatus(), "expired")) {
            return "EXPIRED";
        }
        return toFrontendVerificationStatus(row.operationStatus());
    }

    private static boolean isVerificationState(String actual, String expected) {
        return StringUtils.hasText(actual) && expected.equalsIgnoreCase(actual.trim());
    }

    private static String toFrontendVerificationStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return "SUCCESS";
        }
        return switch (value.trim().toLowerCase()) {
            case "failed", "fail" -> "FAILED";
            case "processing", "pending" -> "PROCESSING";
            default -> "SUCCESS";
        };
    }

    private Map<String, Object> mutable(Map<String, Object> request) {
        return request == null ? Map.of() : request;
    }

    private Map<String, Object> annualCardStatusCounts(String memberNo, String externalUserId) {
        Map<String, Object> counts = new LinkedHashMap<>();
        for (String status : List.of("PENDING_ACTIVATION", "ACTIVE", "EXPIRED", "VOID", "REFUNDED")) {
            counts.put(status, ticketAdminMapper.countAnnualCards(
                    null,
                    null,
                    null,
                    null,
                    trimToNull(memberNo),
                    trimToNull(externalUserId),
                    null,
                    status,
                    null,
                    null,
                    null,
                    null,
                    null
            ));
        }
        return counts;
    }

    /**
     * 按年卡规则计算有效期截止时刻：有效期按自然日计，截止日为起始日加有效天数/月数/年后的前一天，
     * 返回该截止日的 23:59:59（如 2026-07-20 激活、默认一年，则有效期至 2027-07-19 23:59:59）。
     */
    private OffsetDateTime annualCardValidTo(OffsetDateTime validFrom, Map<String, Object> cardRule) {
        int validDays = intValue(cardRule.get("validDays"));
        if (validDays > 0) {
            return endOfDay(validFrom.plusDays(validDays - 1L));
        }
        int validMonths = intValue(cardRule.get("validMonths"));
        if (validMonths > 0) {
            return endOfDay(validFrom.plusMonths(validMonths).minusDays(1));
        }
        return endOfDay(validFrom.plusYears(1).minusDays(1));
    }

    private OffsetDateTime endOfDay(OffsetDateTime dateTime) {
        return dateTime.withHour(23).withMinute(59).withSecond(59).withNano(0);
    }

    private Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> source) {
            Map<String, Object> map = new LinkedHashMap<>();
            source.forEach((key, item) -> map.put(String.valueOf(key), item));
            return map;
        }
        return Map.of();
    }

    private int intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private String text(Object value) {
        return value == null || !StringUtils.hasText(String.valueOf(value)) ? null : String.valueOf(value).trim();
    }

    private OffsetDateTime parseApiTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
            } catch (DateTimeParseException exception) {
                try {
                    return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                            .atZone(DEFAULT_ZONE)
                            .toOffsetDateTime();
                } catch (DateTimeParseException nested) {
                    throw new BizException("ADMIN_TICKET_TIME_INVALID", "时间格式必须为 YYYY-MM-DD HH:mm 或 ISO-8601");
                }
            }
        }
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new BizException("ADMIN_TICKET_DATE_INVALID", "日期格式必须为 YYYY-MM-DD");
        }
    }

    private LocalDate parseDateOrDefault(String value, LocalDate defaultValue) {
        LocalDate parsed = parseDate(value);
        return parsed == null ? defaultValue : parsed;
    }

    private String normalizeDailySaleTime(String value, String defaultValue) {
        String normalized = defaultText(value, defaultValue);
        if (!CLOCK_TIME_PATTERN.matcher(normalized).matches()) {
            throw new BizException("ADMIN_TICKET_DAILY_SALE_TIME_INVALID", "每日售卖时间格式必须为 HH:mm");
        }
        return normalized;
    }

    private void validateDailySaleWindow(String startTime, String endTime) {
        if (startTime.compareTo(endTime) >= 0) {
            throw new BizException("ADMIN_TICKET_DAILY_SALE_TIME_INVALID", "每日售卖开始时间必须早于截止时间");
        }
    }

    private LocalDate resolveCalendarBatchStartDate(TicketCalendarBatchRequest request) {
        String startDate = request == null ? null : firstText(request.startDate(), request.visitDate());
        LocalDate start = parseDate(startDate);
        if (start == null) {
            throw new BizException("ADMIN_TICKET_INVENTORY_DATE_INVALID", "startDate 不能为空");
        }
        return start;
    }

    private LocalDate resolveCalendarBatchEndDate(TicketCalendarBatchRequest request, LocalDate startDate) {
        String endDate = request == null ? null : firstText(request.endDate(), request.visitDate(), request.startDate());
        LocalDate end = parseDate(endDate);
        if (end == null) {
            throw new BizException("ADMIN_TICKET_INVENTORY_DATE_INVALID", "endDate 不能为空");
        }
        return end;
    }

    private void validateCalendarBatchDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new BizException("ADMIN_TICKET_INVENTORY_DATE_INVALID", "endDate 不能早于 startDate");
        }
        if (endDate.isAfter(startDate.plusDays(MAX_CALENDAR_BATCH_RANGE_DAYS - 1L))) {
            throw new BizException(
                    "ADMIN_TICKET_INVENTORY_DATE_INVALID",
                    "日期范围不能超过 " + MAX_CALENDAR_BATCH_RANGE_DAYS + " 天"
            );
        }
    }

    private String formatTime(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(API_TIME_FORMATTER);
    }

    private String formatDate(LocalDate value) {
        return value == null ? null : value.toString();
    }

    private String normalizeOperator(String value) {
        return StringUtils.hasText(value) ? value.trim() : "system";
    }

    private String deviceOperatorName(String deviceNo) {
        return "设备-" + requireText(deviceNo, "deviceNo");
    }

    private String resolveOperatorName(VerifyCouponRequest request, String deviceNo) {
        if (StringUtils.hasText(request.operatorName())) {
            return request.operatorName().trim();
        }
        return deviceOperatorName(deviceNo);
    }


    /**
     * 管理端旧版表单尚未提交 classifyName 时：更新保留原值，新建按分区种子；
     * 发布前仍由 publish 校验强制非空。
     */
    private String resolveClassifyName(String requested, String existingClassifyName, String productType, String categorySection) {
        if (StringUtils.hasText(requested)) {
            return requested.trim();
        }
        if (StringUtils.hasText(existingClassifyName)) {
            return existingClassifyName.trim();
        }
        String section = categorySection == null ? "" : categorySection.trim();
        String type = productType == null ? "" : productType.trim();
        if ("combo".equalsIgnoreCase(type) || "combo".equalsIgnoreCase(section)) {
            return "套票";
        }
        if ("annualPass".equalsIgnoreCase(type)
                || "annualPass".equalsIgnoreCase(section)
                || "annualCard".equalsIgnoreCase(section)) {
            return "年卡";
        }
        if ("fastPass".equalsIgnoreCase(type) || "fastPass".equalsIgnoreCase(section)) {
            return "快速通";
        }
        if ("mascot".equalsIgnoreCase(type) || "mascot".equalsIgnoreCase(section)) {
            return "见面会";
        }
        if ("package".equalsIgnoreCase(type) || "package".equalsIgnoreCase(section)) {
            return "套餐";
        }
        return "标准门票";
    }

    private String requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_TICKET_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private List<String> normalizeCalendarBatchProductCodes(List<String> productCodes) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String productCode : productCodes) {
            String candidate = trimToNull(productCode);
            if (candidate != null) {
                normalized.add(candidate);
            }
        }
        if (normalized.isEmpty()) {
            throw new BizException("ADMIN_TICKET_CALENDAR_BATCH_PRODUCT_REQUIRED", "批量日历至少需要一个商品");
        }
        if (normalized.size() > MAX_CALENDAR_BATCH_PRODUCTS) {
            throw new BizException(
                    "ADMIN_TICKET_CALENDAR_BATCH_PRODUCT_LIMIT_EXCEEDED",
                    "单次最多查询 " + MAX_CALENDAR_BATCH_PRODUCTS + " 个商品"
            );
        }
        return List.copyOf(normalized);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private long value(Long value) {
        return value == null ? 0L : value;
    }

    private String nextCalendarBatchTraceId() {
        return "ticket-calendar-batch-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private <T> List<T> defaultList(List<T> value, List<T> defaultValue) {
        return value == null || value.isEmpty() ? defaultValue : value;
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private record PageWindow(int limit, int offset) {
    }

    private String displayFamilyPackageTitle(String productCode, String title) {
        if ("HKP-PKG-FAMILY-1088".equalsIgnoreCase(productCode == null ? "" : productCode.trim())) {
            return "家庭套餐";
        }
        String current = title == null ? "" : title.trim();
        if (current.contains("家庭套餐") && current.contains("1088")) {
            return "家庭套餐";
        }
        return title;
    }

    private String displayFamilyPackageSubtitle(String productCode, String subtitle) {
        if ("HKP-PKG-FAMILY-1088".equalsIgnoreCase(productCode == null ? "" : productCode.trim())) {
            return null;
        }
        return subtitle;
    }

    List<TicketProductView.SkuRule> displayFamilyPackageSkuRules(
            String productCode,
            String title,
            List<TicketProductView.SkuRule> skuRules
    ) {
        String displayTitle = displayFamilyPackageTitle(productCode, title);
        if (skuRules == null || skuRules.isEmpty() || !StringUtils.hasText(displayTitle)) {
            return skuRules;
        }
        List<TicketProductView.SkuRule> rewritten = new ArrayList<>(skuRules.size());
        for (TicketProductView.SkuRule sku : skuRules) {
            String skuName = sku == null ? null : trimToNull(sku.name());
            if (sku != null && displayTitle.equals(skuName)) {
                rewritten.add(sku.withName("标准票"));
            } else {
                rewritten.add(sku);
            }
        }
        return rewritten;
    }

    private VerificationTransition transitionByUsage(int usedTimes, int totalUseTimes) {
        if (totalUseTimes > 0 && usedTimes >= totalUseTimes) {
            return new VerificationTransition("USED", "USED", "FULFILLED");
        }
        if (usedTimes > 0) {
            return new VerificationTransition("PART_USED", "PART_USED", "PART_USED");
        }
        return new VerificationTransition("WAIT_USE", "WAIT_USE", "WAIT_USE");
    }

    private record VerificationTransition(String ticketStatus, String orderStatus, String fulfillmentStatus) {
    }

    private record InventoryIdentity(String productCode, String skuId, LocalDate date, String timeSlot) {
    }
}
