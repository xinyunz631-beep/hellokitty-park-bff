package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.client.kimi.KimiChatClient;
import com.example.hellokitty.adminconfig.client.kimi.KimiPriceChangeParse;
import com.example.hellokitty.adminconfig.dto.ai.AiConfigRecords;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryDayView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelProfileView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelRoomView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelSharedRecords;
import com.example.hellokitty.adminconfig.dto.mall.MallAdminRecords;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductUpsertRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.repository.AdminAiConfigDraftRepository;
import com.example.hellokitty.adminconfig.repository.HotelAdminRepository;
import com.example.hellokitty.adminconfig.repository.MallAdminRepository;
import com.example.hellokitty.adminconfig.repository.TicketAdminRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 管理后台 AI 智能配置：把自然语言调价需求解析为草稿，人工确认后复用现有管理服务落价。
 */
@Service
public class AdminAiConfigService {

    private static final Logger log = LoggerFactory.getLogger(AdminAiConfigService.class);

    private static final Set<String> DOMAINS = Set.of("TICKET", "HOTEL", "MALL");

    private static final Set<String> ACTIONS = Set.of(
            "SET_PRICE", "SET_MARKET_PRICE", "SET_STOCK", "SET_SALE_STATUS",
            "SET_HOTEL_RULES", "SET_FREIGHT", "SET_PURCHASE_LIMIT", "COPY_PRICE"
    );

    private static final Set<String> TICKET_CALENDAR_ACTIONS = Set.of(
            "SET_PRICE", "SET_STOCK", "SET_SALE_STATUS", "COPY_PRICE"
    );

    private static final int MAX_RANGE_DAYS = 370;

    private static final int MAX_AMBIGUOUS_CANDIDATES = 10;

    private static final int MAX_NEAR_MISS_HINTS = 3;

    private static final int MAX_CATALOG_LENGTH = 4000;

    private static final long MAX_IMAGE_BYTES = 5L * 1024L * 1024L;

    private static final Set<String> IMAGE_MEDIA_TYPES = Set.of("image/png", "image/jpeg", "image/webp");

    private static final double FUZZY_HIT_THRESHOLD = 0.5;

    private static final double NEAR_MISS_THRESHOLD = 0.3;

    private final KimiChatClient kimiChatClient;

    private final AdminAiConfigDraftRepository adminAiConfigDraftRepository;

    private final TicketAdminRepository ticketAdminRepository;

    private final HotelAdminRepository hotelAdminRepository;

    private final MallAdminRepository mallAdminRepository;

    private final TicketAdminService ticketAdminService;

    private final HotelAdminService hotelAdminService;

    private final MallAdminService mallAdminService;

    public AdminAiConfigService(
            KimiChatClient kimiChatClient,
            AdminAiConfigDraftRepository adminAiConfigDraftRepository,
            TicketAdminRepository ticketAdminRepository,
            HotelAdminRepository hotelAdminRepository,
            MallAdminRepository mallAdminRepository,
            TicketAdminService ticketAdminService,
            HotelAdminService hotelAdminService,
            MallAdminService mallAdminService
    ) {
        this.kimiChatClient = kimiChatClient;
        this.adminAiConfigDraftRepository = adminAiConfigDraftRepository;
        this.ticketAdminRepository = ticketAdminRepository;
        this.hotelAdminRepository = hotelAdminRepository;
        this.mallAdminRepository = mallAdminRepository;
        this.ticketAdminService = ticketAdminService;
        this.hotelAdminService = hotelAdminService;
        this.mallAdminService = mallAdminService;
    }

