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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 管理后台 AI 智能配置：把自然语言调价指令解析为草稿，人工确认后复用现有管理服务落价。
 */
@Service
public class AdminAiConfigService {

    private static final Logger log = LoggerFactory.getLogger(AdminAiConfigService.class);

    private static final Set<String> DOMAINS = Set.of("TICKET", "HOTEL", "MALL");

    private static final int MAX_RANGE_DAYS = 370;

    private static final int MAX_CANDIDATE_HINTS = 5;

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
    public AiConfigRecords.DraftView createDraft(AiConfigRecords.CreateDraftRequest request, AdminConsoleUser user) {
        String instruction = request == null ? null : trimToNull(request.instruction());
        if (instruction == null) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", "调价指令不能为空");
        }
        String operator = AdminConsoleOperators.operatorName(user);
        log.info("admin.ai.draft.create instructionSize={} operator={}", instruction.length(), operator);
        KimiPriceChangeParse parse = kimiChatClient.extractPriceChanges(instruction, LocalDate.now());
        if (Boolean.FALSE.equals(parse.supported())) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", StringUtils.hasText(parse.reason())
                    ? parse.reason()
                    : "仅支持门票、酒店房价和商城商品的价格变更，请换个说法");
        }
        if (parse.safeOperations().isEmpty()) {
            throw new BizException("ADMIN_AI_PARSE_FAILED", "没有从指令中识别到调价操作，请说明调价对象、价格和日期");
        }
        List<AiConfigRecords.DraftItemView> items = new ArrayList<>();
        for (KimiPriceChangeParse.KimiPriceChangeOperation operation : parse.safeOperations()) {
            items.add(resolveItem(operation));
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

    private AiConfigRecords.DraftItemView resolveItem(KimiPriceChangeParse.KimiPriceChangeOperation operation) {
        String domain = trimToNull(operation.domain());
        if (domain == null || !DOMAINS.contains(domain.toUpperCase())) {
            throw parseFailed("无法识别的调价业务域，仅支持门票、酒店和商城商品价格变更");
        }
        long priceCent = toPriceCent(operation.priceYuan());
        return switch (domain.toUpperCase()) {
            case "TICKET" -> resolveTicketItem(operation, priceCent);
            case "HOTEL" -> resolveHotelItem(operation, priceCent);
            default -> resolveMallItem(operation, priceCent);
        };
    }

    private AiConfigRecords.DraftItemView resolveTicketItem(
            KimiPriceChangeParse.KimiPriceChangeOperation operation,
            long priceCent
    ) {
        String target = requireTarget(operation.targetName());
        String productHint = trimToNull(operation.productName());
        String skuHint = trimToNull(operation.skuName());
        LocalDate start = parseDate(operation.startDate(), "门票调价缺少开始日期");
        LocalDate end = parseDate(operation.endDate(), "门票调价缺少结束日期");
        validateRange(start, end);
        List<TicketCandidate> candidates = new ArrayList<>();
        for (TicketProductView product : ticketAdminRepository.findProducts(null, null, null, null, 1, 200).list()) {
            if (productHint != null && !contains(product.title(), productHint) && !contains(product.productCode(), productHint)) {
                continue;
            }
            boolean productMatched = productHint != null || contains(product.title(), target) || contains(product.productCode(), target);
            boolean skuHintMatchesProduct = skuHint != null
                    && (contains(product.title(), skuHint) || contains(product.productCode(), skuHint));
            for (TicketProductView.SkuRule sku : safeList(product.skuRules())) {
                if (contains(sku.name(), target)
                        || (skuHint != null && contains(sku.name(), skuHint))
                        || (productMatched && (skuHint == null || skuHintMatchesProduct))) {
                    candidates.add(new TicketCandidate(product, sku));
                }
            }
        }
        if (candidates.isEmpty()) {
            throw parseFailed("未找到名称包含「" + target + "」的票务商品或票种，请检查名称");
        }
        if (candidates.size() > 1) {
            throw parseFailed("找到多个匹配的票种："
                    + candidates.stream().limit(MAX_CANDIDATE_HINTS)
                            .map(candidate -> candidate.product().title()
                                    + "(编码" + candidate.product().productCode() + ")/" + candidate.sku().name())
                            .collect(Collectors.joining("、"))
                    + "，请描述得更具体");
        }
        TicketCandidate candidate = candidates.get(0);
        Long currentPriceCent = currentTicketPrice(candidate.product().productCode(), candidate.sku().id(), start, end);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("productCode", candidate.product().productCode());
        detail.put("productTitle", candidate.product().title());
        detail.put("skuId", candidate.sku().id());
        detail.put("skuName", candidate.sku().name());
        detail.put("startDate", start.toString());
        detail.put("endDate", end.toString());
        if (operation.weekdays() != null && !operation.weekdays().isEmpty()) {
            detail.put("weekdays", operation.weekdays());
        }
        String label = candidate.product().title() + "/" + candidate.sku().name()
                + "(SKU:" + candidate.sku().id() + ") " + dateRangeText(start, end);
        return new AiConfigRecords.DraftItemView("TICKET", label, currentPriceCent, priceCent, detail);
    }

    private AiConfigRecords.DraftItemView resolveHotelItem(
            KimiPriceChangeParse.KimiPriceChangeOperation operation,
            long priceCent
    ) {
        String roomHint = requireTarget(operation.roomTypeName() != null ? operation.roomTypeName() : operation.targetName());
        LocalDate start = parseDate(operation.startDate(), "酒店调价缺少开始日期");
        LocalDate end = parseDate(operation.endDate(), "酒店调价缺少结束日期");
        validateRange(start, end);
        Map<String, String> hotelNames = hotelNameMap();
        List<HotelRoomView> rooms = new ArrayList<>(hotelAdminRepository.findRooms(roomHint, null, null, 1, 50).list());
        String hotelHint = trimToNull(operation.hotelName());
        if (hotelHint != null) {
            Set<String> hotelIds = hotelAdminRepository.findProfiles(hotelHint, null, 1, 20).list()
                    .stream()
                    .map(HotelProfileView::hotelId)
                    .collect(Collectors.toSet());
            rooms.removeIf(room -> !hotelIds.contains(room.hotelId()));
        }
        if (rooms.isEmpty()) {
            throw parseFailed("未找到名称包含「" + roomHint + "」的酒店房型，请检查名称");
        }
        if (rooms.size() > 1) {
            throw parseFailed("找到多个匹配的房型："
                    + rooms.stream().limit(MAX_CANDIDATE_HINTS)
                            .map(room -> hotelNames.getOrDefault(room.hotelId(), room.hotelId()) + "/"
                                    + room.titleTemplate() + "(房型ID:" + room.roomTypeId() + ")")
                            .collect(Collectors.joining("、"))
                    + "，请描述得更具体");
        }
        HotelRoomView room = rooms.get(0);
        List<HotelSharedRecords.RatePlan> ratePlans = safeList(room.ratePlans());
        String ratePlanHint = trimToNull(operation.ratePlanName());
        HotelSharedRecords.RatePlan ratePlan;
        if (ratePlanHint != null) {
            List<HotelSharedRecords.RatePlan> matched = ratePlans.stream()
                    .filter(plan -> contains(plan.title(), ratePlanHint))
                    .toList();
            if (matched.size() != 1) {
                throw parseFailed("房型「" + room.titleTemplate() + "」下未唯一匹配价格计划「" + ratePlanHint + "」");
            }
            ratePlan = matched.get(0);
        } else if (ratePlans.size() == 1) {
            ratePlan = ratePlans.get(0);
        } else {
            throw parseFailed("房型「" + room.titleTemplate() + "」有多个价格计划："
                    + ratePlans.stream().limit(MAX_CANDIDATE_HINTS)
                            .map(plan -> plan.title() + "(计划ID:" + plan.ratePlanId() + ")")
                            .collect(Collectors.joining("、"))
                    + "，请说明调价的价格计划");
        }
        Long currentPriceCent = currentHotelPrice(room.hotelId(), room.roomTypeId(), ratePlan.ratePlanId(), start, end);
        String hotelName = hotelNames.getOrDefault(room.hotelId(), room.hotelId());
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("hotelId", room.hotelId());
        detail.put("hotelName", hotelName);
        detail.put("roomTypeId", room.roomTypeId());
        detail.put("roomTypeTitle", room.titleTemplate());
        detail.put("ratePlanId", ratePlan.ratePlanId());
        detail.put("ratePlanTitle", ratePlan.title());
        detail.put("startDate", start.toString());
        detail.put("endDate", end.toString());
        if (operation.weekdays() != null && !operation.weekdays().isEmpty()) {
            detail.put("weekdays", operation.weekdays());
        }
        String label = hotelName + "/" + room.titleTemplate() + "(" + ratePlan.title() + ") " + dateRangeText(start, end);
        return new AiConfigRecords.DraftItemView("HOTEL", label, currentPriceCent, priceCent, detail);
    }

    private AiConfigRecords.DraftItemView resolveMallItem(
            KimiPriceChangeParse.KimiPriceChangeOperation operation,
            long priceCent
    ) {
        String target = requireTarget(operation.targetName());
        String skuHint = trimToNull(operation.skuName());
        List<MallCandidate> candidates = new ArrayList<>();
        for (MallAdminRecords.ProductView product : mallAdminRepository.findProducts(
                target, null, null, null, null, null, null, null, null, null, null, null, 1, 50).list()) {
            List<MallAdminRecords.Sku> skus = safeList(product.skus());
            for (MallAdminRecords.Sku sku : skus) {
                boolean skuMatched = skuHint != null
                        ? contains(sku.skuText(), skuHint) || contains(sku.skuCode(), skuHint)
                        : skus.size() == 1 || contains(sku.skuText(), target) || contains(sku.skuCode(), target);
                if (skuMatched) {
                    candidates.add(new MallCandidate(product, sku));
                }
            }
        }
        if (candidates.isEmpty()) {
            throw parseFailed("未找到名称包含「" + target + "」的商城商品或规格，请检查名称");
        }
        if (candidates.size() > 1) {
            throw parseFailed("找到多个匹配的商城规格："
                    + candidates.stream().limit(MAX_CANDIDATE_HINTS)
                            .map(candidate -> candidate.product().title() + "/"
                                    + candidate.sku().skuText() + "(SKU:" + candidate.sku().skuId() + ")")
                            .collect(Collectors.joining("、"))
                    + "，请描述得更具体");
        }
        MallCandidate candidate = candidates.get(0);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("productId", candidate.product().spuId());
        detail.put("productCode", candidate.product().productCode());
        detail.put("productTitle", candidate.product().title());
        detail.put("skuId", candidate.sku().skuId());
        detail.put("skuCode", candidate.sku().skuCode());
        detail.put("skuText", candidate.sku().skuText());
        String label = candidate.product().title() + "/" + candidate.sku().skuText() + "(SKU:" + candidate.sku().skuId() + ")";
        return new AiConfigRecords.DraftItemView("MALL", label, candidate.sku().price(), priceCent, detail);
    }

    private void applyItem(AiConfigRecords.DraftItemView item, String operator) {
        switch (item.domain()) {
            case "TICKET" -> applyTicketItem(item, operator);
            case "HOTEL" -> applyHotelItem(item, operator);
            case "MALL" -> applyMallItem(item, operator);
            default -> throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "未知的调价业务域 " + item.domain());
        }
    }

    private void applyTicketItem(AiConfigRecords.DraftItemView item, String operator) {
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
                        item.priceCent(), null, null, null, null, null, operator
                ));
            }
            cursor = cursor.plusDays(1);
        }
        if (items.isEmpty()) {
            throw new BizException("ADMIN_AI_APPLY_ITEM_FAILED", "日期范围内没有需要调价的日期");
        }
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
        Map<String, Object> detail = item.detail();
        hotelAdminService.updateInventoryBatch(new HotelInventoryBatchUpdateRequest(
                requiredDetail(detail, "hotelId"),
                List.of(requiredDetail(detail, "roomTypeId")),
                List.of(requiredDetail(detail, "ratePlanId")),
                requiredDetail(detail, "startDate"),
                requiredDetail(detail, "endDate"),
                integers(detail.get("weekdays")).isEmpty() ? null : integers(detail.get("weekdays")),
                "set",
                item.priceCent(),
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
        ));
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

    private Long currentTicketPrice(String productCode, String skuId, LocalDate start, LocalDate end) {
        List<TicketInventoryDayView> days = ticketAdminRepository.findInventoryDays(
                productCode, skuId, start.toString(), end.toString(), null, null, 1, 1
        ).list();
        return days.isEmpty() ? null : days.get(0).price();
    }

    private Long currentHotelPrice(String hotelId, String roomTypeId, String ratePlanId, LocalDate start, LocalDate end) {
        List<HotelInventoryDayView> days = hotelAdminRepository.findInventoryDays(
                hotelId, roomTypeId, ratePlanId, start.toString(), end.toString(), null, 1, 1
        ).list();
        return days.isEmpty() ? null : days.get(0).price();
    }

    private Map<String, String> hotelNameMap() {
        return hotelAdminRepository.findProfiles(null, null, 1, 100).list()
                .stream()
                .collect(Collectors.toMap(HotelProfileView::hotelId, HotelProfileView::hotelName, (left, right) -> left));
    }

    private String buildSummary(List<AiConfigRecords.DraftItemView> items) {
        return items.stream()
                .map(item -> item.targetLabel() + " 调整为 " + fenToYuan(item.priceCent()) + " 元")
                .collect(Collectors.joining("；"));
    }

    private long toPriceCent(BigDecimal priceYuan) {
        if (priceYuan == null || priceYuan.signum() <= 0) {
            throw parseFailed("调价指令缺少有效的目标价格");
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
            throw parseFailed("调价指令缺少调价对象名称");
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

    private boolean contains(String value, String keyword) {
        return value != null && keyword != null && value.contains(keyword);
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

    private record TicketCandidate(TicketProductView product, TicketProductView.SkuRule sku) {
    }

    private record MallCandidate(MallAdminRecords.ProductView product, MallAdminRecords.Sku sku) {
    }
}
