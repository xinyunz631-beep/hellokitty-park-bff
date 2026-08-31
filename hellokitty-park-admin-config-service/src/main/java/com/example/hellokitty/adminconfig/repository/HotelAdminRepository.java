package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.hotel.HotelBookingRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelBookingRuleView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryAuditLogView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryBatchUpdateResult;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryDayUpdateRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryDayView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventorySaleabilityCheckRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventorySaleabilityCheckView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventorySaleabilityNightView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelProfileUpsertRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelProfileView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelRoomUpsertRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelRoomView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelSharedRecords;
import com.example.hellokitty.adminconfig.dto.hotel.HotelStatusUpdateRequest;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelInventoryAuditLogRow;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelBookingRuleRow;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelInventoryRow;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelProfileRow;
import com.example.hellokitty.adminconfig.mapper.HotelAdminMapper.HotelRoomRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台酒店资料、房型、房态和入住规则仓库。
 */
@Repository
public class HotelAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(HotelAdminRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final Set<String> SALE_STATUSES = Set.of("onSale", "offSale", "soldOut", "notStarted", "restricted");

    private static final Set<String> ROOM_KINDS = Set.of("room", "package");

    private static final Set<String> INVENTORY_TYPES = Set.of("physical", "virtual", "pseudo");

    private static final Set<String> RATE_PLAN_TYPES = Set.of("standard", "package", "member", "promotion");

    private static final Set<String> PRICING_MODES = Set.of("perRoomNight", "perPerson", "package");

    private static final Set<String> CANCEL_POLICY_TYPES = Set.of("freeBeforeDeadline", "nonRefundable", "tiered");

    private static final Set<String> BATCH_PRICE_MODES = Set.of("keep", "set", "increase", "decrease");

    private static final Set<String> BATCH_MARKET_PRICE_MODES = Set.of("keep", "set", "clear");

    private static final Set<String> BATCH_STOCK_MODES = Set.of("keep", "set", "increase", "decrease");

    private static final Map<String, String> SALE_STATUS_LABELS = Map.of(
            "onSale", "在售",
            "offSale", "下架",
            "soldOut", "满房",
            "notStarted", "未开始",
            "restricted", "受限"
    );

    private static final TypeReference<List<HotelSharedRecords.ImageAsset>> IMAGE_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<HotelSharedRecords.RatePlan>> RATE_PLAN_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<HotelSharedRecords.AuditRecord>> AUDIT_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final HotelAdminMapper hotelAdminMapper;

    private final ObjectMapper objectMapper;

    public HotelAdminRepository(HotelAdminMapper hotelAdminMapper, ObjectMapper objectMapper) {
        this.hotelAdminMapper = hotelAdminMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<HotelProfileView> findProfiles(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = hotelAdminMapper.countProfiles(trimToNull(keyword), normalizedPublishStatus);
        List<HotelProfileView> list = hotelAdminMapper.findProfileRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProfileView)
                .toList();
        return new PageResult<>(total, list);
    }

    public HotelProfileView findProfile(String identity) {
        return toProfileView(resolveProfile(identity));
    }

    public HotelProfileView upsertProfile(HotelProfileUpsertRequest request) {
        String hotelId = requireText(request.hotelId(), "hotelId");
        String operator = normalizeOperator(request.operator());
        int affected = hotelAdminMapper.upsertProfile(
                hotelId,
                requireText(request.hotelName(), "hotelName"),
                defaultText(request.label(), request.hotelName()),
                requireText(request.heroTitle(), "heroTitle"),
                trimToNull(request.heroSubtitle()),
                requireText(request.address(), "address"),
                defaultText(request.areaText(), "园区酒店"),
                request.latitude(),
                request.longitude(),
                trimToNull(request.locationName()),
                trimToNull(request.locationAddress()),
                requireText(request.introText(), "introText"),
                trimToNull(request.introRichText()),
                defaultText(request.phoneNumber(), "400-668-2026"),
                writeJson(request.galleryImages(), List.of()),
                defaultText(request.checkInTimeText(), "15:00 后"),
                defaultText(request.checkOutTimeText(), "次日 12:00 前"),
                positiveOrDefault(request.bookingWindowDays(), 90),
                positiveOrDefault(request.maxNights(), 7),
                positiveOrDefault(request.maxRooms(), 3),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                operator,
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存酒店资料失败");
        }
        return findProfile(hotelId);
    }

    public HotelProfileView updateProfileStatus(String identity, HotelStatusUpdateRequest request) {
        HotelProfileRow row = resolveProfile(identity);
        int affected = hotelAdminMapper.updateProfileStatus(
                row.hotelId(),
                normalizePublishStatus(request.publishStatus()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_HOTEL_PROFILE_NOT_FOUND", "酒店资料不存在");
        }
        return findProfile(row.hotelId());
    }

    public PageResult<HotelRoomView> findRooms(String keyword, String publishStatus, String saleStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        String normalizedSaleStatus = normalizeOptionalSaleStatus(saleStatus);
        long total = hotelAdminMapper.countRooms(trimToNull(keyword), normalizedPublishStatus, normalizedSaleStatus);
        List<HotelRoomView> list = hotelAdminMapper.findRoomRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        normalizedSaleStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toRoomView)
                .toList();
        return new PageResult<>(total, list);
    }

    public HotelRoomView findRoom(String identity) {
        return toRoomView(resolveRoom(identity));
    }

    public HotelRoomView upsertRoom(HotelRoomUpsertRequest request) {
        String roomTypeId = requireText(request.roomTypeId(), "roomTypeId");
        HotelRoomRow existing = hotelAdminMapper.findRoomRowByIdentity(roomTypeId);
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        List<HotelSharedRecords.AuditRecord> audits = existing == null
                ? new ArrayList<>()
                : new ArrayList<>(readList(existing.auditRecords(), AUDIT_LIST_TYPE, List.of()));
        audits.add(new HotelSharedRecords.AuditRecord(
                "HOTEL_AUDIT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                existing == null ? "新增房型" : "编辑房型",
                operator,
                formatTime(now),
                "管理后台保存酒店房型和价规"
        ));
        String hotelId = firstText(
                request.hotelId(),
                existing == null ? null : existing.hotelId(),
                hotelAdminMapper.findFirstHotelId(),
                "default_hotel"
        );
        List<HotelSharedRecords.RatePlan> ratePlans = normalizeRatePlans(roomTypeId, request.ratePlans());
        int affected = hotelAdminMapper.upsertRoom(
                roomTypeId,
                hotelId,
                normalizeRoomKind(request.kind()),
                normalizeInventoryType(request.inventoryType()),
                requireText(request.titleTemplate(), "titleTemplate"),
                trimToNull(request.subtitleTemplate()),
                trimToNull(request.imageUrl()),
                writeJson(request.galleryImages(), List.of()),
                trimToNull(request.floorText()),
                trimToNull(request.areaText()),
                trimToNull(request.bedText()),
                trimToNull(request.breakfastText()),
                request.baseAdultCount(),
                request.baseChildCount(),
                request.maxAdultCount(),
                request.maxChildCount(),
                defaultText(request.capacityText(), "按房型规则入住"),
                trimToNull(request.includeText()),
                writeJson(request.facilityTags(), List.of()),
                writeJson(request.filterKeys(), List.of()),
                value(request.sortOrder()),
                writeJson(audits, List.of()),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                operator,
                now
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存酒店房型失败");
        }
        replaceRatePlans(roomTypeId, ratePlans, operator, now);
        return findRoom(roomTypeId);
    }

    public HotelRoomView updateRoomStatus(String identity, HotelStatusUpdateRequest request) {
        HotelRoomRow row = resolveRoom(identity);
        int affected = hotelAdminMapper.updateRoomStatus(
                row.roomTypeId(),
                normalizePublishStatus(request.publishStatus()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_HOTEL_ROOM_NOT_FOUND", "酒店房型不存在");
        }
        return findRoom(row.roomTypeId());
    }

    public PageResult<HotelInventoryDayView> findInventoryDays(
            String hotelId,
            String roomTypeId,
            String ratePlanId,
            String startDate,
            String endDate,
            String saleStatus,
            int page,
            int size
    ) {
        LocalDate start = parseDateOrDefault(startDate, LocalDate.now(DEFAULT_ZONE));
        LocalDate end = parseDateOrDefault(endDate, start.plusDays(30));
        if (end.isBefore(start)) {
            throw new BizException("ADMIN_HOTEL_INVENTORY_DATE_INVALID", "endDate 不能早于 startDate");
        }
        if (end.isAfter(start.plusDays(370))) {
            end = start.plusDays(370);
        }
        String normalizedHotelId = trimToNull(hotelId);
        String normalizedRoomTypeId = trimToNull(roomTypeId);
        String normalizedRatePlanId = trimToNull(ratePlanId);
        String normalizedSaleStatus = normalizeOptionalSaleStatus(saleStatus);
        List<HotelInventoryRow> persistedRows = hotelAdminMapper.findInventoryRows(
                normalizedHotelId,
                normalizedRoomTypeId,
                normalizedRatePlanId,
                start,
                end,
                null
        );
        Map<String, HotelInventoryDayView> persisted = new LinkedHashMap<>();
        for (HotelInventoryRow row : persistedRows) {
            persisted.put(row.inventoryNo(), toInventoryView(row));
        }
        List<HotelInventoryDayView> result = new ArrayList<>();
        List<HotelRoomRow> rooms = hotelAdminMapper.findRoomsForInventory(normalizedRoomTypeId, normalizedRatePlanId);
        for (HotelRoomRow room : rooms) {
            if (normalizedHotelId != null && !normalizedHotelId.equals(room.hotelId())) {
                continue;
            }
            List<HotelSharedRecords.RatePlan> ratePlans = readList(
                    room.ratePlans(),
                    RATE_PLAN_LIST_TYPE,
                    defaultRatePlans(room.roomTypeId(), room.titleTemplate())
            );
            for (HotelSharedRecords.RatePlan plan : ratePlans) {
                if (normalizedRatePlanId != null && !normalizedRatePlanId.equals(plan.ratePlanId())) {
                    continue;
                }
                LocalDate cursor = start;
                while (!cursor.isAfter(end)) {
                    String inventoryNo = buildInventoryNo(room.hotelId(), room.roomTypeId(), plan.ratePlanId(), cursor);
                    HotelInventoryDayView view = persisted.getOrDefault(inventoryNo, synthesizeInventoryDay(room, plan, cursor));
                    if (normalizedSaleStatus == null || normalizedSaleStatus.equals(view.saleStatus())) {
                        result.add(view);
                    }
                    cursor = cursor.plusDays(1);
                }
            }
        }
        result.sort(Comparator.comparing(HotelInventoryDayView::date)
                .thenComparing(HotelInventoryDayView::hotelId)
                .thenComparing(HotelInventoryDayView::roomTypeId)
                .thenComparing(HotelInventoryDayView::ratePlanId));
        PageWindow window = pageWindow(page, size);
        int from = Math.min(window.offset(), result.size());
        int to = Math.min(from + window.limit(), result.size());
        return new PageResult<>(result.size(), result.subList(from, to));
    }

    public HotelInventoryDayView updateInventoryDay(String identity, HotelInventoryDayUpdateRequest request) {
        InventoryIdentity inventoryIdentity = parseInventoryIdentity(identity);
        HotelRoomRow room = resolveRoom(inventoryIdentity.roomTypeId());
        HotelSharedRecords.RatePlan plan = findRatePlan(room, inventoryIdentity.ratePlanId());
        HotelInventoryRow existing = hotelAdminMapper.findInventoryRowByNo(identity);
        OffsetDateTime now = OffsetDateTime.now();
        HotelInventoryDayView beforeView = existing == null
                ? synthesizeInventoryDay(room, plan, inventoryIdentity.date())
                : toInventoryView(existing);
        int soldStock = existing == null ? 0 : existing.soldStock();
        int lockedStock = existing == null ? 0 : existing.lockedStock();
        int totalStock = Math.max(defaultInt(request.totalStock(), plan.baseStock()), soldStock + lockedStock);
        int safetyStock = Math.max(value(request.safetyStock()), 0);
        String operator = normalizeOperator(request.operator());
        int affected = hotelAdminMapper.upsertInventoryDay(
                identity,
                room.hotelId(),
                room.roomTypeId(),
                plan.ratePlanId(),
                inventoryIdentity.date(),
                defaultLong(request.price(), plan.basePrice()),
                request.marketPrice() == null ? plan.marketPrice() : request.marketPrice(),
                totalStock,
                soldStock,
                lockedStock,
                safetyStock,
                normalizeSaleStatus(firstText(request.saleStatus(), plan.status())),
                Boolean.TRUE.equals(request.stopSell()),
                Boolean.TRUE.equals(request.closedToArrival()),
                Boolean.TRUE.equals(request.closedToDeparture()),
                request.minLos() == null ? plan.minLos() : request.minLos(),
                request.maxLos() == null ? plan.maxLos() : request.maxLos(),
                trimToNull(request.restrictionReason()),
                operator,
                now
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存酒店房态库存失败");
        }
        HotelInventoryRow row = hotelAdminMapper.findInventoryRowByNo(identity);
        if (row == null) {
            throw new IllegalStateException("保存酒店房态库存后无法读取");
        }
        HotelInventoryDayView afterView = toInventoryView(row);
        appendInventoryAuditLog(
                null,
                identity,
                room,
                plan,
                inventoryIdentity.date(),
                determineInventoryAuditAction(beforeView, afterView),
                formatInventorySnapshot(beforeView),
                formatInventorySnapshot(afterView),
                trimToNull(request.restrictionReason()),
                operator,
                now
        );
        return afterView;
    }

    public HotelInventoryBatchUpdateResult updateInventoryBatch(HotelInventoryBatchUpdateRequest request) {
        String hotelId = requireText(request.hotelId(), "hotelId");
        List<String> roomTypeIds = normalizedIdList(request.roomTypeIds(), "roomTypeIds");
        List<String> ratePlanIds = normalizedIdList(request.ratePlanIds(), null);
        LocalDate start = parseDate(requireText(request.startDate(), "startDate"));
        LocalDate end = parseDate(requireText(request.endDate(), "endDate"));
        if (end.isBefore(start)) {
            throw new BizException("ADMIN_HOTEL_INVENTORY_DATE_INVALID", "endDate 不能早于 startDate");
        }
        if (end.isAfter(start.plusDays(370))) {
            end = start.plusDays(370);
        }
        validateInventoryBatchModes(request);
        validateInventoryBatchChange(request);
        if (request.maxLos() != null && request.minLos() != null && request.maxLos() < request.minLos()) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "maxLos 不能小于 minLos");
        }
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        String batchNo = "HOTEL-BATCH-" + now.atZoneSameInstant(DEFAULT_ZONE).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        List<HotelRoomRow> roomRows = hotelAdminMapper.findRoomsForInventory(null, null);
        Map<String, HotelInventoryRow> persistedRows = hotelAdminMapper.findInventoryRows(hotelId, null, null, start, end, null)
                .stream()
                .collect(LinkedHashMap::new, (map, row) -> map.put(row.inventoryNo(), row), LinkedHashMap::putAll);
        List<String> warnings = new ArrayList<>();
        Set<String> matchedRoomTypes = new LinkedHashSet<>();
        Set<String> matchedRatePlans = new LinkedHashSet<>();
        Set<LocalDate> affectedDates = new LinkedHashSet<>();
        int affectedItems = 0;
        for (HotelRoomRow room : roomRows) {
            if (!hotelId.equals(room.hotelId()) || !roomTypeIds.contains(room.roomTypeId())) {
                continue;
            }
            matchedRoomTypes.add(room.roomTypeId());
            List<HotelSharedRecords.RatePlan> ratePlans = readList(
                    room.ratePlans(),
                    RATE_PLAN_LIST_TYPE,
                    defaultRatePlans(room.roomTypeId(), room.titleTemplate())
            );
            for (HotelSharedRecords.RatePlan plan : ratePlans) {
                if (!ratePlanIds.isEmpty() && !ratePlanIds.contains(plan.ratePlanId())) {
                    continue;
                }
                matchedRatePlans.add(plan.ratePlanId());
                LocalDate cursor = start;
                while (!cursor.isAfter(end)) {
                    if (!matchesWeekday(cursor, request.weekdays())) {
                        cursor = cursor.plusDays(1);
                        continue;
                    }
                    String inventoryNo = buildInventoryNo(room.hotelId(), room.roomTypeId(), plan.ratePlanId(), cursor);
                    HotelInventoryRow existing = persistedRows.get(inventoryNo);
                    HotelInventoryDayView currentView = existing == null
                            ? synthesizeInventoryDay(room, plan, cursor)
                            : toInventoryView(existing);
                    InventoryWritePatch patch = toBatchWritePatch(currentView, request);
                    int affected = hotelAdminMapper.upsertInventoryDay(
                            inventoryNo,
                            room.hotelId(),
                            room.roomTypeId(),
                            plan.ratePlanId(),
                            cursor,
                            patch.price(),
                            patch.marketPrice(),
                            patch.totalStock(),
                            currentView.soldStock(),
                            currentView.lockedStock(),
                            patch.safetyStock(),
                            patch.saleStatus(),
                            patch.stopSell(),
                            patch.closedToArrival(),
                            patch.closedToDeparture(),
                            patch.minLos(),
                            patch.maxLos(),
                            patch.restrictionReason(),
                            operator,
                            now
                    );
                    if (affected <= 0) {
                        throw new IllegalStateException("批量保存酒店房态库存失败");
                    }
                    HotelInventoryDayView afterView = new HotelInventoryDayView(
                            inventoryNo,
                            room.hotelId(),
                            room.hotelName(),
                            room.roomTypeId(),
                            room.titleTemplate(),
                            plan.ratePlanId(),
                            plan.title(),
                            cursor.toString(),
                            patch.price(),
                            patch.marketPrice(),
                            patch.totalStock(),
                            currentView.soldStock(),
                            currentView.lockedStock(),
                            patch.stopSell() ? 0 : Math.max(patch.totalStock() - currentView.soldStock() - currentView.lockedStock(), 0),
                            patch.safetyStock(),
                            patch.saleStatus(),
                            patch.stopSell(),
                            patch.closedToArrival(),
                            patch.closedToDeparture(),
                            patch.minLos(),
                            patch.maxLos(),
                            patch.restrictionReason(),
                            operator,
                            formatTime(now)
                    );
                    appendInventoryAuditLog(
                            batchNo,
                            inventoryNo,
                            room,
                            plan,
                            cursor,
                            "批量房态处理",
                            formatInventorySnapshot(currentView),
                            formatInventorySnapshot(afterView),
                            trimToNull(request.remark()),
                            operator,
                            now
                    );
                    affectedDates.add(cursor);
                    affectedItems++;
                    cursor = cursor.plusDays(1);
                }
            }
        }
        if (affectedItems == 0) {
            warnings.add("未匹配到可处理的房态日期");
        }
        if (matchedRoomTypes.size() < roomTypeIds.size()) {
            warnings.add("部分房型未匹配到酒店归属或已不存在");
        }
        if (!ratePlanIds.isEmpty() && matchedRatePlans.size() < ratePlanIds.size()) {
            warnings.add("部分价规未匹配到房型");
        }
        return new HotelInventoryBatchUpdateResult(affectedDates.size(), affectedItems, batchNo, warnings);
    }

    public PageResult<HotelInventoryAuditLogView> findInventoryAuditLogs(
            String hotelId,
            String roomTypeId,
            String ratePlanId,
            String startDate,
            String endDate,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        LocalDate end = parseDateOrDefault(endDate, LocalDate.now(DEFAULT_ZONE));
        LocalDate start = parseDateOrDefault(startDate, end.minusDays(30));
        if (end.isBefore(start)) {
            throw new BizException("ADMIN_HOTEL_INVENTORY_DATE_INVALID", "endDate 不能早于 startDate");
        }
        long total = hotelAdminMapper.countInventoryAuditLogs(
                trimToNull(hotelId),
                trimToNull(roomTypeId),
                trimToNull(ratePlanId),
                start,
                end
        );
        List<HotelInventoryAuditLogView> list = hotelAdminMapper.findInventoryAuditLogRows(
                        trimToNull(hotelId),
                        trimToNull(roomTypeId),
                        trimToNull(ratePlanId),
                        start,
                        end,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toInventoryAuditLogView)
                .toList();
        return new PageResult<>(total, list);
    }

    public HotelInventorySaleabilityCheckView checkInventorySaleability(HotelInventorySaleabilityCheckRequest request) {
        String hotelId = requireText(request.hotelId(), "hotelId");
        String roomTypeId = requireText(request.roomTypeId(), "roomTypeId");
        LocalDate checkInDate = parseDate(requireText(request.checkInDate(), "checkInDate"));
        LocalDate checkOutDate = parseDate(requireText(request.checkOutDate(), "checkOutDate"));
        if (!checkInDate.isBefore(checkOutDate)) {
            throw new BizException("ADMIN_HOTEL_INVENTORY_DATE_INVALID", "checkOutDate 必须晚于 checkInDate");
        }
        HotelRoomRow room = resolveRoom(roomTypeId);
        if (!hotelId.equals(room.hotelId())) {
            throw new BizException("ADMIN_HOTEL_ROOM_NOT_FOUND", "酒店房型不属于当前酒店");
        }
        HotelSharedRecords.RatePlan plan = StringUtils.hasText(request.ratePlanId())
                ? findRatePlan(room, request.ratePlanId().trim())
                : readList(room.ratePlans(), RATE_PLAN_LIST_TYPE, defaultRatePlans(room.roomTypeId(), room.titleTemplate()))
                .stream()
                .findFirst()
                .orElseThrow(() -> new BizException("ADMIN_HOTEL_RATE_PLAN_NOT_FOUND", "酒店价规不存在"));
        LocalDate lastNight = checkOutDate.minusDays(1);
        Map<String, HotelInventoryRow> persistedRows = hotelAdminMapper.findInventoryRows(
                        hotelId,
                        room.roomTypeId(),
                        plan.ratePlanId(),
                        checkInDate,
                        lastNight,
                        null
                )
                .stream()
                .collect(LinkedHashMap::new, (map, row) -> map.put(row.inventoryNo(), row), LinkedHashMap::putAll);
        int roomCount = positiveOrDefault(request.roomCount(), 1);
        List<HotelInventorySaleabilityNightView> nights = new ArrayList<>();
        LocalDate cursor = checkInDate;
        while (!cursor.isAfter(lastNight)) {
            String inventoryNo = buildInventoryNo(hotelId, room.roomTypeId(), plan.ratePlanId(), cursor);
            HotelInventoryRow row = persistedRows.get(inventoryNo);
            HotelInventoryDayView view = row == null ? null : toInventoryView(row);
            boolean isArrival = cursor.equals(checkInDate);
            boolean isDeparture = cursor.equals(lastNight);
            List<String> restrictionTags = new ArrayList<>();
            if (view == null) {
                restrictionTags.add("房态未配置");
            } else {
                if (view.stopSell()) {
                    restrictionTags.add("停售");
                }
                if (isArrival && view.closedToArrival()) {
                    restrictionTags.add("禁止入住");
                }
                if (isDeparture && view.closedToDeparture()) {
                    restrictionTags.add("禁止离店");
                }
                if (!"onSale".equals(view.saleStatus())) {
                    restrictionTags.add(saleStatusLabel(view.saleStatus()));
                }
            }
            nights.add(new HotelInventorySaleabilityNightView(
                    cursor.toString(),
                    view == null ? 0L : view.price(),
                    view == null ? 0 : view.availableStock(),
                    view == null ? 0 : view.totalStock(),
                    view == null ? "restricted" : view.saleStatus(),
                    restrictionTags,
                    view == null
            ));
            cursor = cursor.plusDays(1);
        }
        int minAvailableStock = nights.stream().mapToInt(HotelInventorySaleabilityNightView::availableStock).min().orElse(0);
        boolean hasMissingInventory = nights.stream().anyMatch(HotelInventorySaleabilityNightView::missingInventory);
        boolean hasRestriction = nights.stream().anyMatch(item -> !"onSale".equals(item.saleStatus()) || !item.restrictionTags().isEmpty());
        boolean available = !hasRestriction && minAvailableStock >= roomCount;
        String unavailableReason = null;
        if (!available) {
            if (hasMissingInventory) {
                unavailableReason = "存在未配置房态，请先维护日期库存";
            } else if (minAvailableStock < roomCount) {
                unavailableReason = "可售库存不足，最小可售 " + minAvailableStock + " 间";
            } else {
                unavailableReason = "存在停售、满房或入住限制";
            }
        }
        long totalAmount = nights.stream().mapToLong(HotelInventorySaleabilityNightView::price).sum() * roomCount;
        return new HotelInventorySaleabilityCheckView(
                available,
                unavailableReason,
                roomCount,
                nights.size(),
                totalAmount,
                minAvailableStock,
                nights
        );
    }

    public PageResult<HotelBookingRuleView> findRules(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = hotelAdminMapper.countRules(trimToNull(keyword), normalizedPublishStatus);
        List<HotelBookingRuleView> list = hotelAdminMapper.findRuleRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toRuleView)
                .toList();
        return new PageResult<>(total, list);
    }

    public HotelBookingRuleView upsertRule(HotelBookingRuleUpsertRequest request) {
        String ruleId = requireText(request.ruleId(), "ruleId");
        int affected = hotelAdminMapper.upsertRule(
                ruleId,
                positiveOrDefault(request.maxRooms(), 3),
                positiveOrDefault(request.maxNights(), 7),
                positiveOrDefault(request.maxAdultsPerRoom(), 2),
                positiveOrDefault(request.maxChildrenPerRoom(), 2),
                defaultText(request.childAgeRange(), "3-12 周岁"),
                request.childAgeMin(),
                request.childAgeMax(),
                request.guestNameRequired() == null || request.guestNameRequired(),
                Boolean.TRUE.equals(request.guestCertificateRequired()),
                request.contactMobileRequired() == null || request.contactMobileRequired(),
                defaultText(request.invoiceText(), "入住后可申请电子发票"),
                normalizeCancelPolicyType(request.cancelPolicyType()),
                request.cancelDeadlineHours(),
                defaultText(request.cancelRule(), "按酒店预订规则取消"),
                request.frontDeskSaleEnabled() == null || request.frontDeskSaleEnabled(),
                writeJson(request.posTerminalScope(), List.of()),
                writeJson(defaultList(request.verificationMethods(), List.of("orderNo", "mobile", "manual")), List.of()),
                Boolean.TRUE.equals(request.memberCodeVerificationEnabled()),
                Boolean.TRUE.equals(request.idCardVerificationEnabled()),
                request.manualFallbackEnabled() == null || request.manualFallbackEnabled(),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存酒店入住规则失败");
        }
        return toRuleView(resolveRule(ruleId));
    }

    public HotelBookingRuleView updateRuleStatus(String identity, HotelStatusUpdateRequest request) {
        HotelBookingRuleRow row = resolveRule(identity);
        int affected = hotelAdminMapper.updateRuleStatus(
                row.ruleId(),
                normalizePublishStatus(request.publishStatus()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_HOTEL_RULE_NOT_FOUND", "酒店入住规则不存在");
        }
        return toRuleView(resolveRule(row.ruleId()));
    }

    private HotelProfileView toProfileView(HotelProfileRow row) {
        return new HotelProfileView(
                row.hotelId(),
                row.hotelName(),
                row.label(),
                row.heroTitle(),
                row.heroSubtitle(),
                row.address(),
                row.areaText(),
                row.latitude(),
                row.longitude(),
                row.locationName(),
                row.locationAddress(),
                row.introText(),
                row.introRichText(),
                row.phoneNumber(),
                readList(row.galleryImages(), IMAGE_LIST_TYPE, List.of()),
                row.checkInTimeText(),
                row.checkOutTimeText(),
                row.bookingWindowDays(),
                row.maxNights(),
                row.maxRooms(),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private HotelRoomView toRoomView(HotelRoomRow row) {
        List<HotelSharedRecords.RatePlan> ratePlans = readList(
                row.ratePlans(),
                RATE_PLAN_LIST_TYPE,
                defaultRatePlans(row.roomTypeId(), row.titleTemplate())
        );
        return new HotelRoomView(
                row.roomTypeId(),
                row.hotelId(),
                row.kind(),
                row.inventoryType(),
                row.titleTemplate(),
                row.subtitleTemplate(),
                row.imageUrl(),
                readList(row.galleryImages(), IMAGE_LIST_TYPE, List.of()),
                row.floorText(),
                row.areaText(),
                row.bedText(),
                row.breakfastText(),
                row.baseAdultCount(),
                row.baseChildCount(),
                row.maxAdultCount(),
                row.maxChildCount(),
                row.capacityText(),
                row.includeText(),
                readList(row.facilityTags(), STRING_LIST_TYPE, List.of()),
                readList(row.filterKeys(), STRING_LIST_TYPE, List.of()),
                row.sortOrder(),
                ratePlans,
                readList(row.auditRecords(), AUDIT_LIST_TYPE, List.of()),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private HotelInventoryDayView toInventoryView(HotelInventoryRow row) {
        int availableStock = row.stopSell() ? 0 : Math.max(row.totalStock() - row.soldStock() - row.lockedStock(), 0);
        return new HotelInventoryDayView(
                row.inventoryNo(),
                row.hotelId(),
                row.hotelName(),
                row.roomTypeId(),
                row.roomTypeTitle(),
                row.ratePlanId(),
                row.ratePlanTitle(),
                row.inventoryDate().toString(),
                row.price(),
                row.marketPrice(),
                row.totalStock(),
                row.soldStock(),
                row.lockedStock(),
                availableStock,
                row.safetyStock(),
                row.saleStatus(),
                row.stopSell(),
                row.closedToArrival(),
                row.closedToDeparture(),
                row.minLos(),
                row.maxLos(),
                row.restrictionReason(),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private HotelBookingRuleView toRuleView(HotelBookingRuleRow row) {
        return new HotelBookingRuleView(
                row.id(),
                row.ruleId(),
                row.maxRooms(),
                row.maxNights(),
                row.maxAdultsPerRoom(),
                row.maxChildrenPerRoom(),
                row.childAgeRange(),
                row.childAgeMin(),
                row.childAgeMax(),
                row.guestNameRequired(),
                row.guestCertificateRequired(),
                row.contactMobileRequired(),
                row.invoiceText(),
                row.cancelPolicyType(),
                row.cancelDeadlineHours(),
                row.cancelRule(),
                row.frontDeskSaleEnabled(),
                readList(row.posTerminalScope(), STRING_LIST_TYPE, List.of()),
                readList(row.verificationMethods(), STRING_LIST_TYPE, List.of()),
                row.memberCodeVerificationEnabled(),
                row.idCardVerificationEnabled(),
                row.manualFallbackEnabled(),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private HotelInventoryAuditLogView toInventoryAuditLogView(HotelInventoryAuditLogRow row) {
        return new HotelInventoryAuditLogView(
                row.auditNo(),
                row.batchNo(),
                row.inventoryNo(),
                row.hotelId(),
                row.hotelName(),
                row.roomTypeId(),
                row.roomTypeTitle(),
                row.ratePlanId(),
                row.ratePlanTitle(),
                row.inventoryDate().toString(),
                buildInventoryBizObject(row.hotelName(), row.hotelId(), row.roomTypeTitle(), row.roomTypeId(), row.ratePlanTitle(), row.ratePlanId(), row.inventoryDate()),
                row.action(),
                row.beforeText(),
                row.afterText(),
                row.operator(),
                formatTime(row.operatedAt()),
                row.remark()
        );
    }

    private HotelInventoryDayView synthesizeInventoryDay(HotelRoomRow room, HotelSharedRecords.RatePlan plan, LocalDate date) {
        int totalStock = Math.max(plan.baseStock(), 0);
        boolean published = "published".equals(room.publishStatus());
        String saleStatus = published ? normalizeSaleStatus(plan.status()) : "offSale";
        if (totalStock <= 0 && "onSale".equals(saleStatus)) {
            saleStatus = "soldOut";
        }
        String inventoryNo = buildInventoryNo(room.hotelId(), room.roomTypeId(), plan.ratePlanId(), date);
        return new HotelInventoryDayView(
                inventoryNo,
                room.hotelId(),
                room.hotelName(),
                room.roomTypeId(),
                room.titleTemplate(),
                plan.ratePlanId(),
                plan.title(),
                date.toString(),
                plan.basePrice(),
                plan.marketPrice(),
                totalStock,
                0,
                0,
                totalStock,
                0,
                saleStatus,
                false,
                false,
                false,
                plan.minLos(),
                plan.maxLos(),
                published ? null : "房型未发布",
                room.operator(),
                formatTime(room.updatedAt())
        );
    }

    private HotelProfileRow resolveProfile(String identity) {
        HotelProfileRow row = hotelAdminMapper.findProfileRowByIdentity(requireText(identity, "hotelId"));
        if (row == null) {
            throw new BizException("ADMIN_HOTEL_PROFILE_NOT_FOUND", "酒店资料不存在");
        }
        return row;
    }

    private HotelRoomRow resolveRoom(String identity) {
        HotelRoomRow row = hotelAdminMapper.findRoomRowByIdentity(requireText(identity, "roomTypeId"));
        if (row == null) {
            throw new BizException("ADMIN_HOTEL_ROOM_NOT_FOUND", "酒店房型不存在");
        }
        return row;
    }

    private HotelBookingRuleRow resolveRule(String identity) {
        HotelBookingRuleRow row = hotelAdminMapper.findRuleRowByIdentity(requireText(identity, "ruleId"));
        if (row == null) {
            throw new BizException("ADMIN_HOTEL_RULE_NOT_FOUND", "酒店入住规则不存在");
        }
        return row;
    }

    private HotelSharedRecords.RatePlan findRatePlan(HotelRoomRow room, String ratePlanId) {
        return readList(room.ratePlans(), RATE_PLAN_LIST_TYPE, defaultRatePlans(room.roomTypeId(), room.titleTemplate()))
                .stream()
                .filter(plan -> ratePlanId.equals(plan.ratePlanId()))
                .findFirst()
                .orElseThrow(() -> new BizException("ADMIN_HOTEL_RATE_PLAN_NOT_FOUND", "酒店价规不存在"));
    }

    private List<HotelSharedRecords.RatePlan> normalizeRatePlans(
            String roomTypeId,
            List<HotelSharedRecords.RatePlan> ratePlans
    ) {
        if (ratePlans == null || ratePlans.isEmpty()) {
            return defaultRatePlans(roomTypeId, "标准房型");
        }
        List<HotelSharedRecords.RatePlan> normalized = new ArrayList<>();
        int index = 1;
        for (HotelSharedRecords.RatePlan plan : ratePlans) {
            String ratePlanId = firstText(plan.ratePlanId(), roomTypeId + "_rate_" + index);
            normalized.add(new HotelSharedRecords.RatePlan(
                    ratePlanId,
                    roomTypeId,
                    requireText(plan.title(), "ratePlans.title"),
                    normalizeRatePlanType(plan.ratePlanType()),
                    normalizePricingMode(plan.pricingMode()),
                    trimToNull(plan.breakfastText()),
                    trimToNull(plan.bedText()),
                    defaultText(plan.cancelRule(), "按酒店预订规则取消"),
                    normalizeCancelPolicyType(plan.cancelPolicyType()),
                    defaultText(plan.policyText(), "按酒店预订规则入住"),
                    trimToNull(plan.policyHtml()),
                    Math.max(plan.basePrice(), 0L),
                    plan.marketPrice(),
                    Math.max(plan.baseStock(), 0),
                    defaultList(plan.includedTicketIds(), List.of()),
                    trimToNull(plan.includedTicketRule()),
                    trimToNull(plan.includedMealRule()),
                    defaultList(plan.benefitItems(), List.of()),
                    defaultText(plan.applicableDateRange(), "长期有效"),
                    plan.bookingLeadTimeHours(),
                    plan.minLos(),
                    plan.maxLos(),
                    defaultList(plan.filterKeys(), List.of()),
                    defaultList(plan.channels(), List.of("miniProgram")),
                    normalizeSaleStatus(plan.status())
            ));
            index++;
        }
        return normalized;
    }

    private List<HotelSharedRecords.RatePlan> defaultRatePlans(String roomTypeId, String title) {
        String ratePlanId = roomTypeId + "_standard";
        return List.of(new HotelSharedRecords.RatePlan(
                ratePlanId,
                roomTypeId,
                title + "标准价",
                "standard",
                "perRoomNight",
                null,
                null,
                "按酒店预订规则取消",
                "freeBeforeDeadline",
                "按酒店预订规则入住",
                null,
                0L,
                null,
                0,
                List.of(),
                null,
                null,
                List.of(),
                "长期有效",
                0,
                1,
                null,
                List.of(),
                List.of("miniProgram"),
                "offSale"
        ));
    }

    private void replaceRatePlans(
            String roomTypeId,
            List<HotelSharedRecords.RatePlan> ratePlans,
            String operator,
            OffsetDateTime now
    ) {
        hotelAdminMapper.softDeleteRatePlansByRoomType(roomTypeId, operator, now);
        int index = 1;
        for (HotelSharedRecords.RatePlan plan : ratePlans) {
            hotelAdminMapper.upsertRatePlan(
                    plan.ratePlanId(),
                    roomTypeId,
                    plan.title(),
                    plan.ratePlanType(),
                    plan.pricingMode(),
                    plan.breakfastText(),
                    plan.bedText(),
                    plan.cancelRule(),
                    plan.cancelPolicyType(),
                    plan.policyText(),
                    plan.policyHtml(),
                    plan.basePrice(),
                    plan.marketPrice(),
                    plan.baseStock(),
                    writeJson(plan.includedTicketIds(), List.of()),
                    plan.includedTicketRule(),
                    plan.includedMealRule(),
                    writeJson(plan.benefitItems(), List.of()),
                    plan.applicableDateRange(),
                    plan.bookingLeadTimeHours(),
                    plan.minLos(),
                    plan.maxLos(),
                    writeJson(plan.filterKeys(), List.of()),
                    writeJson(defaultList(plan.channels(), List.of("miniProgram")), List.of("miniProgram")),
                    plan.status(),
                    index,
                    operator,
                    now
            );
            index++;
        }
    }

    private InventoryIdentity parseInventoryIdentity(String value) {
        String[] parts = requireText(value, "inventoryId").split("~", -1);
        if (parts.length != 4) {
            throw new BizException("ADMIN_HOTEL_INVENTORY_ID_INVALID", "房态库存 ID 不合法");
        }
        LocalDate date = parseDate(parts[3]);
        return new InventoryIdentity(parts[0], parts[1], parts[2], date);
    }

    private String buildInventoryNo(String hotelId, String roomTypeId, String ratePlanId, LocalDate date) {
        return hotelId + "~" + roomTypeId + "~" + ratePlanId + "~" + date;
    }

    private String buildInventoryBizObject(
            String hotelName,
            String hotelId,
            String roomTypeTitle,
            String roomTypeId,
            String ratePlanTitle,
            String ratePlanId,
            LocalDate date
    ) {
        return firstText(hotelName, hotelId)
                + " / "
                + firstText(roomTypeTitle, roomTypeId)
                + " / "
                + firstText(ratePlanTitle, ratePlanId)
                + " / "
                + date;
    }

    private void appendInventoryAuditLog(
            String batchNo,
            String inventoryNo,
            HotelRoomRow room,
            HotelSharedRecords.RatePlan plan,
            LocalDate inventoryDate,
            String action,
            String beforeText,
            String afterText,
            String remark,
            String operator,
            OffsetDateTime now
    ) {
        int affected = hotelAdminMapper.insertInventoryAuditLog(
                "HOTEL-LOG-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(),
                trimToNull(batchNo),
                inventoryNo,
                room.hotelId(),
                room.roomTypeId(),
                plan.ratePlanId(),
                inventoryDate,
                action,
                beforeText,
                afterText,
                trimToNull(remark),
                operator,
                now
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存酒店房态审计日志失败");
        }
    }

    private InventoryWritePatch toBatchWritePatch(HotelInventoryDayView currentView, HotelInventoryBatchUpdateRequest request) {
        long nextPrice = switch (normalizeBatchPriceMode(request.priceMode())) {
            case "set" -> Math.max(defaultLong(request.price(), currentView.price()), 0L);
            case "increase" -> Math.max(currentView.price() + defaultLong(request.price(), 0L), 0L);
            case "decrease" -> Math.max(currentView.price() - defaultLong(request.price(), 0L), 0L);
            default -> currentView.price();
        };
        Long nextMarketPrice;
        String marketPriceMode = normalizeBatchMarketPriceMode(request.marketPriceMode());
        if ("clear".equals(marketPriceMode)) {
            nextMarketPrice = null;
        } else if ("set".equals(marketPriceMode)) {
            nextMarketPrice = request.marketPrice();
        } else {
            nextMarketPrice = currentView.marketPrice();
        }
        int occupiedStock = currentView.soldStock() + currentView.lockedStock();
        int nextTotalStock = switch (normalizeBatchStockMode(request.stockMode())) {
            case "set" -> Math.max(defaultInt(request.totalStock(), currentView.totalStock()), occupiedStock);
            case "increase" -> Math.max(currentView.totalStock() + defaultInt(request.totalStock(), 0), occupiedStock);
            case "decrease" -> Math.max(currentView.totalStock() - defaultInt(request.totalStock(), 0), occupiedStock);
            default -> currentView.totalStock();
        };
        return new InventoryWritePatch(
                nextPrice,
                nextMarketPrice,
                nextTotalStock,
                currentView.safetyStock(),
                request.saleStatus() == null ? currentView.saleStatus() : normalizeSaleStatus(request.saleStatus()),
                request.stopSell() == null ? currentView.stopSell() : request.stopSell(),
                request.closedToArrival() == null ? currentView.closedToArrival() : request.closedToArrival(),
                request.closedToDeparture() == null ? currentView.closedToDeparture() : request.closedToDeparture(),
                request.minLos() == null ? currentView.minLos() : request.minLos(),
                request.maxLos() == null ? currentView.maxLos() : request.maxLos(),
                firstText(trimToNull(request.remark()), currentView.restrictionReason())
        );
    }

    private void validateInventoryBatchModes(HotelInventoryBatchUpdateRequest request) {
        normalizeBatchPriceMode(request.priceMode());
        normalizeBatchMarketPriceMode(request.marketPriceMode());
        normalizeBatchStockMode(request.stockMode());
        if (request.weekdays() != null) {
            for (Integer weekday : request.weekdays()) {
                if (weekday == null || weekday < 1 || weekday > 7) {
                    throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "weekdays 只能使用 1-7");
                }
            }
        }
    }

    private void validateInventoryBatchChange(HotelInventoryBatchUpdateRequest request) {
        boolean hasChange = !"keep".equals(normalizeBatchPriceMode(request.priceMode()))
                || !"keep".equals(normalizeBatchMarketPriceMode(request.marketPriceMode()))
                || !"keep".equals(normalizeBatchStockMode(request.stockMode()))
                || request.saleStatus() != null
                || request.stopSell() != null
                || request.closedToArrival() != null
                || request.closedToDeparture() != null
                || request.minLos() != null
                || request.maxLos() != null;
        if (!hasChange) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "至少选择一个批量变更项");
        }
        if (!"keep".equals(normalizeBatchPriceMode(request.priceMode())) && request.price() == null) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "price 不能为空");
        }
        if ("set".equals(normalizeBatchMarketPriceMode(request.marketPriceMode())) && request.marketPrice() == null) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "marketPrice 不能为空");
        }
        if (!"keep".equals(normalizeBatchStockMode(request.stockMode())) && request.totalStock() == null) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "totalStock 不能为空");
        }
    }

    private boolean matchesWeekday(LocalDate date, List<Integer> weekdays) {
        if (weekdays == null || weekdays.isEmpty()) {
            return true;
        }
        return weekdays.contains(date.getDayOfWeek().getValue());
    }

    private String formatInventorySnapshot(HotelInventoryDayView view) {
        return "价格 " + view.price()
                + "，库存 " + view.totalStock()
                + "，可售 " + view.availableStock()
                + "，安全线 " + view.safetyStock()
                + "，状态 " + saleStatusLabel(view.saleStatus())
                + "，停售 " + booleanText(view.stopSell())
                + "，禁止入住 " + booleanText(view.closedToArrival())
                + "，禁止离店 " + booleanText(view.closedToDeparture())
                + "，连住 " + valueText(view.minLos()) + "-" + valueText(view.maxLos()) + " 晚";
    }

    private String determineInventoryAuditAction(HotelInventoryDayView beforeView, HotelInventoryDayView afterView) {
        if (beforeView.stopSell() != afterView.stopSell()
                || beforeView.closedToArrival() != afterView.closedToArrival()
                || beforeView.closedToDeparture() != afterView.closedToDeparture()
                || !safeEquals(beforeView.saleStatus(), afterView.saleStatus())
                || !safeEquals(beforeView.restrictionReason(), afterView.restrictionReason())
                || !safeEquals(beforeView.minLos(), afterView.minLos())
                || !safeEquals(beforeView.maxLos(), afterView.maxLos())) {
            return "限制调整";
        }
        return "价量态更新";
    }

    private String writeJson(Object value, Object defaultValue) {
        try {
            return objectMapper.writeValueAsString(value == null ? defaultValue : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_HOTEL_JSON_INVALID", "酒店配置 JSON 字段不合法");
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
            log.warn("解析酒店 JSON 字段失败 message={}", exception.getMessage());
            return defaultValue;
        }
    }

    private String normalizeRoomKind(String value) {
        String normalized = defaultText(value, "room");
        if (!ROOM_KINDS.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_ROOM_KIND_INVALID", "kind 不合法");
        }
        return normalized;
    }

    private String normalizeInventoryType(String value) {
        String normalized = defaultText(value, "physical");
        if (!INVENTORY_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_INVENTORY_TYPE_INVALID", "inventoryType 不合法");
        }
        return normalized;
    }

    private String normalizeRatePlanType(String value) {
        String normalized = defaultText(value, "standard");
        if (!RATE_PLAN_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_RATE_PLAN_TYPE_INVALID", "ratePlanType 不合法");
        }
        return normalized;
    }

    private String normalizePricingMode(String value) {
        String normalized = defaultText(value, "perRoomNight");
        if (!PRICING_MODES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_PRICING_MODE_INVALID", "pricingMode 不合法");
        }
        return normalized;
    }

    private String normalizeCancelPolicyType(String value) {
        String normalized = defaultText(value, "freeBeforeDeadline");
        if (!CANCEL_POLICY_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_CANCEL_POLICY_TYPE_INVALID", "cancelPolicyType 不合法");
        }
        return normalized;
    }

    private String normalizePublishStatus(String value) {
        String normalized = defaultText(value, "draft");
        if (!PUBLISH_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_PUBLISH_STATUS_INVALID", "publishStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalPublishStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizePublishStatus(value);
    }

    private String normalizeSaleStatus(String value) {
        String normalized = defaultText(value, "offSale");
        if (!SALE_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_SALE_STATUS_INVALID", "saleStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalSaleStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeSaleStatus(value);
    }

    private String normalizeBatchPriceMode(String value) {
        String normalized = defaultText(value, "keep");
        if (!BATCH_PRICE_MODES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "priceMode 不合法");
        }
        return normalized;
    }

    private String normalizeBatchMarketPriceMode(String value) {
        String normalized = defaultText(value, "keep");
        if (!BATCH_MARKET_PRICE_MODES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "marketPriceMode 不合法");
        }
        return normalized;
    }

    private String normalizeBatchStockMode(String value) {
        String normalized = defaultText(value, "keep");
        if (!BATCH_STOCK_MODES.contains(normalized)) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", "stockMode 不合法");
        }
        return normalized;
    }

    private OffsetDateTime parseApiTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            // continue
        }
        try {
            return LocalDateTime.parse(trimmed, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            // continue
        }
        try {
            return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    .atZone(DEFAULT_ZONE)
                    .toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            // continue
        }
        try {
            return LocalDate.parse(trimmed).atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException exception) {
            throw new BizException(
                    "ADMIN_HOTEL_TIME_INVALID",
                    "时间格式必须为 YYYY-MM-DD、YYYY-MM-DD HH:mm 或 ISO-8601"
            );
        }
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new BizException("ADMIN_HOTEL_DATE_INVALID", "日期格式必须为 YYYY-MM-DD");
        }
    }

    private LocalDate parseDateOrDefault(String value, LocalDate defaultValue) {
        LocalDate parsed = parseDate(value);
        return parsed == null ? defaultValue : parsed;
    }

    private String formatTime(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(API_TIME_FORMATTER);
    }

    private String normalizeOperator(String value) {
        return StringUtils.hasText(value) ? value.trim() : "system";
    }

    private String requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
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

    private List<String> normalizedIdList(List<String> values, String field) {
        List<String> list = new ArrayList<>();
        if (values != null) {
            for (String value : values) {
                if (StringUtils.hasText(value)) {
                    list.add(value.trim());
                }
            }
        }
        if (field != null && list.isEmpty()) {
            throw new BizException("ADMIN_HOTEL_PARAM_INVALID", field + " 不能为空");
        }
        return list;
    }

    private int positiveOrDefault(Integer value, int defaultValue) {
        return value == null || value <= 0 ? defaultValue : value;
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private int defaultInt(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private long defaultLong(Long value, long defaultValue) {
        return value == null ? defaultValue : value;
    }

    private <T> List<T> defaultList(List<T> value, List<T> defaultValue) {
        return value == null || value.isEmpty() ? defaultValue : value;
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private String saleStatusLabel(String value) {
        return SALE_STATUS_LABELS.getOrDefault(value, value);
    }

    private String booleanText(boolean value) {
        return value ? "是" : "否";
    }

    private String valueText(Integer value) {
        return value == null ? "-" : String.valueOf(value);
    }

    private boolean safeEquals(Object left, Object right) {
        return left == null ? right == null : left.equals(right);
    }

    private record PageWindow(int limit, int offset) {
    }

    private record InventoryIdentity(String hotelId, String roomTypeId, String ratePlanId, LocalDate date) {
    }

    private record InventoryWritePatch(
            long price,
            Long marketPrice,
            int totalStock,
            int safetyStock,
            String saleStatus,
            boolean stopSell,
            boolean closedToArrival,
            boolean closedToDeparture,
            Integer minLos,
            Integer maxLos,
            String restrictionReason
    ) {
    }
}