    @RateLimited(resource = "admin-config-ai-draft-create")
    public AiConfigRecords.CreateDraftResult createDraft(AiConfigRecords.CreateDraftRequest request, AdminConsoleUser user) {
        String instruction = request == null ? null : trimToNull(request.instruction());
        String imageBase64 = request == null ? null : trimToNull(request.imageBase64());
        String imageMediaType = request == null ? null : trimToNull(request.imageMediaType());
        if (instruction == null && imageBase64 == null) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", "调价需求不能为空");
        }
        if (imageBase64 != null) {
            validateImage(imageBase64);
            imageMediaType = normalizeImageMediaType(imageMediaType);
            if (instruction == null) {
                instruction = "识别图片中的调价需求并解析";
            }
        }
        String operator = AdminConsoleOperators.operatorName(user);
        String catalogText = buildCatalogText();
        log.info("admin.ai.draft.create instructionSize={} catalogSize={} image={} operator={}",
                instruction.length(), catalogText.length(), imageBase64 != null, operator);
        KimiPriceChangeParse parse = kimiChatClient.extractPriceChanges(
                instruction, LocalDate.now(), catalogText, imageBase64, imageMediaType);
        if (parse.queryIntent() && parse.safeOperations().isEmpty()) {
            AiConfigRecords.AnswerResult answer = answerQuery(instruction, parse);
            log.info("admin.ai.query.answer instructionSize={} operator={}", instruction.length(), operator);
            return answer;
        }
        if (Boolean.FALSE.equals(parse.supported())) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", StringUtils.hasText(parse.reason())
                    ? parse.reason()
                    : "仅支持门票、酒店房价和商城商品的价格变更，请换个说法");
        }
        if (parse.safeOperations().isEmpty()) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", "没有从需求中识别到调价操作，请说明调价对象、价格和日期");
        }
        List<AiConfigRecords.DraftItemView> items = new ArrayList<>();
        for (KimiPriceChangeParse.KimiPriceChangeOperation operation : parse.safeOperations()) {
            Resolution resolution = resolveOperation(operation);
            if (resolution.item() == null) {
                log.info("admin.ai.draft.ambiguous candidates={} operator={}", resolution.candidates().size(), operator);
                return ambiguousResult(instruction, parse.summary(), operation, resolution.candidates());
            }
            items.add(resolution.item());
        }
        String summary = StringUtils.hasText(parse.summary()) ? parse.summary().trim() : buildSummary(items);
        AiConfigRecords.DraftView draft = adminAiConfigDraftRepository.createDraft(
                UUID.randomUUID().toString(),
                instruction,
                summary,
                items,
                operator
        );
        log.info("admin.ai.draft.created draftId={} items={} operator={}", draft.draftId(), items.size(), operator);
        return draft;
    }

    @RateLimited(resource = "admin-config-ai-draft-resolve")
    public AiConfigRecords.DraftView resolveDraft(AiConfigRecords.ResolveDraftRequest request, AdminConsoleUser user) {
        String instruction = request == null ? null : trimToNull(request.instruction());
        KimiPriceChangeParse.KimiPriceChangeOperation operation = request == null ? null : request.operation();
        String candidateKey = request == null ? null : trimToNull(request.candidateKey());
        if (instruction == null || operation == null || candidateKey == null) {
            throw new BizException("ADMIN_AI_CANDIDATE_INVALID", "候选确认缺少原文、调价操作或候选项");
        }
        String operator = AdminConsoleOperators.operatorName(user);
        log.info("admin.ai.draft.resolve candidateKey={} operator={}", candidateKey, operator);
        Resolution resolution = resolveOperation(operation);
        ResolvedCandidate chosen = resolution.candidates().stream()
                .filter(candidate -> candidate.key().equals(candidateKey))
                .findFirst()
                .orElseThrow(() -> new BizException("ADMIN_AI_CANDIDATE_INVALID", "所选候选项已失效，请重新解析"));
        AiConfigRecords.DraftItemView item = toItem(chosen, resolution.value());
        AiConfigRecords.DraftView draft = adminAiConfigDraftRepository.createDraft(
                UUID.randomUUID().toString(),
                instruction,
                buildSummary(List.of(item)),
                List.of(item),
                operator
        );
        log.info("admin.ai.draft.created draftId={} items={} operator={}", draft.draftId(), 1, operator);
        return draft;
    }

    @RateLimited(resource = "admin-config-ai-draft-detail")
    public AiConfigRecords.DraftView draft(String draftId) {
        return adminAiConfigDraftRepository.findRequired(trimToNull(draftId));
    }

    @RateLimited(resource = "admin-config-ai-draft-list")
    public PageResult<AiConfigRecords.DraftSummaryView> drafts(int page, int size) {
        return adminAiConfigDraftRepository.findDrafts(page, size);
    }

    @RateLimited(resource = "admin-config-ai-draft-apply")
    public AiConfigRecords.ApplyDraftResponse applyDraft(String draftId, AdminConsoleUser user) {
        String operator = AdminConsoleOperators.operatorName(user);
        AiConfigRecords.DraftView draft = adminAiConfigDraftRepository.findRequired(trimToNull(draftId));
        if ("APPLIED".equals(draft.status())) {
            throw new BizException("ADMIN_AI_DRAFT_ALREADY_APPLIED", "该草稿已应用，请勿重复提交");
        }
        log.info("admin.ai.draft.apply draftId={} items={} operator={}", draft.draftId(), draft.items().size(), operator);
        int appliedItems = 0;
        List<String> failures = new ArrayList<>();
        for (AiConfigRecords.DraftItemView item : draft.items()) {
            try {
                applyItem(item, operator);
                appliedItems++;
            } catch (RuntimeException exception) {
                log.error("admin.ai.draft.apply.item.failed draftId={} target={} error={}",
                        draft.draftId(), item.targetLabel(), exception.getMessage());
                failures.add(item.targetLabel() + "：" + exception.getMessage());
            }
        }
        String status = failures.isEmpty() ? "APPLIED" : "FAILED";
        String message = failures.isEmpty()
                ? "已应用全部 " + appliedItems + " 项价格变更"
                : "成功 " + appliedItems + " 项，失败 " + failures.size() + " 项；失败明细："
                        + String.join("；", failures);
        adminAiConfigDraftRepository.updateApplyResult(draft.draftId(), status, operator, message);
        log.info("admin.ai.draft.applied draftId={} status={} appliedItems={} operator={}",
                draft.draftId(), status, appliedItems, operator);
        return new AiConfigRecords.ApplyDraftResponse(draft.draftId(), status, appliedItems, message);
    }

    private Resolution resolveOperation(KimiPriceChangeParse.KimiPriceChangeOperation operation) {
        String domain = trimToNull(operation.domain());
        if (domain == null || !DOMAINS.contains(domain.toUpperCase())) {
            throw parseFailed("无法识别的业务域，仅支持门票、酒店和商城配置变更");
        }
        String action = normalizeAction(operation.action());
        validateActionDomain(action, domain.toUpperCase());
        return switch (domain.toUpperCase()) {
            case "TICKET" -> resolveTicket(operation, action);
            case "HOTEL" -> resolveHotel(operation, action);
            default -> resolveMall(operation, action);
        };
    }

    private String normalizeAction(String action) {
        String normalized = trimToNull(action);
        if (normalized == null) {
            return "SET_PRICE";
        }
        normalized = normalized.toUpperCase();
        if (!ACTIONS.contains(normalized)) {
            throw parseFailed("无法识别的操作类型 " + action + "，仅支持售价、划线价、库存、售卖状态、连住限制、运费、限购和复制价格");
        }
        return normalized;
    }

    private void validateActionDomain(String action, String domain) {
        boolean supported = switch (action) {
            case "SET_PRICE", "SET_MARKET_PRICE", "SET_STOCK", "SET_SALE_STATUS" -> true;
            case "SET_HOTEL_RULES" -> "HOTEL".equals(domain);
            case "SET_FREIGHT" -> "MALL".equals(domain);
            case "SET_PURCHASE_LIMIT" -> "TICKET".equals(domain);
            case "COPY_PRICE" -> "TICKET".equals(domain) || "HOTEL".equals(domain);
            default -> false;
        };
        if (!supported) {
            throw parseFailed("业务域 " + domain + " 不支持 " + action + " 操作");
        }
    }

    private Resolution resolveTicket(KimiPriceChangeParse.KimiPriceChangeOperation operation, String action) {
        String target = requireTarget(operation.targetName());
        LocalDate start = null;
        LocalDate end = null;
        if (TICKET_CALENDAR_ACTIONS.contains(action)) {
            start = parseDate(operation.startDate(), "门票配置缺少开始日期");
            end = parseDate(operation.endDate(), "门票配置缺少结束日期");
            validateRange(start, end);
        }
        DomainMatch match = scanTicket(
                target, trimToNull(operation.productName()), trimToNull(operation.skuName()), start, end,
                operation.weekdays(), action, operation);
        if (match.candidates().isEmpty()) {
            throw parseFailed("未找到名称包含「" + target + "」的票务商品或票种，请检查名称" + nearMissHint(match.nearMisses()));
        }
        return toResolution(match.candidates(), ticketItemValue(operation, action, start, end));
    }

    private DomainMatch scanTicket(
            String target,
            String productHint,
            String skuHint,
            LocalDate start,
            LocalDate end,
            List<Integer> weekdays,
            String action,
            KimiPriceChangeParse.KimiPriceChangeOperation operation
    ) {
        List<ResolvedCandidate> candidates = new ArrayList<>();
        List<NearMiss> nearMisses = new ArrayList<>();
        List<TicketProductView> products = ticketAdminRepository.findProducts(null, null, null, null, 1, 200).list();
        for (TicketProductView product : products) {
            if (equalsExact(product.productCode(), target)
                    || equalsExact(product.productCode(), productHint)
                    || equalsExact(product.productCode(), skuHint)) {
                for (TicketProductView.SkuRule sku : safeList(product.skuRules())) {
                    if (skuHint == null || skuHint.equals(product.productCode()) || nameMatches(sku.name(), skuHint)) {
                        candidates.add(ticketCandidate(product, sku, start, end, weekdays, action, operation));
                    }
                }
                if (candidates.isEmpty()) {
                    for (TicketProductView.SkuRule sku : safeList(product.skuRules())) {
                        candidates.add(ticketCandidate(product, sku, start, end, weekdays, action, operation));
                    }
                }
            }
        }
        if (!candidates.isEmpty()) {
            return new DomainMatch(candidates, List.of());
        }
        for (TicketProductView product : products) {
            if (productHint != null && !nameMatches(product.title(), productHint) && !nameMatches(product.productCode(), productHint)) {
                continue;
            }
            boolean productMatched = productHint != null
                    || nameMatches(product.title(), target)
                    || nameMatches(product.subtitle(), target)
                    || nameMatches(product.productCode(), target);
            boolean skuHintMatchesProduct = skuHint != null
                    && (nameMatches(product.title(), skuHint) || nameMatches(product.productCode(), skuHint));
            int sizeBefore = candidates.size();
            double bestScore = Math.max(
                    AdminAiNameMatcher.similarity(product.title(), target),
                    AdminAiNameMatcher.similarity(product.subtitle(), target)
            );
            for (TicketProductView.SkuRule sku : safeList(product.skuRules())) {
                if (nameMatches(sku.name(), target)
                        || (skuHint != null && nameMatches(sku.name(), skuHint))
                        || (productMatched && (skuHint == null || skuHintMatchesProduct))) {
                    candidates.add(ticketCandidate(product, sku, start, end, weekdays, action, operation));
                }
                bestScore = Math.max(bestScore, AdminAiNameMatcher.similarity(sku.name(), target));
            }
            if (candidates.size() == sizeBefore) {
                collectNearMiss(nearMisses, bestScore, product.title() + "(编码" + product.productCode() + ")");
            }
        }
        return new DomainMatch(candidates, nearMisses);
    }

    private ResolvedCandidate ticketCandidate(
            TicketProductView product,
            TicketProductView.SkuRule sku,
            LocalDate start,
            LocalDate end,
            List<Integer> weekdays,
            String action,
            KimiPriceChangeParse.KimiPriceChangeOperation operation
    ) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("productCode", product.productCode());
        detail.put("productTitle", product.title());
        detail.put("skuId", sku.id());
        detail.put("skuName", sku.name());
        detail.put("skuMarketPriceCent", sku.marketPrice());
        detail.put("skuMaxQuantityPerOrder", sku.maxQuantity());
        if (start != null) {
            detail.put("startDate", start.toString());
            detail.put("endDate", end.toString());
        }
        if (weekdays != null && !weekdays.isEmpty()) {
            detail.put("weekdays", weekdays);
        }
        Long currentPriceCent = null;
        String currentText = null;
        if (start != null) {
            TicketInventoryDayView day = currentTicketDay(product.productCode(), sku.id(), start, end);
            if (day != null) {
                if ("SET_PRICE".equals(action) || "COPY_PRICE".equals(action)) {
                    currentPriceCent = day.price();
                }
                currentText = switch (action) {
                    case "SET_PRICE" -> fenToYuan(day.price()) + " 元";
                    case "SET_STOCK" -> "库存 " + day.totalStock();
                    case "SET_SALE_STATUS" -> ticketSaleStatusText(day.saleStatus());
                    case "COPY_PRICE" -> ticketCopyCurrentText(product.productCode(), sku.id(), operation);
                    default -> null;
                };
            }
            if ("COPY_PRICE".equals(action)) {
                detail.put("dailyPrices", ticketDailyPrices(product.productCode(), sku.id(), start, end, weekdays, operation));
            }
        } else {
            if ("SET_MARKET_PRICE".equals(action)) {
                currentPriceCent = sku.marketPrice();
                currentText = sku.marketPrice() == null ? null : fenToYuan(sku.marketPrice()) + " 元";
            } else if ("SET_PURCHASE_LIMIT".equals(action)) {
                currentText = "每人限 " + sku.maxQuantity() + " 张";
            }
        }
        String itemLabel = product.title() + "/" + sku.name() + "(SKU:" + sku.id() + ")"
                + (start == null ? "" : " " + dateRangeText(start, end));
        return new ResolvedCandidate(
                "TICKET",
                product.productCode() + "|" + sku.id(),
                product.title() + "(编码" + product.productCode() + ")/" + sku.name(),
                itemLabel,
                currentPriceCent,
                currentText,
                detail
        );
    }

    private String ticketCopyCurrentText(String productCode, String skuId, KimiPriceChangeParse.KimiPriceChangeOperation operation) {
        LocalDate copyStart = parseDate(operation.copyFromStartDate(), "复制价格缺少源日期");
        TicketInventoryDayView sourceDay = currentTicketDay(productCode, skuId, copyStart, copyStart);
        return sourceDay == null ? null : "源 " + copyStart + " 售价 " + fenToYuan(sourceDay.price()) + " 元";
    }

    private Map<String, Long> ticketDailyPrices(
            String productCode,
            String skuId,
            LocalDate start,
            LocalDate end,
            List<Integer> weekdays,
            KimiPriceChangeParse.KimiPriceChangeOperation operation
    ) {
        LocalDate copyStart = parseDate(operation.copyFromStartDate(), "复制价格缺少源日期");
        LocalDate copyEnd = trimToNull(operation.copyFromEndDate()) == null
                ? copyStart
                : parseDate(operation.copyFromEndDate(), "复制价格缺少源结束日期");
        validateRange(copyStart, copyEnd);
        Map<String, Long> sourcePrices = new LinkedHashMap<>();
        for (TicketInventoryDayView day : ticketAdminRepository.findInventoryDays(
                productCode, skuId, copyStart.toString(), copyEnd.toString(), null, null, 1, 370).list()) {
            sourcePrices.put(day.date(), day.price());
        }
        boolean uniform = copyStart.equals(copyEnd);
        long sourceDays = copyEnd.toEpochDay() - copyStart.toEpochDay() + 1;
        long targetDays = end.toEpochDay() - start.toEpochDay() + 1;
        if (!uniform && sourceDays != targetDays) {
            throw parseFailed("复制价格的源区间与目标区间天数不一致，请调整日期");
        }
        Map<String, Long> dailyPrices = new LinkedHashMap<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            if (weekdays == null || weekdays.isEmpty() || weekdays.contains(cursor.getDayOfWeek().getValue())) {
                LocalDate sourceDate = uniform ? copyStart : copyStart.plusDays(cursor.toEpochDay() - start.toEpochDay());
                Long price = sourcePrices.get(sourceDate.toString());
                if (price != null) {
                    dailyPrices.put(cursor.toString(), price);
                }
            }
            cursor = cursor.plusDays(1);
        }
        if (dailyPrices.isEmpty()) {
            throw parseFailed("源日期没有可复制的库存日价格");
        }
        return dailyPrices;
    }

    private Resolution resolveHotel(KimiPriceChangeParse.KimiPriceChangeOperation operation, String action) {
        String roomHint = requireTarget(operation.roomTypeName() != null ? operation.roomTypeName() : operation.targetName());
        LocalDate start = parseDate(operation.startDate(), "酒店配置缺少开始日期");
        LocalDate end = parseDate(operation.endDate(), "酒店配置缺少结束日期");
        validateRange(start, end);
        DomainMatch match = scanHotel(
                roomHint, trimToNull(operation.hotelName()), trimToNull(operation.ratePlanName()), start, end,
                operation.weekdays(), action, operation);
        if (match.candidates().isEmpty()) {
            throw parseFailed("未找到名称包含「" + roomHint + "」的酒店房型或价格计划，请检查名称" + nearMissHint(match.nearMisses()));
        }
        return toResolution(match.candidates(), hotelItemValue(operation, action));
    }

    private DomainMatch scanHotel(
            String roomHint,
            String hotelHint,
            String ratePlanHint,
            LocalDate start,
            LocalDate end,
            List<Integer> weekdays,
            String action,
            KimiPriceChangeParse.KimiPriceChangeOperation operation
    ) {
        Map<String, String> hotelNames = hotelNameMap();
        Set<String> hintedHotelIds = hotelHint == null
                ? null
                : hotelNames.entrySet().stream()
                        .filter(entry -> nameMatches(entry.getValue(), hotelHint))
                        .map(Map.Entry::getKey)
                        .collect(Collectors.toSet());
        List<HotelRoomView> rooms = new ArrayList<>();
        List<NearMiss> nearMisses = new ArrayList<>();
        for (HotelRoomView room : hotelAdminRepository.findRooms(null, null, null, 1, 200).list()) {
            if (hintedHotelIds != null && !hintedHotelIds.contains(room.hotelId())) {
                continue;
            }
            String hotelName = hotelNames.getOrDefault(room.hotelId(), room.hotelId());
            double bestScore = Math.max(
                    AdminAiNameMatcher.similarity(room.titleTemplate(), roomHint),
                    AdminAiNameMatcher.similarity(hotelName, roomHint)
            );
            if (nameMatches(room.titleTemplate(), roomHint)
                    || nameMatches(room.roomTypeId(), roomHint)
                    || nameMatches(hotelName, roomHint)) {
                rooms.add(room);
            } else {
                collectNearMiss(nearMisses, bestScore, room.titleTemplate() + "(房型ID:" + room.roomTypeId() + ")");
            }
        }
        if (rooms.isEmpty()) {
            return new DomainMatch(List.of(), nearMisses);
        }
        List<ResolvedCandidate> candidates = new ArrayList<>();
        for (HotelRoomView room : rooms) {
            List<HotelSharedRecords.RatePlan> ratePlans = safeList(room.ratePlans());
            List<HotelSharedRecords.RatePlan> matchedPlans = ratePlanHint == null
                    ? ratePlans
                    : ratePlans.stream().filter(plan -> nameMatches(plan.title(), ratePlanHint)).toList();
            if (ratePlanHint != null && matchedPlans.isEmpty()) {
                if (rooms.size() == 1) {
                    throw parseFailed("房型「" + room.titleTemplate() + "」下未唯一匹配价格计划「" + ratePlanHint + "」");
                }
                continue;
            }
            String hotelName = hotelNames.getOrDefault(room.hotelId(), room.hotelId());
            if (matchedPlans.isEmpty()) {
                candidates.add(hotelCandidate(room, null, hotelName, start, end, weekdays, action, operation));
                continue;
            }
            for (HotelSharedRecords.RatePlan plan : matchedPlans) {
                candidates.add(hotelCandidate(room, plan, hotelName, start, end, weekdays, action, operation));
            }
        }
        return new DomainMatch(candidates, nearMisses);
    }

    private ResolvedCandidate hotelCandidate(
            HotelRoomView room,
            HotelSharedRecords.RatePlan plan,
            String hotelName,
            LocalDate start,
            LocalDate end,
            List<Integer> weekdays,
            String action,
            KimiPriceChangeParse.KimiPriceChangeOperation operation
    ) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("hotelId", room.hotelId());
        detail.put("hotelName", hotelName);
        detail.put("roomTypeId", room.roomTypeId());
        detail.put("roomTypeTitle", room.titleTemplate());
        detail.put("ratePlanId", plan == null ? "" : plan.ratePlanId());
        detail.put("ratePlanTitle", plan == null ? null : plan.title());
        detail.put("startDate", start.toString());
        detail.put("endDate", end.toString());
        if (weekdays != null && !weekdays.isEmpty()) {
            detail.put("weekdays", weekdays);
        }
        String ratePlanId = plan == null ? null : plan.ratePlanId();
        Long currentPriceCent = null;
        String currentText = null;
        HotelInventoryDayView day = currentHotelDay(room.hotelId(), room.roomTypeId(), ratePlanId, start, end);
        if (day != null) {
            if ("SET_PRICE".equals(action) || "COPY_PRICE".equals(action)) {
                currentPriceCent = day.price();
            }
            currentText = switch (action) {
                case "SET_PRICE" -> fenToYuan(day.price()) + " 元";
                case "SET_MARKET_PRICE" -> day.marketPrice() == null ? null : fenToYuan(day.marketPrice()) + " 元";
                case "SET_STOCK" -> "库存 " + day.totalStock();
                case "SET_SALE_STATUS" -> hotelSaleStatusText(day);
                case "SET_HOTEL_RULES" -> losText(day.minLos(), day.maxLos());
                case "COPY_PRICE" -> hotelCopyCurrentText(room.hotelId(), room.roomTypeId(), ratePlanId, operation);
                default -> null;
            };
        }
        if ("COPY_PRICE".equals(action)) {
            detail.put("dailyPrices", hotelDailyPrices(room.hotelId(), room.roomTypeId(), ratePlanId, start, end, weekdays, operation));
        }
        String planText = plan == null ? "无价格计划" : plan.title();
        return new ResolvedCandidate(
                "HOTEL",
                room.hotelId() + "|" + room.roomTypeId() + "|" + (plan == null ? "" : plan.ratePlanId()),
                hotelName + "/" + room.titleTemplate() + "(" + planText + ")",
                hotelName + "/" + room.titleTemplate() + "(" + planText + ") " + dateRangeText(start, end),
                currentPriceCent,
                currentText,
                detail
        );
    }

    private String hotelCopyCurrentText(
            String hotelId,
            String roomTypeId,
            String ratePlanId,
            KimiPriceChangeParse.KimiPriceChangeOperation operation
    ) {
        LocalDate copyStart = parseDate(operation.copyFromStartDate(), "复制价格缺少源日期");
        HotelInventoryDayView sourceDay = currentHotelDay(hotelId, roomTypeId, ratePlanId, copyStart, copyStart);
        return sourceDay == null ? null : "源 " + copyStart + " 房价 " + fenToYuan(sourceDay.price()) + " 元";
    }

    private Map<String, Long> hotelDailyPrices(
            String hotelId,
            String roomTypeId,
            String ratePlanId,
            LocalDate start,
            LocalDate end,
            List<Integer> weekdays,
            KimiPriceChangeParse.KimiPriceChangeOperation operation
    ) {
        LocalDate copyStart = parseDate(operation.copyFromStartDate(), "复制价格缺少源日期");
        LocalDate copyEnd = trimToNull(operation.copyFromEndDate()) == null
                ? copyStart
                : parseDate(operation.copyFromEndDate(), "复制价格缺少源结束日期");
        validateRange(copyStart, copyEnd);
        Map<String, Long> sourcePrices = new LinkedHashMap<>();
        for (HotelInventoryDayView day : hotelAdminRepository.findInventoryDays(
                hotelId, roomTypeId, ratePlanId, copyStart.toString(), copyEnd.toString(), null, 1, 370).list()) {
            sourcePrices.put(day.date(), day.price());
        }
        boolean uniform = copyStart.equals(copyEnd);
        long sourceDays = copyEnd.toEpochDay() - copyStart.toEpochDay() + 1;
        long targetDays = end.toEpochDay() - start.toEpochDay() + 1;
        if (!uniform && sourceDays != targetDays) {
            throw parseFailed("复制价格的源区间与目标区间天数不一致，请调整日期");
        }
        Map<String, Long> dailyPrices = new LinkedHashMap<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            if (weekdays == null || weekdays.isEmpty() || weekdays.contains(cursor.getDayOfWeek().getValue())) {
                LocalDate sourceDate = uniform ? copyStart : copyStart.plusDays(cursor.toEpochDay() - start.toEpochDay());
                Long price = sourcePrices.get(sourceDate.toString());
                if (price != null) {
                    dailyPrices.put(cursor.toString(), price);
                }
            }
            cursor = cursor.plusDays(1);
        }
        if (dailyPrices.isEmpty()) {
            throw parseFailed("源日期没有可复制的房态日价格");
        }
        return dailyPrices;
    }

    private Resolution resolveMall(KimiPriceChangeParse.KimiPriceChangeOperation operation, String action) {
        String target = requireTarget(operation.targetName());
        DomainMatch match = scanMall(target, trimToNull(operation.skuName()), action);
        if (match.candidates().isEmpty()) {
            throw parseFailed("未找到名称包含「" + target + "」的商城商品或规格，请检查名称" + nearMissHint(match.nearMisses()));
        }
        return toResolution(match.candidates(), mallItemValue(operation, action));
    }

    private DomainMatch scanMall(String target, String skuHint, String action) {
        List<ResolvedCandidate> candidates = new ArrayList<>();
        List<NearMiss> nearMisses = new ArrayList<>();
        List<MallAdminRecords.ProductView> products = mallAdminRepository.findProducts(
                null, null, null, null, null, null, null, null, null, null, null, null, 1, 200).list();
        for (MallAdminRecords.ProductView product : products) {
            if (equalsExact(product.productCode(), target) || equalsExact(product.spuId(), target)
                    || equalsExact(product.productCode(), skuHint) || equalsExact(product.spuId(), skuHint)) {
                for (MallAdminRecords.Sku sku : safeList(product.skus())) {
                    if (skuHint == null || skuHint.equals(product.productCode()) || skuHint.equals(product.spuId())
                            || nameMatches(sku.skuText(), skuHint) || nameMatches(sku.skuCode(), skuHint)) {
                        candidates.add(mallCandidate(product, sku, action));
                    }
                }
                if (candidates.isEmpty()) {
                    for (MallAdminRecords.Sku sku : safeList(product.skus())) {
                        candidates.add(mallCandidate(product, sku, action));
                    }
                }
            }
        }
        if (!candidates.isEmpty()) {
            return new DomainMatch(candidates, List.of());
        }
        for (MallAdminRecords.ProductView product : products) {
            boolean productMatched = nameMatches(product.title(), target) || nameMatches(product.productCode(), target);
            List<MallAdminRecords.Sku> skus = safeList(product.skus());
            int sizeBefore = candidates.size();
            double bestScore = AdminAiNameMatcher.similarity(product.title(), target);
            for (MallAdminRecords.Sku sku : skus) {
                boolean skuMatched = skuHint != null
                        ? nameMatches(sku.skuText(), skuHint) || nameMatches(sku.skuCode(), skuHint)
                        : productMatched && (skus.size() == 1 || nameMatches(sku.skuText(), target) || nameMatches(sku.skuCode(), target));
                if (skuMatched) {
                    candidates.add(mallCandidate(product, sku, action));
                }
                bestScore = Math.max(bestScore, AdminAiNameMatcher.similarity(sku.skuText(), target));
            }
            if (productMatched && skuHint == null && candidates.size() == sizeBefore) {
                for (MallAdminRecords.Sku sku : skus) {
                    candidates.add(mallCandidate(product, sku, action));
                }
            }
            if (candidates.size() == sizeBefore) {
                collectNearMiss(nearMisses, bestScore, product.title() + "(编码" + product.productCode() + ")");
            }
        }
        return new DomainMatch(candidates, nearMisses);
    }

    private ResolvedCandidate mallCandidate(MallAdminRecords.ProductView product, MallAdminRecords.Sku sku, String action) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("productId", product.spuId());
        detail.put("productCode", product.productCode());
        detail.put("productTitle", product.title());
        detail.put("skuId", sku.skuId());
        detail.put("skuCode", sku.skuCode());
        detail.put("skuText", sku.skuText());
        Long currentPriceCent = switch (action) {
            case "SET_PRICE" -> sku.price();
            case "SET_MARKET_PRICE" -> sku.marketPrice();
            default -> null;
        };
        String currentText = switch (action) {
            case "SET_PRICE" -> fenToYuan(sku.price()) + " 元";
            case "SET_MARKET_PRICE" -> sku.marketPrice() == null ? null : fenToYuan(sku.marketPrice()) + " 元";
            case "SET_STOCK" -> "库存 " + sku.stock();
            case "SET_SALE_STATUS" -> mallSaleStatusText(sku.saleStatus());
            case "SET_FREIGHT" -> product.shippingRule() == null
                    ? null
                    : "运费 " + fenToYuan(product.shippingRule().freightAmount()) + " 元";
            default -> null;
        };
        String label = product.title() + "/" + sku.skuText() + "(SKU:" + sku.skuId() + ")";
        return new ResolvedCandidate(
                "MALL", product.spuId() + "|" + sku.skuId(), label, label, currentPriceCent, currentText, detail);
    }

    private Resolution toResolution(List<ResolvedCandidate> candidates, ItemValue value) {
        if (candidates.size() == 1) {
            return new Resolution(toItem(candidates.get(0), value), candidates, value);
        }
        return new Resolution(null, candidates.stream().limit(MAX_AMBIGUOUS_CANDIDATES).toList(), value);
    }

    private AiConfigRecords.DraftItemView toItem(ResolvedCandidate candidate, ItemValue value) {
        Map<String, Object> detail = new LinkedHashMap<>(candidate.detail());
        detail.putAll(value.extraDetail());
        return new AiConfigRecords.DraftItemView(
                value.action(),
                value.actionLabel(),
                candidate.currentText(),
                value.valueText(),
                candidate.currentPriceCent(),
                value.priceCent(),
                candidate.domain(),
                candidate.itemLabel(),
                detail
        );
    }

    private ItemValue ticketItemValue(
            KimiPriceChangeParse.KimiPriceChangeOperation operation,
            String action,
            LocalDate start,
            LocalDate end
    ) {
        return switch (action) {
            case "SET_PRICE" -> priceItemValue(action, "调整售价", operation.priceYuan());
            case "SET_MARKET_PRICE" -> priceItemValue(action, "调整划线价", operation.priceYuan());
            case "SET_STOCK" -> stockItemValue(action, operation);
            case "SET_SALE_STATUS" -> saleStatusItemValue(action, operation.saleStatus());
            case "SET_PURCHASE_LIMIT" -> {
                int limit = requireQuantity(operation.maxQuantityPerOrder(), "每人限购张数", 1);
                yield new ItemValue(action, "调整限购", "每人限 " + limit + " 张", null,
                        Map.of("maxQuantityPerOrder", limit));
            }
            case "COPY_PRICE" -> new ItemValue(action, "复制价格", copyValueText(operation), null, Map.of());
            default -> throw parseFailed("门票不支持 " + action + " 操作");
        };
    }

    private ItemValue hotelItemValue(KimiPriceChangeParse.KimiPriceChangeOperation operation, String action) {
        return switch (action) {
            case "SET_PRICE" -> priceItemValue(action, "调整售价", operation.priceYuan());
            case "SET_MARKET_PRICE" -> priceItemValue(action, "调整划线价", operation.priceYuan());
            case "SET_STOCK" -> stockItemValue(action, operation);
            case "SET_SALE_STATUS" -> saleStatusItemValue(action, operation.saleStatus());
            case "SET_HOTEL_RULES" -> {
                if (operation.minLos() == null && operation.maxLos() == null) {
                    throw parseFailed("连住限制缺少最少或最多连住晚数");
                }
                if (operation.minLos() != null && operation.maxLos() != null && operation.maxLos() < operation.minLos()) {
                    throw parseFailed("最多连住晚数不能小于最少连住晚数");
                }
                Map<String, Object> extra = new LinkedHashMap<>();
                extra.put("minLos", operation.minLos());
                extra.put("maxLos", operation.maxLos());
                yield new ItemValue(action, "设置连住限制", losText(operation.minLos(), operation.maxLos()), null, extra);
            }
            case "COPY_PRICE" -> new ItemValue(action, "复制价格", copyValueText(operation), null, Map.of());
            default -> throw parseFailed("酒店不支持 " + action + " 操作");
        };
    }

    private ItemValue mallItemValue(KimiPriceChangeParse.KimiPriceChangeOperation operation, String action) {
        return switch (action) {
            case "SET_PRICE" -> priceItemValue(action, "调整售价", operation.priceYuan());
            case "SET_MARKET_PRICE" -> priceItemValue(action, "调整划线价", operation.priceYuan());
            case "SET_STOCK" -> stockItemValue(action, operation);
            case "SET_SALE_STATUS" -> saleStatusItemValue(action, operation.saleStatus());
            case "SET_FREIGHT" -> {
                long freightCent = toNonNegativeCent(operation.freightYuan(), "运费金额");
                yield new ItemValue(action, "调整运费", "运费 " + fenToYuan(freightCent) + " 元", null,
                        Map.of("freightCent", freightCent));
            }
            default -> throw parseFailed("商城不支持 " + action + " 操作");
        };
    }

    private ItemValue priceItemValue(String action, String actionLabel, java.math.BigDecimal priceYuan) {
        long priceCent = toPriceCent(priceYuan);
        return new ItemValue(action, actionLabel, fenToYuan(priceCent) + " 元", priceCent, Map.of());
    }

    private ItemValue stockItemValue(String action, KimiPriceChangeParse.KimiPriceChangeOperation operation) {
        int stock = requireQuantity(operation.stockQuantity(), "目标库存", 0);
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("stockQuantity", stock);
        StringBuilder text = new StringBuilder("库存 ").append(stock);
        if (operation.safetyStockQuantity() != null) {
            extra.put("safetyStockQuantity", operation.safetyStockQuantity());
            text.append("，安全库存 ").append(operation.safetyStockQuantity());
        }
        return new ItemValue(action, "调整库存", text.toString(), null, extra);
    }

    private ItemValue saleStatusItemValue(String action, String saleStatus) {
        String normalized = requireSaleStatus(saleStatus);
        String text = "ON_SALE".equals(normalized) ? "恢复售卖" : "停售";
        return new ItemValue(action, text, text, null, Map.of("saleStatus", normalized));
    }

    private String copyValueText(KimiPriceChangeParse.KimiPriceChangeOperation operation) {
        String copyStart = requireTarget(operation.copyFromStartDate());
        String copyEnd = trimToNull(operation.copyFromEndDate());
        return "复制 " + copyStart + (copyEnd == null || copyEnd.equals(copyStart) ? "" : "~" + copyEnd) + " 的价格";
    }

    private AiConfigRecords.AmbiguousDraftResult ambiguousResult(
            String instruction,
            String summary,
            KimiPriceChangeParse.KimiPriceChangeOperation operation,
            List<ResolvedCandidate> candidates
    ) {
        String domain = operation.domain() == null ? "" : operation.domain().toUpperCase();
        String message = switch (domain) {
            case "TICKET" -> "找到多个匹配的票种，请选择要调整的对象";
            case "HOTEL" -> "找到多个匹配的房型或价格计划，请选择要调整的对象";
            default -> "找到多个匹配的商城规格，请选择要调整的对象";
        };
        return new AiConfigRecords.AmbiguousDraftResult(
                "AMBIGUOUS",
                instruction,
                trimToNull(summary),
                new AiConfigRecords.AmbiguityView(
                        message,
                        operation,
                        candidates.stream()
                                .map(candidate -> new AiConfigRecords.AmbiguousCandidateView(
                                        candidate.key(), candidate.label(), candidate.currentPriceCent(), candidate.detail()))
                                .toList()
                )
        );
    }

    private AiConfigRecords.AnswerResult answerQuery(String instruction, KimiPriceChangeParse parse) {
        String target = trimToNull(parse.queryTargetName());
        LocalDate queryDate = parseQueryDate(parse.queryDate());
        if (parse.soldOutQuery()) {
            return soldOutAnswer(instruction, parse, target);
        }
        if (target == null) {
            return new AiConfigRecords.AnswerResult("ANSWER", instruction, overviewAnswer());
        }
        DomainMatch ticket = scanTicket(target, null, null, queryDate, queryDate, null, "SET_PRICE", null);
        DomainMatch hotel = scanHotel(target, null, null, queryDate, queryDate, null, "SET_PRICE", null);
        DomainMatch mall = scanMall(target, null, "SET_PRICE");
        int total = ticket.candidates().size() + hotel.candidates().size() + mall.candidates().size();
        if (total == 0) {
            List<NearMiss> nearMisses = new ArrayList<>();
            nearMisses.addAll(ticket.nearMisses());
            nearMisses.addAll(hotel.nearMisses());
            nearMisses.addAll(mall.nearMisses());
            String hint = nearMissHint(nearMisses);
            return new AiConfigRecords.AnswerResult("ANSWER", instruction,
                    "没有找到名称包含「" + target + "」的商品、票种或房型"
                            + (hint.isEmpty() ? "，请到对应控制台核对准确名称后重试" : hint));
        }
        String dayText = queryDate.equals(LocalDate.now()) ? "今天" : queryDate.toString();
        List<String> parts = new ArrayList<>();
        for (ResolvedCandidate candidate : ticket.candidates()) {
            parts.add("编码 " + candidate.detail().get("productCode") + "（票种：" + candidate.detail().get("skuName")
                    + "，" + priceText(dayText, candidate.currentPriceCent()) + "）");
        }
        for (ResolvedCandidate candidate : hotel.candidates()) {
            Object ratePlanTitle = candidate.detail().get("ratePlanTitle");
            parts.add(String.valueOf(candidate.detail().get("hotelName")) + candidate.detail().get("roomTypeTitle")
                    + "（计划：" + (ratePlanTitle == null ? "无价格计划" : ratePlanTitle)
                    + "，" + priceText(dayText, candidate.currentPriceCent()) + "）");
        }
        for (ResolvedCandidate candidate : mall.candidates()) {
            parts.add(String.valueOf(candidate.detail().get("productTitle")) + "（规格：" + candidate.detail().get("skuText")
                    + "，售价 " + fenToYuan(candidate.currentPriceCent()) + " 元）");
        }
        return new AiConfigRecords.AnswerResult("ANSWER", instruction,
                "目录中有 " + total + " 个" + target + "：" + String.join("、", parts) + "。");
    }

    private AiConfigRecords.AnswerResult soldOutAnswer(String instruction, KimiPriceChangeParse parse, String target) {
        if (target == null) {
            return new AiConfigRecords.AnswerResult("ANSWER", instruction,
                    "请说明要查询售罄的对象，例如「十一哪天夜公园票卖完了」。");
        }
        LocalDate start = parseQueryDate(parse.queryStartDate());
        LocalDate end = parseQueryDate(parse.queryEndDate());
        if (trimToNull(parse.queryStartDate()) == null && trimToNull(parse.queryEndDate()) == null) {
            end = start;
        }
        validateRange(start, end);
        DomainMatch ticket = scanTicket(target, null, null, start, end, null, "SET_PRICE", null);
        DomainMatch hotel = scanHotel(target, null, null, start, end, null, "SET_PRICE", null);
        List<ResolvedCandidate> candidates = new ArrayList<>();
        candidates.addAll(ticket.candidates());
        candidates.addAll(hotel.candidates());
        if (candidates.isEmpty()) {
            List<NearMiss> nearMisses = new ArrayList<>();
            nearMisses.addAll(ticket.nearMisses());
            nearMisses.addAll(hotel.nearMisses());
            String hint = nearMissHint(nearMisses);
            return new AiConfigRecords.AnswerResult("ANSWER", instruction,
                    "没有找到名称包含「" + target + "」的门票或房型"
                            + (hint.isEmpty() ? "，请到对应控制台核对准确名称后重试" : hint));
        }
        String rangeText = dateRangeText(start, end);
        List<String> parts = new ArrayList<>();
        for (ResolvedCandidate candidate : candidates.stream().limit(MAX_AMBIGUOUS_CANDIDATES).toList()) {
            parts.add(soldOutPart(candidate, start, end, rangeText));
        }
        return new AiConfigRecords.AnswerResult("ANSWER", instruction, String.join("；", parts) + "。");
    }

    private String soldOutPart(ResolvedCandidate candidate, LocalDate start, LocalDate end, String rangeText) {
        List<String> soldOutDays = new ArrayList<>();
        int minAvailable = Integer.MAX_VALUE;
        if ("TICKET".equals(candidate.domain())) {
            for (TicketInventoryDayView day : ticketAdminRepository.findInventoryDays(
                    String.valueOf(candidate.detail().get("productCode")),
                    String.valueOf(candidate.detail().get("skuId")),
                    start.toString(), end.toString(), null, null, 1, 370).list()) {
                if (day.availableStock() <= 0 || "soldOut".equals(day.saleStatus())) {
                    soldOutDays.add(day.date().substring(5));
                } else {
                    minAvailable = Math.min(minAvailable, day.availableStock());
                }
            }
        } else {
            Object ratePlanId = candidate.detail().get("ratePlanId");
            for (HotelInventoryDayView day : hotelAdminRepository.findInventoryDays(
                    String.valueOf(candidate.detail().get("hotelId")),
                    String.valueOf(candidate.detail().get("roomTypeId")),
                    ratePlanId == null || String.valueOf(ratePlanId).isBlank() ? null : String.valueOf(ratePlanId),
                    start.toString(), end.toString(), null, 1, 370).list()) {
                if (day.availableStock() <= 0 || day.stopSell()) {
                    soldOutDays.add(day.date().substring(5));
                } else {
                    minAvailable = Math.min(minAvailable, day.availableStock());
                }
            }
        }
        String unit = "TICKET".equals(candidate.domain()) ? " 张" : " 间";
        String leftText = minAvailable == Integer.MAX_VALUE ? "无可售日期" : "最低余量 " + minAvailable + unit;
        if (soldOutDays.isEmpty()) {
            return candidate.label() + " " + rangeText + " 期间没有售罄日期，均有票（" + leftText + "）";
        }
        return candidate.label() + " " + rangeText + " 期间：" + String.join("、", soldOutDays)
                + " 已售罄，其余日期有票（" + leftText + "）";
    }

    private String priceText(String dayText, Long currentPriceCent) {
        return currentPriceCent == null ? dayText + "未维护价格" : dayText + "售价 " + fenToYuan(currentPriceCent) + " 元";
    }

    private String overviewAnswer() {
        long ticketCount = ticketAdminRepository.findProducts(null, null, null, null, 1, 1).total();
        long roomCount = hotelAdminRepository.findRooms(null, null, null, 1, 1).total();
        long mallCount = mallAdminRepository.findProducts(
                null, null, null, null, null, null, null, null, null, null, null, null, 1, 1).total();
        return "目录中有门票商品 " + ticketCount + " 个、酒店房型 " + roomCount + " 个、商城商品 " + mallCount
                + " 个，请说明想查询的对象。";
    }

    private LocalDate parseQueryDate(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(normalized);
        } catch (DateTimeParseException exception) {
            return LocalDate.now();
        }
    }

    private void validateImage(String imageBase64) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(imageBase64);
        } catch (IllegalArgumentException exception) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", "图片无法识别，请重新上传");
        }
        if (decoded.length > MAX_IMAGE_BYTES) {
            throw new BizException("ADMIN_AI_IMAGE_TOO_LARGE", "图片超过 5MB 限制，请压缩后重新上传");
        }
    }

    private String normalizeImageMediaType(String imageMediaType) {
        if (imageMediaType == null) {
            return "image/jpeg";
        }
        if (!IMAGE_MEDIA_TYPES.contains(imageMediaType)) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", "图片格式仅支持 png、jpeg、webp");
        }
        return imageMediaType;
    }

    private void applyItem(AiConfigRecords.DraftItemView item, String operator) {
        String action = item.action() == null ? "SET_PRICE" : item.action();
        switch (action) {
            case "SET_PRICE" -> applySetPrice(item, operator);
            case "SET_MARKET_PRICE" -> applySetMarketPrice(item, operator);
            case "SET_STOCK" -> applySetStock(item, operator);
            case "SET_SALE_STATUS" -> applySetSaleStatus(item, operator);
            case "SET_HOTEL_RULES" -> applyHotelRules(item, operator);
            case "SET_FREIGHT" -> applyMallFreight(item, operator);
            case "SET_PURCHASE_LIMIT" -> applyTicketPurchaseLimit(item, operator);
            case "COPY_PRICE" -> applyCopyPrice(item, operator);
            default -> throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "未知的操作类型 " + action);
        }
    }

    private void applySetPrice(AiConfigRecords.DraftItemView item, String operator) {
        switch (item.domain()) {
            case "TICKET" -> applyTicketCalendar(item, operator, null, null, null, item.priceCent());
            case "HOTEL" -> applyHotelItem(item, operator);
            case "MALL" -> applyMallItem(item, operator);
            default -> throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "未知的业务域 " + item.domain());
        }
    }

    private void applySetMarketPrice(AiConfigRecords.DraftItemView item, String operator) {
        switch (item.domain()) {
            case "TICKET" -> updateTicketSkuRule(item, operator, sku -> rebuildSkuRule(sku, item.priceCent(), null));
            case "HOTEL" -> applyHotelBatch(item, operator, "keep", null, "set", item.priceCent(),
                    "keep", null, null, null, null, null);
            case "MALL" -> applyMallItem(item, operator);
            default -> throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "未知的业务域 " + item.domain());
        }
    }

    private void applySetStock(AiConfigRecords.DraftItemView item, String operator) {
        Map<String, Object> detail = item.detail();
        Integer stock = integerValue(detail.get("stockQuantity"));
        if (stock == null) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "草稿明细缺少 stockQuantity");
        }
        Integer safetyStock = integerValue(detail.get("safetyStockQuantity"));
        switch (item.domain()) {
            case "TICKET" -> applyTicketCalendar(item, operator, stock, safetyStock, null, null);
            case "HOTEL" -> applyHotelBatch(item, operator, "keep", null, "keep", null,
                    "set", stock, null, null, null, null);
            case "MALL" -> mallAdminService.updateInventory(mallInventoryId(detail), new MallAdminRecords.InventoryUpdateRequest(
                    null, null, null, stock, stock, safetyStock, null, null, null, null, null, null, null, null, operator
            ));
            default -> throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "未知的业务域 " + item.domain());
        }
    }

    private void applySetSaleStatus(AiConfigRecords.DraftItemView item, String operator) {
        String saleStatus = text(item.detail().get("saleStatus"));
        if (saleStatus == null) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "草稿明细缺少 saleStatus");
        }
        boolean onSale = "ON_SALE".equals(saleStatus);
        switch (item.domain()) {
            case "TICKET" -> applyTicketCalendar(item, operator, null, null, onSale ? "onSale" : "closed", null);
            case "HOTEL" -> applyHotelBatch(item, operator, "keep", null, "keep", null,
                    "keep", null, null, !onSale, null, null);
            case "MALL" -> mallAdminService.updateInventory(mallInventoryId(item.detail()),
                    new MallAdminRecords.InventoryUpdateRequest(
                            null, null, null, null, null, null, onSale ? "onSale" : "offSale",
                            null, null, null, null, null, null, null, operator
                    ));
            default -> throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "未知的业务域 " + item.domain());
        }
    }

    private void applyHotelRules(AiConfigRecords.DraftItemView item, String operator) {
        Map<String, Object> detail = item.detail();
        applyHotelBatch(item, operator, "keep", null, "keep", null, "keep", null, null, null,
                integerValue(detail.get("minLos")), integerValue(detail.get("maxLos")));
    }

    private void applyMallFreight(AiConfigRecords.DraftItemView item, String operator) {
        Long freightCent = longValue(item.detail().get("freightCent"));
        if (freightCent == null) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "草稿明细缺少 freightCent");
        }
        mallAdminService.updateInventory(mallInventoryId(item.detail()), new MallAdminRecords.InventoryUpdateRequest(
                null, null, null, null, null, null, null, null, freightCent, null, null, null, null, null, operator
        ));
    }

    private void applyTicketPurchaseLimit(AiConfigRecords.DraftItemView item, String operator) {
        Integer limit = integerValue(item.detail().get("maxQuantityPerOrder"));
        if (limit == null) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "草稿明细缺少 maxQuantityPerOrder");
        }
        updateTicketSkuRule(item, operator, sku -> rebuildSkuRule(sku, null, limit));
    }

    private void applyCopyPrice(AiConfigRecords.DraftItemView item, String operator) {
        Map<String, Long> dailyPrices = dailyPrices(item.detail().get("dailyPrices"));
        if (dailyPrices.isEmpty()) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "草稿明细缺少 dailyPrices");
        }
        if ("TICKET".equals(item.domain())) {
            Map<String, Object> detail = item.detail();
            String productCode = requiredDetail(detail, "productCode");
            String skuId = requiredDetail(detail, "skuId");
            List<TicketInventoryBatchUpdateRequest.Item> items = new ArrayList<>();
            dailyPrices.forEach((date, price) -> items.add(new TicketInventoryBatchUpdateRequest.Item(
                    null, null, null, productCode, skuId, date, null, null,
                    price, null, null, null, null, null, operator
            )));
            applyTicketBatch(items, operator);
            return;
        }
        Map<String, Object> detail = item.detail();
        String ratePlanId = text(detail.get("ratePlanId"));
        dailyPrices.forEach((date, price) -> hotelAdminService.updateInventoryBatch(new HotelInventoryBatchUpdateRequest(
                requiredDetail(detail, "hotelId"),
                List.of(requiredDetail(detail, "roomTypeId")),
                ratePlanId == null ? List.of() : List.of(ratePlanId),
                date,
                date,
                null,
                "set",
                price,
                "keep",
                null,
                "keep",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "AI 智能配置调价",
                operator
        )));
    }

    private void applyTicketCalendar(
            AiConfigRecords.DraftItemView item,
            String operator,
            Integer totalStock,
            Integer safetyStock,
            String saleStatus,
            Long price
    ) {
        Map<String, Object> detail = item.detail();
        String productCode = requiredDetail(detail, "productCode");
        String skuId = requiredDetail(detail, "skuId");
        LocalDate start = parseDate(text(detail.get("startDate")), "草稿缺少开始日期");
        LocalDate end = parseDate(text(detail.get("endDate")), "草稿缺少结束日期");
        List<Integer> weekdays = integers(detail.get("weekdays"));
        List<TicketInventoryBatchUpdateRequest.Item> items = new ArrayList<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            if (weekdays.isEmpty() || weekdays.contains(cursor.getDayOfWeek().getValue())) {
                items.add(new TicketInventoryBatchUpdateRequest.Item(
                        null, null, null, productCode, skuId, cursor.toString(), null, null,
                        price, totalStock, safetyStock, null, saleStatus, null, operator
                ));
            }
            cursor = cursor.plusDays(1);
        }
        if (items.isEmpty()) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "日期范围内没有需要配置的日期");
        }
        applyTicketBatch(items, operator);
    }

    private void applyTicketBatch(List<TicketInventoryBatchUpdateRequest.Item> items, String operator) {
        TicketInventoryBatchUpdateResponse response = ticketAdminService.updateInventoryBatch(
                new TicketInventoryBatchUpdateRequest(items, operator)
        );
        if (!response.failedItems().isEmpty()) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", response.failedItems().get(0).message());
        }
        if (response.updatedCount() == 0) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED",
                    "指定日期没有已生成的库存日历，跳过 " + response.skippedCount() + " 天，请先在库存日历中维护");
        }
    }

    private void applyHotelItem(AiConfigRecords.DraftItemView item, String operator) {
        applyHotelBatch(item, operator, "set", item.priceCent(), "keep", null, "keep", null, null, null, null, null);
    }

    private void applyHotelBatch(
            AiConfigRecords.DraftItemView item,
            String operator,
            String priceMode,
            Long price,
            String marketPriceMode,
            Long marketPrice,
            String stockMode,
            Integer totalStock,
            String saleStatus,
            Boolean stopSell,
            Integer minLos,
            Integer maxLos
    ) {
        Map<String, Object> detail = item.detail();
        String ratePlanId = text(detail.get("ratePlanId"));
        hotelAdminService.updateInventoryBatch(new HotelInventoryBatchUpdateRequest(
                requiredDetail(detail, "hotelId"),
                List.of(requiredDetail(detail, "roomTypeId")),
                ratePlanId == null ? List.of() : List.of(ratePlanId),
                requiredDetail(detail, "startDate"),
                requiredDetail(detail, "endDate"),
                integers(detail.get("weekdays")).isEmpty() ? null : integers(detail.get("weekdays")),
                priceMode,
                price,
                marketPriceMode,
                marketPrice,
                stockMode,
                totalStock,
                saleStatus,
                stopSell,
                null,
                null,
                minLos,
                maxLos,
                "AI 智能配置调价",
                operator
        ));
    }

    private String mallInventoryId(Map<String, Object> detail) {
        return requiredDetail(detail, "productId") + "_" + requiredDetail(detail, "skuId");
    }

    private void updateTicketSkuRule(
            AiConfigRecords.DraftItemView item,
            String operator,
            java.util.function.Function<TicketProductView.SkuRule, TicketProductView.SkuRule> changer
    ) {
        Map<String, Object> detail = item.detail();
        String productCode = requiredDetail(detail, "productCode");
        String skuId = requiredDetail(detail, "skuId");
        TicketProductView product = ticketAdminService.product(productCode);
        List<TicketProductView.SkuRule> skuRules = new ArrayList<>();
        boolean matched = false;
        for (TicketProductView.SkuRule sku : safeList(product.skuRules())) {
            if (skuId.equals(sku.id())) {
                matched = true;
                skuRules.add(changer.apply(sku));
            } else {
                skuRules.add(sku);
            }
        }
        if (!matched) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "票务商品下找不到票种 " + skuId);
        }
        ticketAdminService.updateProduct(productCode, new TicketProductUpsertRequest(
                product.productCode(),
                product.title(),
                product.subtitle(),
                product.productType(),
                product.categorySection(),
                product.classifyName(),
                product.admissionMode(),
                product.capacityMode(),
                product.fulfillmentType(),
                product.realNameRequired(),
                product.requiredFields(),
                product.travelerSlotMode(),
                product.verificationMethods(),
                product.entryMethods(),
                product.usageInstructionHtml(),
                product.cardRule(),
                product.coverImages(),
                product.tags(),
                product.badgeText(),
                product.minPrice(),
                product.maxPrice(),
                product.stockMode(),
                product.saleStartAt(),
                product.saleEndAt(),
                product.dailySaleStartTime(),
                product.dailySaleEndTime(),
                product.visitStartAt(),
                product.visitEndAt(),
                product.blackoutDates(),
                product.entryTimeText(),
                product.entryAddress(),
                product.servicePhone(),
                product.notice(),
                product.refundRule(),
                product.offlineSaleEnabled(),
                product.offlineIssueMode(),
                product.posTerminalScope(),
                product.gateDeviceScope(),
                product.verificationChannels(),
                product.idCardVerificationRequired(),
                product.memberCodeVerificationRequired(),
                product.manualFallbackEnabled(),
                product.addons(),
                skuRules,
                product.publishStatus(),
                product.channels(),
                product.effectiveAt(),
                product.expiredAt(),
                operator
        ));
    }

    private TicketProductView.SkuRule rebuildSkuRule(
            TicketProductView.SkuRule sku,
            Long marketPrice,
            Integer maxQuantity
    ) {
        return new TicketProductView.SkuRule(
                sku.id(),
                sku.productId(),
                sku.variantCode(),
                sku.name(),
                sku.audience(),
                sku.basePrice(),
                marketPrice == null ? sku.marketPrice() : marketPrice,
                sku.minQuantity(),
                maxQuantity == null ? sku.maxQuantity() : maxQuantity,
                sku.travelerSlotMode(),
                sku.travelerRoles(),
                sku.requiredFields(),
                sku.mobileRequired(),
                sku.certificateRequired(),
                sku.qualificationRule(),
                sku.verificationMethod(),
                sku.zhiyoubaoGoodsCode(),
                sku.offlineIdentityRequired(),
                sku.refundRule(),
                sku.packagePersonCount(),
                sku.packageComposition(),
                sku.dayMode()
        );
    }

    private void applyMallItem(AiConfigRecords.DraftItemView item, String operator) {
        Map<String, Object> detail = item.detail();
        String productId = requiredDetail(detail, "productId");
        String skuId = requiredDetail(detail, "skuId");
        MallAdminRecords.ProductView product = mallAdminService.product(productId);
        List<MallAdminRecords.Sku> skus = new ArrayList<>();
        boolean matched = false;
        for (MallAdminRecords.Sku sku : safeList(product.skus())) {
            if (skuId.equals(sku.skuId())) {
                matched = true;
                skus.add(new MallAdminRecords.Sku(
                        sku.skuId(), sku.skuCode(), sku.optionIds(), sku.skuText(), sku.imageUrl(),
                        item.priceCent(), sku.marketPrice(), sku.costPrice(), sku.stock(), sku.totalStock(),
                        sku.soldStock(), sku.lockedStock(), sku.safetyStock(), sku.barcode(), sku.weight(),
                        sku.volumeText(), sku.giftText(), sku.limitPerOrder(), sku.preSaleShipAt(),
                        sku.warehouseId(), sku.channel(), sku.saleStatus()
                ));
            } else {
                skus.add(sku);
            }
        }
        if (!matched) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "商城商品下找不到规格 " + skuId);
        }
        long minPrice = skus.stream().mapToLong(MallAdminRecords.Sku::price).min().orElse(0L);
        long maxPrice = skus.stream().mapToLong(MallAdminRecords.Sku::price).max().orElse(0L);
        Long marketMinPrice = skus.stream().map(MallAdminRecords.Sku::marketPrice)
                .filter(Objects::nonNull).min(Long::compareTo).orElse(null);
        Long marketMaxPrice = skus.stream().map(MallAdminRecords.Sku::marketPrice)
                .filter(Objects::nonNull).max(Long::compareTo).orElse(null);
        mallAdminService.updateProduct(productId, new MallAdminRecords.ProductUpsertRequest(
                product.productCode(),
                product.spuId(),
                product.title(),
                product.subtitle(),
                product.categoryIds(),
                product.brandName(),
                product.characterName(),
                product.merchantId(),
                product.merchantName(),
                product.productType(),
                product.businessScope(),
                product.linkedBizId(),
                product.linkedBizTitle(),
                product.linkedBizRuleText(),
                product.memberLevelCodes(),
                product.pointsPrice(),
                product.shelfStatus(),
                product.healthFlags(),
                product.fulfillmentMethods(),
                product.tags(),
                product.salesText(),
                minPrice,
                maxPrice,
                marketMinPrice,
                marketMaxPrice,
                product.saleStatus(),
                product.saleStartAt(),
                product.saleEndAt(),
                product.mainImageUrl(),
                product.galleryImages(),
                product.detailImages(),
                product.detailHtml(),
                product.shareTitle(),
                product.shareImageUrl(),
                product.servicePhone(),
                product.paramGroups(),
                product.limitPerOrder(),
                product.limitPerMember(),
                product.canRefund(),
                product.canAfterSale(),
                product.afterSaleRule(),
                product.couponIds(),
                product.promotionText(),
                product.recommendProductIds(),
                product.specGroups(),
                skus,
                product.shippingRule(),
                product.ticketProductCodes(),
                product.ticketBundleRules(),
                product.publishStatus(),
                product.channels(),
                product.effectiveAt(),
                product.expiredAt(),
                operator
        ));
    }

    private TicketInventoryDayView currentTicketDay(String productCode, String skuId, LocalDate start, LocalDate end) {
        List<TicketInventoryDayView> days = ticketAdminRepository.findInventoryDays(
                productCode, skuId, start.toString(), end.toString(), null, null, 1, 1
        ).list();
        return days.isEmpty() ? null : days.get(0);
    }

    private HotelInventoryDayView currentHotelDay(String hotelId, String roomTypeId, String ratePlanId, LocalDate start, LocalDate end) {
        List<HotelInventoryDayView> days = hotelAdminRepository.findInventoryDays(
                hotelId, roomTypeId, ratePlanId, start.toString(), end.toString(), null, 1, 1
        ).list();
        return days.isEmpty() ? null : days.get(0);
    }

    private Map<String, String> hotelNameMap() {
        return hotelAdminRepository.findProfiles(null, null, 1, 100).list()
                .stream()
                .collect(Collectors.toMap(HotelProfileView::hotelId, HotelProfileView::hotelName, (left, right) -> left));
    }

    /**
     * 拼接待注入提示词的真实商品目录文本，超长截断尾部并标注省略。
     */
    private String buildCatalogText() {
        StringBuilder catalog = new StringBuilder();
        appendTicketCatalog(catalog);
        appendHotelCatalog(catalog);
        appendMallCatalog(catalog);
        String text = catalog.toString().trim();
        if (text.length() > MAX_CATALOG_LENGTH) {
            return text.substring(0, MAX_CATALOG_LENGTH) + "…（目录过长已省略尾部）";
        }
        return text;
    }

    private void appendTicketCatalog(StringBuilder catalog) {
        List<String> entries = new ArrayList<>();
        for (TicketProductView product : ticketAdminRepository.findProducts(null, null, null, null, 1, 200).list()) {
            String skuNames = safeList(product.skuRules()).stream()
                    .map(TicketProductView.SkuRule::name)
                    .collect(Collectors.joining("、"));
            entries.add(product.title() + "(编码" + product.productCode()
                    + (skuNames.isEmpty() ? "" : "，票种：" + skuNames) + ")");
        }
        if (!entries.isEmpty()) {
            catalog.append("门票目录：").append(String.join("；", entries)).append("\n");
        }
    }

    private void appendHotelCatalog(StringBuilder catalog) {
        Map<String, String> hotelNames = hotelNameMap();
        Map<String, List<String>> roomsByHotel = new LinkedHashMap<>();
        for (HotelRoomView room : hotelAdminRepository.findRooms(null, null, null, 1, 100).list()) {
            String planNames = safeList(room.ratePlans()).stream()
                    .map(HotelSharedRecords.RatePlan::title)
                    .collect(Collectors.joining("、"));
            roomsByHotel.computeIfAbsent(hotelNames.getOrDefault(room.hotelId(), room.hotelId()), key -> new ArrayList<>())
                    .add(room.titleTemplate() + (planNames.isEmpty() ? "" : "(计划：" + planNames + ")"));
        }
        if (!roomsByHotel.isEmpty()) {
            List<String> entries = new ArrayList<>();
            roomsByHotel.forEach((hotelName, rooms) -> entries.add(hotelName + "：" + String.join("、", rooms)));
            catalog.append("酒店目录：").append(String.join("；", entries)).append("\n");
        }
    }

    private void appendMallCatalog(StringBuilder catalog) {
        List<String> entries = new ArrayList<>();
        for (MallAdminRecords.ProductView product : mallAdminRepository.findProducts(
                null, null, null, null, null, null, null, null, null, null, null, null, 1, 200).list()) {
            String skuTexts = safeList(product.skus()).stream()
                    .map(MallAdminRecords.Sku::skuText)
                    .collect(Collectors.joining("、"));
            entries.add(product.title() + "(编码" + product.productCode()
                    + (skuTexts.isEmpty() ? "" : "，规格：" + skuTexts) + ")");
        }
        if (!entries.isEmpty()) {
            catalog.append("商城目录：").append(String.join("；", entries)).append("\n");
        }
    }

    private String buildSummary(List<AiConfigRecords.DraftItemView> items) {
        return items.stream()
                .map(item -> item.targetLabel() + "：" + item.valueText())
                .collect(Collectors.joining("；"));
    }

    private int requireQuantity(Integer value, String name, int minimum) {
        if (value == null || value < minimum) {
            throw parseFailed("缺少有效的" + name);
        }
        return value;
    }

    private long toNonNegativeCent(BigDecimal value, String name) {
        if (value == null || value.signum() < 0) {
            throw parseFailed("缺少有效的" + name);
        }
        return value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    private String requireSaleStatus(String value) {
        String normalized = trimToNull(value);
        if (!"ON_SALE".equals(normalized) && !"OFF_SALE".equals(normalized)) {
            throw parseFailed("缺少有效的售卖状态（ON_SALE/OFF_SALE）");
        }
        return normalized;
    }

    private String losText(Integer minLos, Integer maxLos) {
        List<String> parts = new ArrayList<>();
        if (minLos != null) {
            parts.add("最少连住 " + minLos + " 晚");
        }
        if (maxLos != null) {
            parts.add("最多连住 " + maxLos + " 晚");
        }
        return parts.isEmpty() ? null : String.join("，", parts);
    }

    private String ticketSaleStatusText(String saleStatus) {
        return switch (saleStatus == null ? "" : saleStatus) {
            case "onSale" -> "在售";
            case "soldOut" -> "已售罄";
            case "closed" -> "已停售";
            case "restricted" -> "限制售卖";
            default -> saleStatus;
        };
    }

    private String mallSaleStatusText(String saleStatus) {
        return switch (saleStatus == null ? "" : saleStatus) {
            case "onSale" -> "在售";
            case "offSale" -> "已下架";
            default -> saleStatus;
        };
    }

    private String hotelSaleStatusText(HotelInventoryDayView day) {
        if (day.stopSell()) {
            return "已停售";
        }
        return ticketSaleStatusText(day.saleStatus());
    }

    private Integer integerValue(Object value) {
        return value instanceof Number number ? number.intValue() : null;
    }

    private Long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : null;
    }

    private Map<String, Long> dailyPrices(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        Map<String, Long> dailyPrices = new LinkedHashMap<>();
        map.forEach((key, price) -> {
            if (key != null && price instanceof Number number) {
                dailyPrices.put(String.valueOf(key), number.longValue());
            }
        });
        return dailyPrices;
    }

    private long toPriceCent(BigDecimal priceYuan) {
        if (priceYuan == null || priceYuan.signum() <= 0) {
            throw parseFailed("调价需求缺少有效的目标价格");
        }
        return priceYuan.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    private void validateRange(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw parseFailed("结束日期不能早于开始日期");
        }
        if (end.isAfter(start.plusDays(MAX_RANGE_DAYS))) {
            throw parseFailed("日期范围最长支持 " + MAX_RANGE_DAYS + " 天，请分段调整");
        }
    }

    private LocalDate parseDate(String value, String message) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            throw parseFailed(message);
        }
        try {
            return LocalDate.parse(normalized);
        } catch (DateTimeParseException exception) {
            throw parseFailed("日期格式不正确：" + normalized);
        }
    }

    private String requireTarget(String target) {
        String normalized = trimToNull(target);
        if (normalized == null) {
            throw parseFailed("调价需求缺少调价对象名称");
        }
        return normalized;
    }

    private String requiredDetail(Map<String, Object> detail, String key) {
        String value = text(detail.get(key));
        if (value == null) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "草稿明细缺少 " + key);
        }
        return value;
    }

    private List<Integer> integers(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Integer> result = new ArrayList<>();
        for (Object element : list) {
            if (element instanceof Number number) {
                result.add(number.intValue());
            }
        }
        return result;
    }

    private String dateRangeText(LocalDate start, LocalDate end) {
        return start.equals(end) ? start.toString() : start + "~" + end;
    }

    private String fenToYuan(long priceCent) {
        return BigDecimal.valueOf(priceCent, 2).stripTrailingZeros().toPlainString();
    }

    /**
     * 先按原有子串逻辑命中，未命中再用归一化相似度兜底；宁可报候选也不自动猜。
     */
    private boolean nameMatches(String field, String hint) {
        if (field == null || hint == null) {
            return false;
        }
        return field.contains(hint) || AdminAiNameMatcher.similarity(field, hint) >= FUZZY_HIT_THRESHOLD;
    }

    /**
     * 编码精确判定：targetName/productName/skuName 与商品编码完全相等时直接限定该商品。
     */
    private boolean equalsExact(String field, String hint) {
        return field != null && hint != null && field.equals(hint);
    }

    private void collectNearMiss(List<NearMiss> nearMisses, double score, String label) {
        if (score >= NEAR_MISS_THRESHOLD && score < FUZZY_HIT_THRESHOLD) {
            nearMisses.add(new NearMiss(score, label));
        }
    }

    private String nearMissHint(List<NearMiss> nearMisses) {
        if (nearMisses.isEmpty()) {
            return "";
        }
        String labels = nearMisses.stream()
                .sorted(Comparator.comparingDouble(NearMiss::score).reversed())
                .map(NearMiss::label)
                .distinct()
                .limit(MAX_NEAR_MISS_HINTS)
                .collect(Collectors.joining("、"));
        return "。你是不是指：" + labels + "？请到对应控制台核对准确名称后重试";
    }

    private <T> List<T> safeList(List<T> value) {
        return value == null ? List.of() : value;
    }

    private String text(Object value) {
        return value == null ? null : trimToNull(String.valueOf(value));
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private BizException parseFailed(String message) {
        return new BizException("ADMIN_AI_PARSE_FAILED", message);
    }

    private record NearMiss(double score, String label) {
    }

    private record DomainMatch(List<ResolvedCandidate> candidates, List<NearMiss> nearMisses) {
    }

    private record ResolvedCandidate(
            String domain,
            String key,
            String label,
            String itemLabel,
            Long currentPriceCent,
            String currentText,
            Map<String, Object> detail
    ) {
    }

    private record ItemValue(
            String action,
            String actionLabel,
            String valueText,
            Long priceCent,
            Map<String, Object> extraDetail
    ) {
    }

    private record Resolution(
            AiConfigRecords.DraftItemView item,
            List<ResolvedCandidate> candidates,
            ItemValue value
    ) {
    }
}
