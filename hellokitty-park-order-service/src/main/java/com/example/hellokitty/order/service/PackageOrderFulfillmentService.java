package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import java.util.HashMap;
import java.util.Base64;
import java.time.ZoneOffset;
import java.time.OffsetDateTime;
import java.time.LocalTime;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import java.awt.Color;
import javax.imageio.ImageIO;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.WriterException;
import com.google.zxing.EncodeHintType;
import com.google.zxing.BarcodeFormat;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.order.client.OrderPromotionClient;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.AftersaleApplicationRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.FulfillmentRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.OrderItemRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.OrderRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.PackageFulfillmentRow;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.runtime.ticket.TicketRuntimeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.BiConsumer;

/**
 * 跨业态套餐支付后按子项履约：不拆真实子单，子项作为伪子订单挂在主单上。
 */
@Service
public class PackageOrderFulfillmentService {

    private static final Logger log = LoggerFactory.getLogger(PackageOrderFulfillmentService.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final ZoneOffset DEFAULT_ZONE_OFFSET = ZoneOffset.ofHours(8);

    private static final java.util.Set<String> LOCAL_FAST_PASS_ITEM_TYPES = java.util.Set.of(
            "FAST_PASS", "MASCOT", "THEATER"
    );

    static final String FAMILY_PACKAGE_PRODUCT_CODE = "HKP-PKG-FAMILY-1088";

    static final String FAMILY_PACKAGE_DISPLAY_NAME = "家庭套餐";

    private static final String DEFAULT_PACKAGE_REFUND_RULE = "入园后不可部分退；全部项目均未使用可整单退款。";

    private static final Set<String> INACTIVE_PACKAGE_ITEM_STATUSES = Set.of(
            "USED", "FAILED", "REFUNDED", "REFUNDING", "REFUND_APPLYING", "EXPIRED"
    );

    private static final TypeReference<Map<String, String>> STRING_MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Map<String, Object>>> OBJECT_MAP_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {
    };

    private final OrderLifecycleMapper lifecycleMapper;

    private final TicketRuntimeRepository ticketRuntimeRepository;

    private final OrderPromotionClient promotionClient;

    private final ObjectMapper objectMapper;

    public PackageOrderFulfillmentService(
            OrderLifecycleMapper lifecycleMapper,
            TicketRuntimeRepository ticketRuntimeRepository,
            OrderPromotionClient promotionClient,
            ObjectMapper objectMapper
    ) {
        this.lifecycleMapper = lifecycleMapper;
        this.ticketRuntimeRepository = ticketRuntimeRepository;
        this.promotionClient = promotionClient;
        this.objectMapper = objectMapper;
    }

    public boolean isPackageTicketOrder(String orderNo) {
        return loadPackageProduct(orderNo) != null;
    }

    public TicketProductView findPackageProduct(String orderNo) {
        return loadPackageProduct(orderNo);
    }

    public void validatePurchase(
            OrderUnifiedRequest request,
            LocalDate visitDate,
            Map<String, String> attributes,
            int quantity,
            boolean creating
    ) {
        TicketProductView product = loadProduct(firstText(attributes.get("productCode"), attributes.get("itemId")));
        if (product == null || !"package".equalsIgnoreCase(product.productType())) {
            return;
        }
        LocalDate today = LocalDate.now(DEFAULT_ZONE);
        // sku.dayMode=sameDay 的套餐放开当日购买（与列表/日历的 isPackageSameDaySaleable 同一配置口径）。
        boolean sameDaySaleable = product.skuRules() != null && product.skuRules().stream()
                .filter(rule -> rule != null)
                .anyMatch(rule -> "sameDay".equalsIgnoreCase(rule.dayMode()));
        if (!sameDaySaleable && !visitDate.isAfter(today)) {
            throw new BizException("ORDER_PACKAGE_ADVANCE_PURCHASE_REQUIRED", "套餐需提前一天购买");
        }
        if (StringUtils.hasText(product.saleEndAt()) && product.saleEndAt().length() >= 10) {
            LocalDate saleEndDate = LocalDate.parse(product.saleEndAt().substring(0, 10));
            if (today.isAfter(saleEndDate)) {
                throw new BizException("ORDER_PACKAGE_SALE_ENDED", "套餐售卖已结束");
            }
        }
        if (product.packageInfo() != null && product.packageInfo().soldOut()) {
            throw new BizException("ORDER_PACKAGE_ITEM_SOLD_OUT",
                    "套餐子项已售罄" + (StringUtils.hasText(product.packageInfo().soldOutItemName())
                            ? "：" + product.packageInfo().soldOutItemName() : ""));
        }
        validatePurchaseQuantity(product, quantity);
        if (creating) {
            validateTravelers(attributes.get("travelers"), product);
        }
    }

    private void validatePurchaseQuantity(TicketProductView product, int quantity) {
        int purchaseQuantity = Math.max(quantity, 0);
        if (purchaseQuantity <= 0) {
            throw new BizException("ORDER_PACKAGE_QUANTITY_INVALID", "套餐购买数量必须大于 0");
        }
        int minQuantity = 1;
        int maxQuantity = 1;
        if (product.skuRules() != null && !product.skuRules().isEmpty() && product.skuRules().get(0) != null) {
            TicketProductView.SkuRule skuRule = product.skuRules().get(0);
            minQuantity = Math.max(skuRule.minQuantity(), 1);
            // 套餐默认限购 1 份；sku.maxQuantity 若更小则取更小值，若未配置/更大则仍按 1 份封顶。
            int configuredMax = skuRule.maxQuantity() > 0 ? skuRule.maxQuantity() : 1;
            maxQuantity = Math.min(configuredMax, 1);
            maxQuantity = Math.max(maxQuantity, minQuantity);
        }
        if (purchaseQuantity < minQuantity || purchaseQuantity > maxQuantity) {
            throw new BizException(
                    "ORDER_PACKAGE_QUANTITY_EXCEEDED",
                    "该套餐限购 " + maxQuantity + " 份，不能购买 " + purchaseQuantity + " 份"
            );
        }
    }

    public void assertRefundable(String orderNo) {
        assertRefundable(orderNo, Set.of(), false);
    }

    public void assertRefundable(String orderNo, Collection<String> selectedItemNos) {
        assertRefundable(orderNo, selectedItemNos, false);
    }

    public void assertRefundable(String orderNo, Collection<String> selectedItemNos, boolean allowPendingRefund) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<String> selected = selectedItemNos == null
                ? Set.of()
                : selectedItemNos.stream().filter(StringUtils::hasText).map(String::trim).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !StringUtils.hasText(row.itemNo())) {
                continue;
            }
            if (!selected.isEmpty() && !selected.contains(row.itemNo())) {
                continue;
            }
            if (row.usedQuantity() > 0
                    || "USED".equalsIgnoreCase(row.status())
                    || "PARTIAL".equalsIgnoreCase(row.status())) {
                throw new BizException(
                        "ORDER_PACKAGE_PARTIAL_USED_REFUND_FORBIDDEN",
                        selected.isEmpty() ? "套餐已有子项核销，不能整单退款" : "套餐子项已核销，不能退款：" + firstText(row.itemName(), row.itemNo())
                );
            }
            if ("REFUNDED".equalsIgnoreCase(row.status())
                    || (!allowPendingRefund && "REFUNDING".equalsIgnoreCase(row.status()))) {
                throw new BizException(
                        "ORDER_PACKAGE_ITEM_ALREADY_REFUNDING",
                        "套餐子项已在退款中或已退：" + firstText(row.itemName(), row.itemNo())
                );
            }
        }
    }

    public Map<String, Integer> validatePackageRefundItems(String orderNo, Map<String, Integer> requested) {
        return validatePackageRefundItems(orderNo, requested, false);
    }

    public Map<String, Integer> validatePackageRefundItems(
            String orderNo,
            Map<String, Integer> requested,
            boolean allowPendingRefund
    ) {
        if (requested == null || requested.isEmpty()) {
            return Map.of();
        }
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        Map<String, PackageFulfillmentRow> byItemNo = new LinkedHashMap<>();
        if (rows != null) {
            for (PackageFulfillmentRow row : rows) {
                if (row != null && StringUtils.hasText(row.itemNo())) {
                    byItemNo.put(row.itemNo(), row);
                }
            }
        }
        Map<String, Integer> normalized = new LinkedHashMap<>();
        TicketProductView product = loadPackageProduct(orderNo);
        for (Map.Entry<String, Integer> entry : requested.entrySet()) {
            String itemNo = firstText(entry.getKey());
            int quantity = entry.getValue() == null ? 0 : entry.getValue();
            PackageFulfillmentRow row = byItemNo.get(itemNo);
            if (row == null) {
                throw new BizException("ORDER_REFUND_ITEM_INVALID", "套餐子项不存在：" + itemNo);
            }
            if (quantity <= 0) {
                throw new BizException("ORDER_REFUND_ITEM_INVALID", "套餐子项退款数量不合法：" + itemNo);
            }
            if (isGiftPackageItem(catalogItem(product, itemNo), readObjectMap(row.payload()))) {
                throw new BizException("ORDER_REFUND_ITEM_INVALID", "赠送项目不退款：" + firstText(row.itemName(), itemNo));
            }
            boolean pendingRefund = "REFUNDING".equalsIgnoreCase(row.status());
            if (row.usedQuantity() > 0
                    || "USED".equalsIgnoreCase(row.status())
                    || "PARTIAL".equalsIgnoreCase(row.status())
                    || "REFUNDED".equalsIgnoreCase(row.status())
                    || (pendingRefund && !allowPendingRefund)) {
                throw new BizException("ORDER_REFUND_ITEM_INVALID", "套餐子项当前不可退：" + firstText(row.itemName(), itemNo));
            }
            normalized.put(itemNo, 1);
        }
        assertRefundable(orderNo, normalized.keySet(), allowPendingRefund);
        return normalized;
    }

    /**
     * 套餐整单退（小程序/后台未传子项行号）时，解析当前仍可退的全部套餐子项。
     */
    public Map<String, Integer> allRefundablePackageItems(String orderNo, boolean allowPendingRefund) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        TicketProductView product = loadPackageProduct(orderNo);
        Map<String, Integer> requested = new LinkedHashMap<>();
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !StringUtils.hasText(row.itemNo())) {
                continue;
            }
            if (isGiftPackageItem(catalogItem(product, row.itemNo()), readObjectMap(row.payload()))) {
                continue;
            }
            String status = firstText(row.status(), "UNUSED");
            if (List.of("USED", "REFUNDED", "FAILED").contains(status.toUpperCase(Locale.ROOT))) {
                continue;
            }
            if ("REFUNDING".equalsIgnoreCase(status) && !allowPendingRefund) {
                continue;
            }
            requested.put(row.itemNo(), 1);
        }
        if (requested.isEmpty()) {
            return Map.of();
        }
        return validatePackageRefundItems(orderNo, requested, allowPendingRefund);
    }

    public boolean coversAllUnusedItems(String orderNo, Collection<String> selectedItemNos) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return true;
        }
        Set<String> selected = selectedItemNos == null
                ? Set.of()
                : selectedItemNos.stream().filter(StringUtils::hasText).collect(java.util.stream.Collectors.toSet());
        TicketProductView product = loadPackageProduct(orderNo);
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !StringUtils.hasText(row.itemNo())) {
                continue;
            }
            String status = firstText(row.status());
            if ("USED".equalsIgnoreCase(status) || "REFUNDED".equalsIgnoreCase(status)) {
                continue;
            }
            if (isGiftPackageItem(catalogItem(product, row.itemNo()), readObjectMap(row.payload()))) {
                continue;
            }
            if (!selected.contains(row.itemNo())) {
                return false;
            }
        }
        return true;
    }

    public boolean hasRefundableUnusedItems(String orderNo) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return false;
        }
        TicketProductView product = loadPackageProduct(orderNo);
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !StringUtils.hasText(row.itemNo()) || row.usedQuantity() > 0) {
                continue;
            }
            if (isGiftPackageItem(catalogItem(product, row.itemNo()), readObjectMap(row.payload()))) {
                continue;
            }
            String status = firstText(row.status());
            if (status == null || "UNUSED".equalsIgnoreCase(status)) {
                return true;
            }
        }
        return false;
    }

    public boolean includesZhiyoubaoTicketItem(String orderNo, Collection<String> itemNos) {
        if (itemNos == null || itemNos.isEmpty()) {
            return false;
        }
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null) {
            return false;
        }
        Set<String> selected = itemNos.stream().filter(StringUtils::hasText).collect(java.util.stream.Collectors.toSet());
        return rows.stream().anyMatch(row ->
                row != null
                        && selected.contains(row.itemNo())
                        && usesParentTicket(row.fulfillmentType(), row.itemType()));
    }

    public Set<String> giftItemNos(String orderNo) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return Set.of();
        }
        Set<String> giftNos = new LinkedHashSet<>();
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !StringUtils.hasText(row.itemNo())) {
                continue;
            }
            Map<String, Object> stored = readObjectMap(row.payload());
            if (isGiftPackageItem(null, stored) || Boolean.TRUE.equals(stored.get("gift"))) {
                giftNos.add(row.itemNo());
            }
        }
        return giftNos;
    }

    public Set<String> refundingItemNos(String orderNo) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return Set.of();
        }
        Set<String> itemNos = new LinkedHashSet<>();
        for (PackageFulfillmentRow row : rows) {
            if (row != null
                    && StringUtils.hasText(row.itemNo())
                    && "REFUNDING".equalsIgnoreCase(firstText(row.status()))) {
                itemNos.add(row.itemNo());
            }
        }
        return itemNos;
    }

    /**
     * 所选子项是否已覆盖订单中全部仍可退的付费项（USED/已退除外）。
     * 用于决定是否同步冻结/作废赠品。
     */
    public boolean coversRemainingPaidItems(String orderNo, Collection<String> selectedItemNos) {
        if (selectedItemNos == null || selectedItemNos.isEmpty()) {
            return false;
        }
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return false;
        }
        Set<String> selected = selectedItemNos.stream().filter(StringUtils::hasText).collect(java.util.stream.Collectors.toSet());
        boolean hasRemainingPaid = false;
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !StringUtils.hasText(row.itemNo())) {
                continue;
            }
            Map<String, Object> stored = readObjectMap(row.payload());
            if (isGiftPackageItem(null, stored) || Boolean.TRUE.equals(stored.get("gift"))) {
                continue;
            }
            String status = firstText(row.status(), "UNUSED");
            if (List.of("USED", "REFUNDED", "FAILED").contains(status.toUpperCase(Locale.ROOT))) {
                continue;
            }
            hasRemainingPaid = true;
            if (!selected.contains(row.itemNo())) {
                return false;
            }
        }
        return hasRemainingPaid;
    }

    public List<String> selectedCouponNos(String orderNo, Collection<String> itemNos) {
        if (itemNos == null || itemNos.isEmpty()) {
            return List.of();
        }
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null) {
            return List.of();
        }
        Set<String> selected = itemNos.stream().filter(StringUtils::hasText).collect(java.util.stream.Collectors.toSet());
        List<String> couponNos = new ArrayList<>();
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !selected.contains(row.itemNo())) {
                continue;
            }
            if (!"MEMBER_COUPON".equalsIgnoreCase(firstText(row.fulfillmentType()))) {
                continue;
            }
            String couponNo = firstText(row.couponNo(), stringValue(readObjectMap(row.payload()).get("couponNo")));
            if (StringUtils.hasText(couponNo)) {
                couponNos.add(couponNo);
            }
        }
        return couponNos;
    }

    public long suggestedRefundAmountCent(String orderNo, Map<String, Integer> itemQty, long remainingPayableCent) {
        if (itemQty == null || itemQty.isEmpty()) {
            return Math.max(remainingPayableCent, 0L);
        }
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return Math.max(remainingPayableCent, 0L);
        }
        long suggested = 0L;
        TicketProductView product = loadPackageProduct(orderNo);
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !itemQty.containsKey(row.itemNo())) {
                continue;
            }
            Map<String, Object> stored = readObjectMap(row.payload());
            long unitSettle = resolveUnitSettlePriceCent(catalogItem(product, row.itemNo()), stored);
            suggested += Math.max(unitSettle, 0L) * Math.max(row.quantity(), 1);
        }
        return Math.min(Math.max(suggested, 0L), Math.max(remainingPayableCent, 0L));
    }

    public void markItemsStatus(String orderNo, Collection<String> itemNos, String status) {
        if (!StringUtils.hasText(orderNo) || itemNos == null || itemNos.isEmpty() || !StringUtils.hasText(status)) {
            return;
        }
        Set<String> selected = itemNos.stream().filter(StringUtils::hasText).collect(java.util.stream.Collectors.toSet());
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null) {
            return;
        }
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !selected.contains(row.itemNo())) {
                continue;
            }
            if ("USED".equalsIgnoreCase(row.status()) && !"REFUNDED".equalsIgnoreCase(status)) {
                continue;
            }
            lifecycleMapper.markPackageFulfillmentUsed(orderNo, row.itemNo(), row.usedQuantity(), status);
        }
    }

    public Set<String> packageItemNos(String orderNo) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return Set.of();
        }
        Set<String> itemNos = new LinkedHashSet<>();
        for (PackageFulfillmentRow row : rows) {
            if (row != null && StringUtils.hasText(row.itemNo())) {
                itemNos.add(row.itemNo());
            }
        }
        return itemNos;
    }

    public static String displayPackageProductTitle(String productCode, String title) {
        String code = productCode == null ? "" : productCode.trim();
        if (FAMILY_PACKAGE_PRODUCT_CODE.equalsIgnoreCase(code)) {
            return FAMILY_PACKAGE_DISPLAY_NAME;
        }
        String current = title == null ? "" : title.trim();
        if (current.contains("家庭套餐") && current.contains("1088")) {
            return FAMILY_PACKAGE_DISPLAY_NAME;
        }
        return title;
    }

    public void fulfillAfterPaid(String orderNo, Consumer<String> ticketFulfiller, BiConsumer<String, String> failureHandler) {
        OrderRow parent = lifecycleMapper.findOrderByOrderNo(orderNo);
        TicketProductView product = loadPackageProduct(orderNo);
        if (parent == null || product == null) {
            ticketFulfiller.accept(orderNo);
            return;
        }
        lifecycleMapper.updateOrderPackageLink(orderNo, null, "package");
        List<TicketProductView.PackageItem> items = product.packageItems() == null ? List.of() : product.packageItems();
        List<PackageFulfillmentRow> existing = lifecycleMapper.findPackageFulfillments(orderNo);
        boolean alreadyDispatched = existing != null && !existing.isEmpty();
        String dispatchError = null;
        if (!alreadyDispatched) {
            for (TicketProductView.PackageItem item : items) {
                String itemError = dispatchPackageItem(parent, item);
                if (StringUtils.hasText(itemError)) {
                    dispatchError = firstText(dispatchError, itemError);
                }
            }
        }
        if (StringUtils.hasText(dispatchError)) {
            if (failureHandler != null) {
                failureHandler.accept(orderNo, dispatchError);
            }
            return;
        }
        try {
            ticketFulfiller.accept(orderNo);
        } catch (RuntimeException exception) {
            log.error(
                    "order.package.ticket.issue.failed parentOrderNo={} error={}",
                    orderNo,
                    exception.getMessage(),
                    exception
            );
            return;
        }
        if (hasPackageFulfillmentFailure(orderNo) || hasFailedZhiyoubaoTicketFulfillment(orderNo)) {
            if (failureHandler != null) {
                failureHandler.accept(orderNo, firstPackageFulfillmentError(orderNo));
            }
            return;
        }
        attachSharedQr(orderNo);
        lifecycleMapper.updateStatus(
                orderNo,
                List.of("PAID", "FULFILLING", "WAIT_USE"),
                "WAIT_USE",
                "WAIT_USE",
                null,
                null
        );
        log.info("order.package.fulfilled parentOrderNo={} itemCount={}", orderNo, items.size());
    }

    public void fulfillAfterPaid(String orderNo, Consumer<String> ticketFulfiller) {
        fulfillAfterPaid(orderNo, ticketFulfiller, null);
    }

    public Map<String, Object> packageDetail(OrderRow row, boolean listView) {
        if (row == null) {
            return null;
        }
        String parentOrderNo = StringUtils.hasText(row.parentOrderNo()) ? row.parentOrderNo() : row.orderNo();
        TicketProductView product = loadPackageProduct(parentOrderNo);
        if (product == null && !"package".equalsIgnoreCase(row.orderType())) {
            return null;
        }
        List<PackageFulfillmentRow> fulfillments = lifecycleMapper.findPackageFulfillments(parentOrderNo);
        Map<String, String> couponStatuses = couponStatuses(fulfillments);
        FulfillmentRow ticketFulfillment = firstTicketFulfillment(parentOrderNo);
        boolean wholeOrderRefundApplying = isWholeOrderRefundApplying(row, parentOrderNo);
        Map<String, Object> parentQr = listView ? Map.of() : parentTicketQr(parentOrderNo);
        Map<String, PackageFulfillmentRow> fulfillmentByItemNo = new LinkedHashMap<>();
        if (fulfillments != null) {
            for (PackageFulfillmentRow fulfillment : fulfillments) {
                fulfillmentByItemNo.put(fulfillment.itemNo(), fulfillment);
            }
        }
        List<TicketProductView.PackageItem> catalogItems = product == null || product.packageItems() == null
                ? List.of()
                : product.packageItems();
        List<Map<String, Object>> items = new ArrayList<>();
        int fulfilledCount = 0;
        if (!catalogItems.isEmpty()) {
            for (TicketProductView.PackageItem catalogItem : catalogItems) {
                Map<String, Object> item = toPseudoSubOrder(
                        parentOrderNo,
                        catalogItem,
                        fulfillmentByItemNo.get(catalogItem.itemNo()),
                        ticketFulfillment,
                        parentQr,
                        listView,
                        row.orderStatus(),
                        row.refundStatus(),
                        wholeOrderRefundApplying,
                        couponStatuses
                );
                if ("USED".equals(item.get("status"))) {
                    fulfilledCount++;
                }
                items.add(item);
            }
        } else if (fulfillments != null) {
            for (PackageFulfillmentRow fulfillment : fulfillments) {
                Map<String, Object> item = toPseudoSubOrder(
                        parentOrderNo,
                        null,
                        fulfillment,
                        ticketFulfillment,
                        parentQr,
                        listView,
                        row.orderStatus(),
                        row.refundStatus(),
                        wholeOrderRefundApplying,
                        couponStatuses
                );
                if ("USED".equals(item.get("status"))) {
                    fulfilledCount++;
                }
                items.add(item);
            }
        }
        boolean allFulfilled = !items.isEmpty() && fulfilledCount == items.size();
        boolean orderRefunded = isOrderRefunded(row.orderStatus(), row.refundStatus());
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("pseudoSubOrder", true);
        detail.put("productCode", product == null ? null : product.productCode());
        detail.put("productTitle", displayPackageProductTitle(
                product == null ? null : product.productCode(),
                product == null ? null : product.title()
        ));
        detail.put("advancePurchaseText", "需提前一天购买");
        if (!listView) {
            detail.put("notice", product == null ? "" : plainDisplayText(product.notice()));
            detail.put("refundRule", product == null
                    ? DEFAULT_PACKAGE_REFUND_RULE
                    : firstText(plainDisplayText(product.refundRule()), DEFAULT_PACKAGE_REFUND_RULE));
        }
        detail.put("allFulfilled", allFulfilled);
        detail.put("qrDisplayStatus", allFulfilled || orderRefunded ? "GRAY" : "ACTIVE");
        detail.put("items", items);
        detail.put("packageItems", items);
        return detail;
    }

    public Map<String, Object> itemDetail(OrderRow row, String itemNo) {
        Map<String, Object> detail = packageDetail(row, false);
        if (detail == null || detail.get("items") == null) {
            throw new BizException("ORDER_PACKAGE_ITEM_NOT_FOUND", "套餐子项不存在");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("items");
        String wanted = itemNo == null ? "" : itemNo.trim();
        for (Map<String, Object> item : items) {
            if (wanted.equals(item.get("itemNo")) || wanted.equals(item.get("subOrderNo"))) {
                Map<String, Object> result = new LinkedHashMap<>(item);
                result.put("parentOrderNo", StringUtils.hasText(row.parentOrderNo()) ? row.parentOrderNo() : row.orderNo());
                result.put("parentProductCode", detail.get("productCode"));
                result.put("parentProductTitle", detail.get("productTitle"));
                return result;
            }
        }
        throw new BizException("ORDER_PACKAGE_ITEM_NOT_FOUND", "套餐子项不存在");
    }

    public String qrDisplayStatus(OrderRow row) {
        Map<String, Object> detail = packageDetail(row, true);
        if (detail == null) {
            return null;
        }
        return Boolean.TRUE.equals(detail.get("allFulfilled")) ? "GRAY" : "ACTIVE";
    }

    public int packageItemCount(OrderRow row) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(parentOrderNo(row));
        return rows == null ? 0 : rows.size();
    }

    public int packageFulfilledCount(OrderRow row) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(parentOrderNo(row));
        if (rows == null) {
            return 0;
        }
        Map<String, String> couponStatuses = couponStatuses(rows);
        return (int) rows.stream()
                .filter(item -> "USED".equals(resolveStatus(
                        item,
                        item.fulfillmentType(),
                        item.itemType(),
                        null,
                        null,
                        null,
                        false,
                        couponStatusOf(item, couponStatuses)
                )))
                .count();
    }

    public String orderType(OrderRow row) {
        if (row == null) {
            return null;
        }
        if (StringUtils.hasText(row.orderType())) {
            return row.orderType();
        }
        return isPackageTicketOrder(row.orderNo()) ? "package" : null;
    }

    private String dispatchPackageItem(OrderRow parent, TicketProductView.PackageItem item) {
        String couponNo = null;
        String status = "UNUSED";
        Map<String, Object> payload = catalogPayload(item);
        payload.put("pseudoSubOrder", true);
        String fulfillmentType = resolveFulfillmentType(item);
        if ("MEMBER_COUPON".equalsIgnoreCase(fulfillmentType)) {
            try {
                couponNo = issueCoupons(parent, parent.orderNo(), item);
            } catch (RuntimeException exception) {
                status = "FAILED";
                payload.put("errorMessage", firstText(exception.getMessage(), "套餐发券失败"));
                log.error(
                        "order.package.coupon.issue.failed parentOrderNo={} itemNo={} error={}",
                        parent.orderNo(),
                        item.itemNo(),
                        exception.getMessage(),
                        exception
                );
            }
            payload.put("couponNo", couponNo);
            if (StringUtils.hasText(couponNo)) {
                payload.put("qrCodePayload", couponNo);
                payload.put("qrSource", "COUPON");
            } else if ("FAILED".equals(status)) {
                return firstText(stringValue(payload.get("errorMessage")), "套餐发券失败");
            }
        } else if (isLocalFastPassItem(item.itemType(), fulfillmentType)) {
            try {
                issueLocalFastPass(parent, item, payload);
            } catch (RuntimeException exception) {
                status = "FAILED";
                payload.put("errorMessage", firstText(exception.getMessage(), "快速通出码失败"));
                log.error(
                        "order.package.local-fast-pass.issue.failed parentOrderNo={} itemNo={} error={}",
                        parent.orderNo(),
                        item.itemNo(),
                        exception.getMessage(),
                        exception
                );
                return firstText(stringValue(payload.get("errorMessage")), "快速通出码失败");
            }
        }
        lifecycleMapper.insertPackageFulfillment(
                parent.orderNo(),
                pseudoSubOrderNo(parent.orderNo(), item.itemNo()),
                item.itemNo(),
                item.itemType(),
                item.itemName(),
                Math.max(item.quantity(), 1),
                fulfillmentType,
                verifySource(item.itemType(), fulfillmentType),
                status,
                couponNo,
                toJson(payload)
        );
        return "FAILED".equals(status) ? firstText(stringValue(payload.get("errorMessage")), "套餐子项履约失败") : null;
    }

    private boolean hasPackageFulfillmentFailure(String orderNo) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null) {
            return false;
        }
        return rows.stream().anyMatch(row -> "FAILED".equalsIgnoreCase(defaultText(row.status(), "")));
    }

    private boolean hasFailedZhiyoubaoTicketFulfillment(String orderNo) {
        List<FulfillmentRow> rows = lifecycleMapper.findFulfillments(orderNo, "TICKET", null);
        if (rows == null) {
            return false;
        }
        return rows.stream().anyMatch(row ->
                "FAILED".equalsIgnoreCase(defaultText(row.fulfillmentStatus(), ""))
                        && "ZHIYOUBAO".equalsIgnoreCase(defaultText(row.vendor(), ""))
        );
    }

    private String firstPackageFulfillmentError(String orderNo) {
        List<PackageFulfillmentRow> packageRows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (packageRows != null) {
            for (PackageFulfillmentRow row : packageRows) {
                if ("FAILED".equalsIgnoreCase(defaultText(row.status(), ""))) {
                    Map<String, Object> payload = readObjectMap(row.payload());
                    String error = firstText(stringValue(payload.get("errorMessage")), row.itemName());
                    if (StringUtils.hasText(error)) {
                        return error;
                    }
                }
            }
        }
        List<FulfillmentRow> ticketRows = lifecycleMapper.findFulfillments(orderNo, "TICKET", null);
        if (ticketRows != null) {
            for (FulfillmentRow row : ticketRows) {
                if ("FAILED".equalsIgnoreCase(defaultText(row.fulfillmentStatus(), ""))) {
                    return firstText(row.errorMessage(), "套餐门票出票失败");
                }
            }
        }
        return "套餐履约失败";
    }

    private void attachSharedQr(String parentOrderNo) {
        Map<String, Object> qr = parentTicketQr(parentOrderNo);
        if (qr.isEmpty()) {
            return;
        }
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(parentOrderNo);
        if (rows == null) {
            return;
        }
        for (PackageFulfillmentRow row : rows) {
            String fulfillmentType = defaultText(row.fulfillmentType(), "").toUpperCase(Locale.ROOT);
            // 仅门票主码挂共享二维码；速享/见面会/剧场各自出本地快速通码。
            if (!"ZHIYOUBAO".equals(fulfillmentType)) {
                continue;
            }
            Map<String, Object> payload = new LinkedHashMap<>(readObjectMap(row.payload()));
            payload.putAll(qr);
            payload.put("qrSource", "PARENT_TICKET");
            lifecycleMapper.updatePackageFulfillmentPayload(parentOrderNo, row.itemNo(), row.couponNo(), toJson(payload));
        }
    }

    private Map<String, Object> toPseudoSubOrder(
            String parentOrderNo,
            TicketProductView.PackageItem catalog,
            PackageFulfillmentRow fulfillment,
            FulfillmentRow ticketFulfillment,
            Map<String, Object> parentQr,
            boolean listView,
            String orderStatus,
            String refundStatus,
            boolean wholeOrderRefundApplying,
            Map<String, String> couponStatuses
    ) {
        Map<String, Object> stored = fulfillment == null ? Map.of() : readObjectMap(fulfillment.payload());
        String itemNo = catalog != null ? catalog.itemNo() : fulfillment.itemNo();
        String itemType = catalog != null ? catalog.itemType() : fulfillment.itemType();
        String fulfillmentType = catalog != null
                ? defaultText(catalog.fulfillmentType(), "MEMBER_COUPON")
                : defaultText(fulfillment.fulfillmentType(), "MEMBER_COUPON");
        String couponNo = fulfillment == null ? null : fulfillment.couponNo();
        if (!StringUtils.hasText(couponNo)) {
            couponNo = stringValue(stored.get("couponNo"));
        }
        String couponStatus = StringUtils.hasText(couponNo) && couponStatuses != null
                ? couponStatuses.get(couponNo)
                : null;
        String status = fulfillment == null
                ? (isOrderRefunded(orderStatus, refundStatus)
                ? "REFUNDED"
                : (wholeOrderRefundApplying ? "REFUND_APPLYING" : "UNUSED"))
                : resolveStatus(
                fulfillment,
                fulfillmentType,
                itemType,
                ticketFulfillment,
                orderStatus,
                refundStatus,
                wholeOrderRefundApplying,
                couponStatus
        );
        int quantity = catalog != null ? Math.max(catalog.quantity(), 1) : fulfillment.quantity();
        int usedQuantity = fulfillment == null ? 0 : fulfillment.usedQuantity();
        if ("USED".equalsIgnoreCase(status) && usedQuantity < quantity) {
            usedQuantity = quantity;
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("subOrderNo", fulfillment != null && StringUtils.hasText(fulfillment.childOrderNo())
                ? fulfillment.childOrderNo()
                : pseudoSubOrderNo(parentOrderNo, itemNo));
        item.put("pseudoSubOrder", true);
        item.put("itemNo", itemNo);
        item.put("itemType", itemType);
        item.put("itemTypeText", catalog != null && StringUtils.hasText(catalog.itemTypeText())
                ? catalog.itemTypeText()
                : itemTypeText(itemType));
        item.put("itemName", catalog != null ? catalog.itemName() : fulfillment.itemName());
        item.put("quantity", quantity);
        item.put("usedQuantity", usedQuantity);
        item.put("unitOriginalPriceCent", catalog == null ? stored.get("unitOriginalPriceCent") : catalog.unitOriginalPriceCent());
        long unitSettle = resolveUnitSettlePriceCent(catalog, stored);
        boolean gift = isGiftPackageItem(catalog, stored);
        item.put("unitSettlePriceCent", unitSettle);
        item.put("gift", gift);
        item.put("giftText", gift ? "赠品" : "");
        item.put("giftLabel", gift ? "赠品" : "");
        item.put("audienceText", catalog == null ? stored.get("audienceText") : catalog.audienceText());
        item.put("location", catalog == null ? stored.get("location") : catalog.location());
        item.put("description", catalog == null ? stored.get("description") : catalog.description());
        item.put("includes", catalog == null ? stored.get("includes") : catalog.includes());
        item.put("itemDetails", catalog == null || catalog.itemDetails() == null || catalog.itemDetails().isEmpty()
                ? stored.get("itemDetails")
                : catalog.itemDetails());
        item.put("bookingRule", catalog == null ? stored.get("bookingRule") : catalog.bookingRule());
        item.put("usageRule", catalog == null ? stored.get("usageRule") : catalog.usageRule());
        item.put("usageRuleNote", catalog == null ? stored.get("usageRuleNote") : catalog.usageRuleNote());
        item.put("fulfillmentType", fulfillmentType);
        item.put("fulfillmentTypeText", catalog != null && StringUtils.hasText(catalog.fulfillmentTypeText())
                ? catalog.fulfillmentTypeText()
                : fulfillmentTypeText(fulfillmentType));
        item.put("verifySource", fulfillment == null ? verifySource(catalog) : fulfillment.verifySource());
        item.put("verifySourceText", verifySourceText(itemType));
        item.put("status", status);
        item.put("statusText", statusText(status, itemType, usedQuantity, quantity, ticketFulfillment));
        boolean inactive = INACTIVE_PACKAGE_ITEM_STATUSES.contains(defaultText(status, "UNUSED").toUpperCase(Locale.ROOT));
        item.put("qrDisplayStatus", inactive ? "GRAY" : "ACTIVE");
        item.put("canUse", !inactive);
        item.put("lineNo", itemNo);
        item.put("refundAmountCent", unitSettle * Math.max(quantity, 1));
        boolean canRefund = "UNUSED".equalsIgnoreCase(status) && !gift;
        item.put("canRefund", canRefund);
        item.put("canAfterSale", canRefund);
        item.put("canRefundText", packageItemRefundText(status, gift));
        item.put("canAfterSaleText", packageItemRefundText(status, gift));
        item.put("refundableQuantity", canRefund ? 1 : 0);
        item.put("trackText", packageItemTrackText(item, status, fulfillmentType, couponNo, ticketFulfillment));
        item.put("productCode", firstText(
                catalog == null ? null : catalog.refProductCode(),
                stringValue(stored.get("productCode")),
                stringValue(stored.get("refProductCode"))
        ));
        item.put("couponTemplateId", catalog == null ? stored.get("couponTemplateId") : catalog.couponTemplateId());
        item.put("couponNo", couponNo);
        item.put("ticketNo", firstText(stringValue(stored.get("ticketNo")), stringValue(stored.get("qrCodePayload"))));
        item.put("detailKind", detailKind(fulfillmentType, itemType));
        item.put("detailPath", "/api/bff/orders/" + parentOrderNo + "/package-items/" + itemNo);
        if (StringUtils.hasText(couponNo)) {
            item.put("couponDetailPath", "/api/bff/member/coupons/" + couponNo);
        }
        if (StringUtils.hasText(stringValue(item.get("productCode")))) {
            item.put("productDetailPath", "/api/bff/tickets/products/" + item.get("productCode"));
        }
        String effectiveFulfillmentType = normalizeFulfillmentType(fulfillmentType, itemType);
        Map<String, Object> qr = qrView(stored, couponNo, listView);
        if (!listView && usesParentTicket(effectiveFulfillmentType, itemType) && parentQr != null && !parentQr.isEmpty()) {
            qr.putAll(parentQr);
            qr.put("source", "PARENT_TICKET");
        }
        qr.put("displayStatus", item.get("qrDisplayStatus"));
        if (listView) {
            item.put("qr", qr);
            item.put("qrCodePayload", qr.get("qrCodePayload"));
            item.put("ticketVouchers", List.of());
            item.put("tickets", List.of());
            return item;
        }
        List<Map<String, Object>> ticketVouchers = packageItemTicketVouchers(
                parentOrderNo,
                itemNo,
                itemType,
                effectiveFulfillmentType,
                stored,
                qr,
                couponNo,
                status
        );
        if (!ticketVouchers.isEmpty()) {
            Map<String, Object> primary = ticketVouchers.get(0);
            if (!StringUtils.hasText(stringValue(qr.get("codeImage")))) {
                qr.put("codeImage", primary.get("codeImage"));
                qr.put("qrImage", primary.get("qrImage"));
            }
            if (!StringUtils.hasText(stringValue(qr.get("qrCodePayload")))) {
                qr.put("qrCodePayload", primary.get("qrCodePayload"));
            }
            if (primary.get("ticketStatus") != null) {
                qr.put("ticketStatus", primary.get("ticketStatus"));
            }
            if (!StringUtils.hasText(stringValue(item.get("ticketNo")))) {
                item.put("ticketNo", primary.get("ticketCode"));
            }
            // quantity 保持套餐子项配置份数（门票家庭份=1），多码只放在 ticketVouchers，避免标题 x3 歧义。
            item.put("voucherCount", ticketVouchers.size());
        }
        normalizeQrImages(qr);
        item.put("qr", qr);
        item.put("qrCodePayload", qr.get("qrCodePayload"));
        item.put("codeImage", qr.get("codeImage"));
        item.put("qrImage", qr.get("qrImage"));
        item.put("ticketVouchers", ticketVouchers);
        item.put("tickets", ticketVouchers);
        item.put("product", productSnapshot(catalog, stored, item));
        return item;
    }

    private Map<String, Object> catalogPayload(TicketProductView.PackageItem item) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("productCode", defaultText(item.refProductCode(), ""));
        payload.put("refProductCode", defaultText(item.refProductCode(), ""));
        payload.put("couponTemplateId", defaultText(item.couponTemplateId(), ""));
        payload.put("location", defaultText(item.location(), ""));
        payload.put("audienceText", defaultText(item.audienceText(), ""));
        payload.put("description", defaultText(item.description(), ""));
        payload.put("includes", item.includes() == null ? List.of() : item.includes());
        payload.put("itemDetails", item.itemDetails() == null ? List.of() : item.itemDetails());
        payload.put("bookingRule", defaultText(item.bookingRule(), ""));
        payload.put("usageRule", defaultText(item.usageRule(), ""));
        payload.put("usageRuleNote", defaultText(item.usageRuleNote(), ""));
        boolean gift = Boolean.TRUE.equals(item.gift());
        payload.put("unitOriginalPriceCent", item.unitOriginalPriceCent());
        payload.put("unitSettlePriceCent", gift ? 0L : item.unitSettlePriceCent());
        payload.put("gift", gift);
        payload.put("giftText", gift ? "赠品" : "");
        payload.put("itemTypeText", defaultText(item.itemTypeText(), itemTypeText(item.itemType())));
        payload.put("fulfillmentTypeText", defaultText(item.fulfillmentTypeText(), fulfillmentTypeText(item.fulfillmentType())));
        return payload;
    }

    private Map<String, Object> productSnapshot(
            TicketProductView.PackageItem catalog,
            Map<String, Object> stored,
            Map<String, Object> item
    ) {
        String productCode = stringValue(item.get("productCode"));
        TicketProductView product = loadProduct(productCode);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("productCode", productCode);
        snapshot.put("title", product == null ? item.get("itemName") : product.title());
        snapshot.put("subtitle", product == null ? null : product.subtitle());
        snapshot.put("productType", product == null ? item.get("itemType") : product.productType());
        snapshot.put("classifyName", product == null ? null : product.classifyName());
        snapshot.put("coverImage", firstCover(product));
        snapshot.put("usageInstructionHtml", product == null ? null : product.usageInstructionHtml());
        snapshot.put("location", item.get("location"));
        snapshot.put("bookingRule", item.get("bookingRule"));
        snapshot.put("usageRule", item.get("usageRule"));
        snapshot.put("usageRuleNote", item.get("usageRuleNote"));
        snapshot.put("audienceText", item.get("audienceText"));
        snapshot.put("description", item.get("description"));
        snapshot.put("detailKind", item.get("detailKind"));
        snapshot.put("couponNo", item.get("couponNo"));
        snapshot.put("couponTemplateId", catalog == null ? stored.get("couponTemplateId") : catalog.couponTemplateId());
        return snapshot;
    }

    private Map<String, Object> parentTicketQr(String parentOrderNo) {
        List<Map<String, Object>> tickets = zhiyoubaoTicketVouchers(parentOrderNo);
        if (tickets.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> primary = tickets.get(0);
        Map<String, Object> qr = new LinkedHashMap<>();
        qr.put("codeImage", primary.get("codeImage"));
        qr.put("qrImage", primary.get("qrImage"));
        qr.put("qrCodePayload", primary.get("qrCodePayload"));
        qr.put("ticketStatus", primary.get("ticketStatus"));
        qr.put("voucherCode", primary.get("voucherCode"));
        qr.put("source", "PARENT_TICKET");
        return qr;
    }

    private List<Map<String, Object>> packageItemTicketVouchers(
            String parentOrderNo,
            String itemNo,
            String itemType,
            String fulfillmentType,
            Map<String, Object> stored,
            Map<String, Object> qr,
            String couponNo,
            String itemStatus
    ) {
        if ("MEMBER_COUPON".equalsIgnoreCase(fulfillmentType) && StringUtils.hasText(couponNo)) {
            return List.of(couponVoucher(stored, qr, couponNo, itemStatus));
        }
        if ("TICKET".equalsIgnoreCase(itemType) || "ZHIYOUBAO".equalsIgnoreCase(fulfillmentType)) {
            return zhiyoubaoTicketVouchers(parentOrderNo);
        }
        if (isLocalFastPassItem(itemType, fulfillmentType)) {
            List<Map<String, Object>> localTickets = localFastPassTicketVouchers(parentOrderNo, itemNo, stored);
            if (!localTickets.isEmpty()) {
                return localTickets;
            }
            if (StringUtils.hasText(stringValue(qr.get("codeImage")))
                    || StringUtils.hasText(stringValue(qr.get("qrCodePayload")))) {
                String fallbackStatus = normalizeLocalTicketStatus(firstText(
                        stringValue(stored.get("ticketStatus")),
                        stringValue(qr.get("ticketStatus")),
                        "WAIT_USE"
                ));
                Map<String, Object> single = new LinkedHashMap<>();
                single.put("source", "LOCAL");
                single.put("ticketCode", firstText(stringValue(stored.get("ticketNo")), stringValue(qr.get("qrCodePayload"))));
                single.put("voucherCode", single.get("ticketCode"));
                single.put("qrCodePayload", qr.get("qrCodePayload"));
                single.put("codeImage", normalizeCodeImage(stringValue(qr.get("codeImage"))));
                single.put("qrImage", normalizeCodeImage(firstText(stringValue(qr.get("qrImage")), stringValue(qr.get("codeImage")))));
                single.put("ticketStatus", fallbackStatus);
                single.put("usedNum", "USED".equals(fallbackStatus) || "PART_USED".equals(fallbackStatus) ? 1 : 0);
                single.put("totalNum", 1);
                single.put("productName", stringValue(stored.get("itemName")));
                return List.of(single);
            }
        }
        return List.of();
    }

    private List<Map<String, Object>> zhiyoubaoTicketVouchers(String parentOrderNo) {
        List<OrderLifecycleMapper.FulfillmentRow> rows = lifecycleMapper.findFulfillments(parentOrderNo, "TICKET", null);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        LinkedHashMap<String, Map<String, Object>> unique = new LinkedHashMap<>();
        for (OrderLifecycleMapper.FulfillmentRow row : rows) {
            if (!"ZHIYOUBAO".equalsIgnoreCase(defaultText(row.vendor(), ""))) {
                continue;
            }
            if ("FAILED".equalsIgnoreCase(defaultText(row.fulfillmentStatus(), ""))) {
                continue;
            }
            Map<String, Object> payload = readObjectMap(row.voucherPayload());
            List<Map<String, Object>> shortLinkItems = shortLinkItemsForFulfillment(row, rows, payload);
            if (!shortLinkItems.isEmpty()) {
                for (Map<String, Object> shortLinkItem : shortLinkItems) {
                    String assistCheckNo = firstText(
                            stringValue(shortLinkItem.get("assistCheckNo")),
                            stringValue(shortLinkItem.get("checkNo")),
                            stringValue(shortLinkItem.get("subOrderCode"))
                    );
                    String codeImage = normalizeCodeImage(firstText(
                            stringValue(shortLinkItem.get("codeImage")),
                            stringValue(shortLinkItem.get("qrImage")),
                            stringValue(shortLinkItem.get("img"))
                    ));
                    if (!StringUtils.hasText(codeImage)) {
                        continue;
                    }
                    String key = firstText(assistCheckNo, codeImage);
                    if (unique.containsKey(key)) {
                        continue;
                    }
                    String checkStatus = firstText(
                            stringValue(shortLinkItem.get("checkStatus")),
                            stringValue(shortLinkItem.get("status"))
                    );
                    String ticketStatus = normalizeZhiyoubaoShortLinkTicketStatus(
                            checkStatus,
                            row.fulfillmentStatus()
                    );
                    int usedNum = "USED".equals(ticketStatus) || "FULFILLED".equals(ticketStatus) ? 1 : 0;
                    Map<String, Object> ticket = new LinkedHashMap<>();
                    ticket.put("source", "ZHIYOUBAO");
                    ticket.put("ticketCode", "");
                    ticket.put("voucherCode", "");
                    ticket.put("qrCodePayload", "");
                    ticket.put("subOrderCode", assistCheckNo);
                    ticket.put("codeImage", codeImage);
                    ticket.put("qrImage", codeImage);
                    ticket.put("ticketStatus", ticketStatus);
                    ticket.put("usedNum", usedNum);
                    ticket.put("totalNum", 1);
                    ticket.put("productName", firstText(
                            stringValue(shortLinkItem.get("title")),
                            stringValue(shortLinkItem.get("goodsName")),
                            stringValue(payload.get("goodsName")),
                            stringValue(payload.get("productName")),
                            "门票"
                    ));
                    ticket.put("itemName", ticket.get("productName"));
                    unique.put(key, ticket);
                }
                continue;
            }
            Map<String, Object> fields = readObjectMap(stringValue(payload.get("fields")));
            if (fields.isEmpty()) {
                fields = payload;
            }
            String codeImage = normalizeCodeImage(firstText(
                    stringValue(fields.get("codeImage")),
                    stringValue(fields.get("qrImage")),
                    stringValue(payload.get("codeImage"))
            ));
            String key = firstText(row.voucherCode(), row.vendorOrderNo(), row.fulfillmentNo());
            if (!StringUtils.hasText(key) || unique.containsKey(key)) {
                continue;
            }
            Map<String, Object> ticket = new LinkedHashMap<>();
            ticket.put("source", "ZHIYOUBAO");
            ticket.put("ticketCode", "");
            ticket.put("voucherCode", "");
            ticket.put("qrCodePayload", "");
            ticket.put("subOrderCode", firstText(row.vendorOrderNo(), row.voucherCode()));
            ticket.put("codeImage", codeImage);
            ticket.put("qrImage", codeImage);
            ticket.put("ticketStatus", row.fulfillmentStatus());
            ticket.put("usedNum", 0);
            ticket.put("totalNum", 1);
            ticket.put("productName", firstText(stringValue(fields.get("goodsName")), stringValue(fields.get("productName")), "门票"));
            ticket.put("itemName", ticket.get("productName"));
            unique.put(key, ticket);
        }
        return new ArrayList<>(unique.values());
    }

    private List<Map<String, Object>> localFastPassTicketVouchers(String parentOrderNo, String itemNo, Map<String, Object> stored) {
        List<OrderLifecycleMapper.FulfillmentRow> rows = lifecycleMapper.findFulfillments(parentOrderNo, "TICKET", null);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        String normalizedItemNo = defaultText(itemNo, "");
        List<Map<String, Object>> tickets = new ArrayList<>();
        for (OrderLifecycleMapper.FulfillmentRow row : rows) {
            if (!"LOCAL".equalsIgnoreCase(defaultText(row.vendor(), ""))) {
                continue;
            }
            Map<String, Object> payload = readObjectMap(row.voucherPayload());
            Map<String, Object> fields = readObjectMap(stringValue(payload.get("fields")));
            if (fields.isEmpty()) {
                fields = payload;
            }
            String packageItemNo = firstText(
                    stringValue(fields.get("packageItemNo")),
                    stringValue(payload.get("packageItemNo"))
            );
            String lineNo = defaultText(row.lineNo(), "");
            boolean matched = normalizedItemNo.equals(packageItemNo)
                    || lineNo.contains(normalizedItemNo)
                    || lineNo.equals("PKG-" + normalizedItemNo);
            if (!matched) {
                continue;
            }
            String ticketCode = firstText(
                    stringValue(fields.get("ticketCode")),
                    stringValue(payload.get("ticketCode")),
                    row.voucherCode()
            );
            String codeImage = normalizeCodeImage(firstText(
                    stringValue(fields.get("codeImage")),
                    stringValue(payload.get("codeImage")),
                    stringValue(fields.get("qrImage"))
            ));
            String ticketStatus = normalizeLocalTicketStatus(
                    firstText(
                            stringValue(fields.get("ticketStatus")),
                            stringValue(payload.get("ticketStatus")),
                            row.fulfillmentStatus(),
                            "WAIT_USE"
                    )
            );
            int totalNum = parseNonNegativeInt(stringValue(fields.get("totalNum")), 1);
            int usedNum = parseNonNegativeInt(
                    stringValue(fields.get("usedNum")),
                    "USED".equals(ticketStatus) || "PART_USED".equals(ticketStatus) ? Math.max(totalNum, 1) : 0
            );
            Map<String, Object> ticket = new LinkedHashMap<>();
            ticket.put("source", "LOCAL");
            ticket.put("ticketCode", ticketCode);
            ticket.put("voucherCode", ticketCode);
            ticket.put("qrCodePayload", firstText(stringValue(fields.get("qrCodePayload")), ticketCode));
            ticket.put("subOrderCode", row.lineNo());
            ticket.put("codeImage", codeImage);
            ticket.put("qrImage", codeImage);
            ticket.put("ticketStatus", ticketStatus);
            ticket.put("usedNum", usedNum);
            ticket.put("totalNum", Math.max(totalNum, 1));
            ticket.put("productName", firstText(stringValue(stored.get("itemName")), "快速通"));
            ticket.put("itemName", ticket.get("productName"));
            tickets.add(ticket);
        }
        return tickets;
    }

    private List<Map<String, Object>> shortLinkItemsForFulfillment(
            OrderLifecycleMapper.FulfillmentRow row,
            List<OrderLifecycleMapper.FulfillmentRow> rows,
            Map<String, Object> payload
    ) {
        List<Map<String, Object>> shortLinkItems = shortLinkCodeItems(payload);
        if (shortLinkItems.size() <= 1 || rows == null) {
            return shortLinkItems;
        }
        List<OrderLifecycleMapper.FulfillmentRow> siblings = new ArrayList<>();
        for (OrderLifecycleMapper.FulfillmentRow candidate : rows) {
            if (candidate == null || !"ZHIYOUBAO".equalsIgnoreCase(defaultText(candidate.vendor(), ""))) {
                continue;
            }
            if ("FAILED".equalsIgnoreCase(defaultText(candidate.fulfillmentStatus(), ""))) {
                continue;
            }
            if (Objects.equals(defaultText(candidate.lineNo(), ""), defaultText(row.lineNo(), ""))) {
                siblings.add(candidate);
            }
        }
        if (siblings.size() <= 1) {
            return shortLinkItems;
        }
        Map<String, Object> fields = readObjectMap(stringValue(payload.get("fields")));
        String goodsName = firstText(stringValue(fields.get("goodsName")), stringValue(payload.get("goodsName")));
        if (StringUtils.hasText(goodsName)) {
            List<Map<String, Object>> titled = new ArrayList<>();
            for (Map<String, Object> item : shortLinkItems) {
                if (goodsName.equals(firstText(stringValue(item.get("title"))))) {
                    titled.add(item);
                }
            }
            if (titled.size() == 1) {
                return List.of(titled.get(0));
            }
        }
        int siblingIndex = Math.max(0, siblings.indexOf(row));
        if (siblingIndex < shortLinkItems.size()) {
            return List.of(shortLinkItems.get(siblingIndex));
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> shortLinkCodeItems(Map<String, Object> payload) {
        if (payload == null || payload.isEmpty()) {
            return List.of();
        }
        Object shortLinkCodes = payload.get("shortLinkCodes");
        if (!(shortLinkCodes instanceof Map<?, ?> shortLinkMap)) {
            return List.of();
        }
        Object items = shortLinkMap.get("items");
        if (!(items instanceof List<?> itemList) || itemList.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : itemList) {
            if (item instanceof Map<?, ?> rawItem) {
                Map<String, Object> mapped = new LinkedHashMap<>();
                rawItem.forEach((key, value) -> mapped.put(String.valueOf(key), value));
                result.add(mapped);
            }
        }
        return result;
    }

    private void normalizeQrImages(Map<String, Object> qr) {
        if (qr == null || qr.isEmpty()) {
            return;
        }
        qr.put("codeImage", normalizeCodeImage(stringValue(qr.get("codeImage"))));
        qr.put("qrImage", normalizeCodeImage(firstText(stringValue(qr.get("qrImage")), stringValue(qr.get("codeImage")))));
    }

    private String normalizeCodeImage(String value) {
        String text = defaultText(value, "").trim();
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://")
                || lower.startsWith("https://")
                || lower.startsWith("data:")
                || lower.startsWith("wxfile://")
                || lower.startsWith("cloud://")
                || lower.startsWith("file://")) {
            return text;
        }
        String compact = text.replaceAll("\\s+", "");
        if (!StringUtils.hasText(compact)) {
            return "";
        }
        if (compact.startsWith("/9j/")) {
            return "data:image/jpeg;base64," + compact;
        }
        if (compact.startsWith("iVBORw0KGgo")) {
            return "data:image/png;base64," + compact;
        }
        if (compact.startsWith("R0lGOD")) {
            return "data:image/gif;base64," + compact;
        }
        if (compact.length() > 100 && compact.matches("[A-Za-z0-9+/=]+")) {
            return "data:image/png;base64," + compact;
        }
        return text;
    }

    private int parseNonNegativeInt(String value, int defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Math.max(Integer.parseInt(value.trim()), 0);
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    /**
     * 本地快速通核销后履约状态多为 FULFILLED，小程序按 USED/FULFILLED 展示“已核销”。
     */
    private String normalizeLocalTicketStatus(String rawStatus) {
        String status = defaultText(rawStatus, "WAIT_USE").trim().toUpperCase(Locale.ROOT);
        return switch (status) {
            case "FULFILLED", "USED", "SUCCESS", "COMPLETED" -> "USED";
            case "PART_USED", "PARTIALLY_USED", "PARTIALLYUSED" -> "PART_USED";
            case "REFUNDED", "CANCELED", "CANCELLED", "VOIDED", "EXPIRED" -> status;
            default -> "WAIT_USE".equals(status) || "UNUSED".equals(status) || "WAITUSE".equals(status)
                    ? "WAIT_USE"
                    : status;
        };
    }

    /**
     * 智游宝短链核销态：优先用 shortLinkCodes.items[].checkStatus，避免写死 WAIT_USE。
     */
    private String normalizeZhiyoubaoShortLinkTicketStatus(String checkStatus, String fulfillmentStatus) {
        String normalized = defaultText(checkStatus, "").trim().toLowerCase(Locale.ROOT).replace("-", "_");
        String fulfillment = defaultText(fulfillmentStatus, "").trim().toUpperCase(Locale.ROOT).replace("-", "_");
        if ("USED".equals(fulfillment) || "FULFILLED".equals(fulfillment)) {
            return "USED";
        }
        // 短链 checked 只代表这份列表里有人核过，不能覆盖尚未核销的那张子票。
        if ("checked".equals(normalized) || "check".equals(normalized) || "used".equals(normalized)
                || "un_check".equals(normalized) || "uncheck".equals(normalized) || "unchecked".equals(normalized)) {
            return "WAIT_USE";
        }
        return normalizeLocalTicketStatus(fulfillmentStatus);
    }

    private Map<String, Object> qrView(Map<String, Object> stored, String couponNo, boolean listView) {
        Map<String, Object> qr = new LinkedHashMap<>();
        qr.put("source", firstText(stringValue(stored.get("qrSource")), StringUtils.hasText(couponNo) ? "COUPON" : null));
        qr.put("qrCodePayload", firstText(stringValue(stored.get("qrCodePayload")), couponNo));
        qr.put("ticketStatus", stored.get("ticketStatus"));
        qr.put("voucherCode", stored.get("voucherCode"));
        if (!listView) {
            qr.put("codeImage", normalizeCodeImage(stringValue(stored.get("codeImage"))));
            qr.put("qrImage", normalizeCodeImage(firstText(stringValue(stored.get("qrImage")), stringValue(stored.get("codeImage")))));
        }
        return qr;
    }

    private String issueCoupons(OrderRow parent, String orderNo, TicketProductView.PackageItem item) {
        String templateId = trim(item.couponTemplateId());
        if (templateId == null) {
            log.warn("order.package.coupon.skip itemNo={} reason=missing-template", item.itemNo());
            return null;
        }
        LocalDate visitDate = resolveVisitDate(parent);
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("userId", parent.userId());
        request.put("orderNo", orderNo);
        request.put("source", "PACKAGE_GRANT");
        request.put("sourceName", "套餐发放");
        request.put("visitDate", visitDate.toString());
        request.put("items", List.of(Map.of(
                "templateNo", templateId,
                "quantity", Math.max(item.quantity(), 1),
                "itemNo", item.itemNo()
        )));
        try {
            ApiResponse<Map<String, Object>> response = promotionClient.issuePackageCoupons(request);
            if (response == null || !response.success() || response.data() == null) {
                throw new BizException("ORDER_PACKAGE_COUPON_ISSUE_FAILED",
                        response == null ? "套餐发券无响应" : response.message());
            }
            Object couponNos = response.data().get("couponNos");
            if (couponNos instanceof List<?> list && !list.isEmpty()) {
                return Objects.toString(list.get(0), null);
            }
            return Objects.toString(response.data().get("couponNo"), null);
        } catch (BizException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new BizException("ORDER_PACKAGE_COUPON_ISSUE_FAILED", "套餐发券失败：" + exception.getMessage());
        }
    }

    private void validateTravelers(String travelersJson, TicketProductView product) {
        List<Map<String, Object>> travelers = readTravelers(travelersJson);
        int adult = 0;
        int child = 0;
        for (Map<String, Object> traveler : travelers) {
            String role = Objects.toString(traveler.get("role"), "").trim().toUpperCase(Locale.ROOT);
            if (role.contains("CHILD")) {
                child++;
            } else {
                adult++;
            }
            if (!StringUtils.hasText(Objects.toString(traveler.get("name"), null))
                    || !StringUtils.hasText(firstIdNo(traveler))) {
                throw new BizException("ORDER_PACKAGE_TRAVELER_INVALID", "套餐出行人姓名和证件不能为空");
            }
        }
        List<String> expectedRoles = expectedTravelerRoles(product);
        int expectedAdult = (int) expectedRoles.stream().filter(role -> !role.toUpperCase(Locale.ROOT).contains("CHILD")).count();
        int expectedChild = expectedRoles.size() - expectedAdult;
        if (adult != expectedAdult || child != expectedChild) {
            throw new BizException("ORDER_PACKAGE_TRAVELER_INVALID", "套餐出行人必须为 2 大 1 小");
        }
    }

    private List<String> expectedTravelerRoles(TicketProductView product) {
        if (product.skuRules() != null && !product.skuRules().isEmpty()
                && product.skuRules().get(0).travelerRoles() != null
                && !product.skuRules().get(0).travelerRoles().isEmpty()) {
            return product.skuRules().get(0).travelerRoles();
        }
        return List.of("ADULT", "ADULT", "CHILD");
    }

    private TicketProductView.PackageItem catalogItem(TicketProductView product, String itemNo) {
        if (product == null || product.packageItems() == null || !StringUtils.hasText(itemNo)) {
            return null;
        }
        for (TicketProductView.PackageItem item : product.packageItems()) {
            if (item != null && itemNo.equals(item.itemNo())) {
                return item;
            }
        }
        return null;
    }

    private boolean isGiftPackageItem(TicketProductView.PackageItem catalog, Map<String, Object> stored) {
        if (catalog != null && Boolean.TRUE.equals(catalog.gift())) {
            return true;
        }
        return stored != null && Boolean.TRUE.equals(stored.get("gift"));
    }

    private long resolveUnitSettlePriceCent(TicketProductView.PackageItem catalog, Map<String, Object> stored) {
        if (isGiftPackageItem(catalog, stored)) {
            return 0L;
        }
        if (catalog != null && catalog.unitSettlePriceCent() != null) {
            return Math.max(catalog.unitSettlePriceCent(), 0L);
        }
        return parseLongAmount(stored == null ? null : stored.get("unitSettlePriceCent"));
    }

    private TicketProductView loadPackageProduct(String orderNo) {
        List<OrderItemRow> items = lifecycleMapper.findOrderItems(orderNo);
        if (items == null) {
            return null;
        }
        for (OrderItemRow item : items) {
            Map<String, String> attributes = readStringMap(item.attributes());
            if (!"package".equalsIgnoreCase(attributes.get("productType"))) {
                continue;
            }
            return loadProduct(firstText(attributes.get("productCode"), item.itemId()));
        }
        return null;
    }

    private TicketProductView loadProduct(String productCode) {
        if (!StringUtils.hasText(productCode)) {
            return null;
        }
        try {
            return ticketRuntimeRepository.findProduct(productCode.trim());
        } catch (RuntimeException exception) {
            log.warn("order.package.product.load-failed productCode={} error={}", productCode, exception.getMessage());
            return null;
        }
    }

    private String pseudoSubOrderNo(String parentOrderNo, String itemNo) {
        return parentOrderNo + "#" + defaultText(itemNo, "ITEM");
    }

    private String verifySource(TicketProductView.PackageItem item) {
        if (item == null) {
            return "POS";
        }
        return verifySource(item.itemType(), resolveFulfillmentType(item));
    }

    private String verifySource(String itemType, String fulfillmentType) {
        String normalized = normalizeFulfillmentType(fulfillmentType, itemType).toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ZHIYOUBAO" -> "ZHIYOUBAO";
            case "LOCAL_FAST_PASS", "LOCAL_FAST_PASS_VOUCHER", "APK" -> "APK";
            default -> "POS";
        };
    }

    private String verifySourceText(String itemType) {
        return switch (defaultText(itemType, "").toUpperCase(Locale.ROOT)) {
            case "DINING" -> "城堡餐厅 POS 核销";
            case "PHOTO" -> "旅拍门店核销";
            case "MALL_COUPON" -> "商品店铺 POS 核销";
            case "TICKET" -> "智游宝入园核销";
            case "FAST_PASS", "MASCOT", "THEATER" -> "APK 扫快速通码核销";
            default -> "扫主二维码核销";
        };
    }

    private String itemTypeText(String itemType) {
        return switch (defaultText(itemType, "").toUpperCase(Locale.ROOT)) {
            case "DINING" -> "餐饮";
            case "TICKET" -> "门票";
            case "PHOTO" -> "旅拍";
            case "FAST_PASS" -> "速享卡";
            case "MASCOT" -> "见面会";
            case "THEATER" -> "剧场";
            case "MALL_COUPON" -> "商品券";
            default -> itemType;
        };
    }

    private String fulfillmentTypeText(String fulfillmentType) {
        return switch (defaultText(fulfillmentType, "").toUpperCase(Locale.ROOT)) {
            case "ZHIYOUBAO" -> "智游宝出票";
            case "LOCAL_FAST_PASS", "LOCAL_FAST_PASS_VOUCHER" -> "本地快速通出码";
            case "APK" -> "扫主码核销";
            default -> "会员券 POS 核销";
        };
    }

    private String detailKind(String fulfillmentType, String itemType) {
        if ("MEMBER_COUPON".equalsIgnoreCase(fulfillmentType)) {
            return "COUPON";
        }
        if ("TICKET".equalsIgnoreCase(itemType) || "ZHIYOUBAO".equalsIgnoreCase(fulfillmentType)) {
            return "TICKET";
        }
        if (isLocalFastPassItem(itemType, fulfillmentType)) {
            return "TICKET";
        }
        return "SERVICE";
    }

    private Map<String, Object> couponVoucher(
            Map<String, Object> stored,
            Map<String, Object> qr,
            String couponNo,
            String itemStatus
    ) {
        String ticketStatus = "USED".equalsIgnoreCase(defaultText(itemStatus, "UNUSED")) ? "USED" : "WAIT_USE";
        Map<String, Object> voucher = new LinkedHashMap<>();
        voucher.put("source", "COUPON");
        voucher.put("ticketCode", couponNo);
        voucher.put("voucherCode", couponNo);
        voucher.put("qrCodePayload", firstText(stringValue(qr.get("qrCodePayload")), couponNo));
        voucher.put("codeImage", normalizeCodeImage(stringValue(qr.get("codeImage"))));
        voucher.put("qrImage", normalizeCodeImage(firstText(
                stringValue(qr.get("qrImage")),
                stringValue(qr.get("codeImage"))
        )));
        voucher.put("ticketStatus", ticketStatus);
        voucher.put("usedNum", "USED".equals(ticketStatus) ? 1 : 0);
        voucher.put("totalNum", 1);
        voucher.put("productName", firstText(stringValue(stored.get("itemName")), "餐饮券"));
        voucher.put("itemName", voucher.get("productName"));
        return voucher;
    }

    private Map<String, String> couponStatuses(List<PackageFulfillmentRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        LinkedHashSet<String> couponNos = new LinkedHashSet<>();
        for (PackageFulfillmentRow row : rows) {
            if (row == null || !"MEMBER_COUPON".equalsIgnoreCase(defaultText(row.fulfillmentType(), ""))) {
                continue;
            }
            String couponNo = firstText(row.couponNo(), stringValue(readObjectMap(row.payload()).get("couponNo")));
            if (StringUtils.hasText(couponNo)) {
                couponNos.add(couponNo);
            }
        }
        if (couponNos.isEmpty()) {
            return Map.of();
        }
        List<OrderLifecycleMapper.CouponStatusRow> found = lifecycleMapper.findCouponStatuses(List.copyOf(couponNos));
        if (found == null || found.isEmpty()) {
            return Map.of();
        }
        Map<String, String> statuses = new LinkedHashMap<>();
        for (OrderLifecycleMapper.CouponStatusRow row : found) {
            if (row != null && StringUtils.hasText(row.couponNo()) && StringUtils.hasText(row.couponStatus())) {
                statuses.put(row.couponNo(), row.couponStatus());
            }
        }
        return statuses;
    }

    private String couponStatusOf(PackageFulfillmentRow row, Map<String, String> couponStatuses) {
        if (row == null || couponStatuses == null || couponStatuses.isEmpty()) {
            return null;
        }
        String couponNo = firstText(row.couponNo(), stringValue(readObjectMap(row.payload()).get("couponNo")));
        return StringUtils.hasText(couponNo) ? couponStatuses.get(couponNo) : null;
    }

    private String resolveStatus(
            PackageFulfillmentRow row,
            String fulfillmentType,
            String itemType,
            FulfillmentRow ticketFulfillment,
            String orderStatus,
            String refundStatus,
            boolean wholeOrderRefundApplying
    ) {
        return resolveStatus(
                row,
                fulfillmentType,
                itemType,
                ticketFulfillment,
                orderStatus,
                refundStatus,
                wholeOrderRefundApplying,
                null
        );
    }

    private String resolveStatus(
            PackageFulfillmentRow row,
            String fulfillmentType,
            String itemType,
            FulfillmentRow ticketFulfillment,
            String orderStatus,
            String refundStatus,
            boolean wholeOrderRefundApplying,
            String couponStatus
    ) {
        if (row.usedQuantity() >= row.quantity() && row.quantity() > 0) {
            return "USED";
        }
        if (row.usedQuantity() > 0) {
            return "PARTIAL";
        }
        if ("MEMBER_COUPON".equalsIgnoreCase(fulfillmentType) && "USED".equalsIgnoreCase(firstText(couponStatus))) {
            return "USED";
        }
        if ("FAILED".equalsIgnoreCase(row.status())) {
            return "FAILED";
        }
        if (usesParentTicket(fulfillmentType, itemType) && ticketFailed(ticketFulfillment)) {
            return "FAILED";
        }
        if ("REFUNDED".equalsIgnoreCase(row.status())) {
            return "REFUNDED";
        }
        if (isOrderRefunded(orderStatus, refundStatus)) {
            return "REFUNDED";
        }
        if (wholeOrderRefundApplying) {
            return "REFUND_APPLYING";
        }
        if ("REFUNDING".equalsIgnoreCase(row.status())) {
            return "REFUNDING";
        }
        return defaultText(row.status(), "UNUSED");
    }

    private String statusText(
            String status,
            String itemType,
            int usedQuantity,
            int quantity,
            FulfillmentRow ticketFulfillment
    ) {
        return switch (defaultText(status, "UNUSED").toUpperCase(Locale.ROOT)) {
            case "USED" -> "TICKET".equalsIgnoreCase(itemType) ? "已入园" : "已使用";
            case "PARTIAL" -> "TICKET".equalsIgnoreCase(itemType)
                    ? "部分入园"
                    : "已用 " + usedQuantity + "/" + quantity;
            case "FAILED" -> firstText(
                    ticketFulfillment == null ? null : ticketFulfillment.errorMessage(),
                    "出票失败"
            );
            case "REFUNDED" -> "已退款";
            case "REFUNDING" -> "退款中";
            case "REFUND_APPLYING" -> "退款申请中";
            case "EXPIRED" -> "已失效";
            default -> unusedPackageItemStatusText(itemType);
        };
    }

    private String unusedPackageItemStatusText(String itemType) {
        return "TICKET".equalsIgnoreCase(firstText(itemType)) ? "待入园" : "待使用";
    }

    private String packageItemRefundText(String status, boolean gift) {
        return switch (defaultText(status, "UNUSED").toUpperCase(Locale.ROOT)) {
            case "REFUNDED" -> "已退款";
            case "REFUNDING" -> "退款中";
            case "REFUND_APPLYING" -> "退款申请中";
            case "USED", "PARTIAL" -> "已使用不可退";
            case "FAILED" -> "出票失败不可退";
            default -> gift ? "赠送项目不退款" : "可退款";
        };
    }

    private boolean isOrderRefunded(String orderStatus, String refundStatus) {
        return "REFUNDED".equalsIgnoreCase(firstText(orderStatus))
                || "REFUNDED".equalsIgnoreCase(firstText(refundStatus));
    }

    private boolean isWholeOrderRefundApplying(OrderRow row, String parentOrderNo) {
        if (row == null || isOrderRefunded(row.orderStatus(), row.refundStatus())) {
            return false;
        }
        String orderStatus = firstText(row.orderStatus()).toUpperCase(Locale.ROOT);
        if (List.of("REFUND_REQUESTED", "AFTER_SALE").contains(orderStatus)) {
            return !hasPartialPackageRefundSelection(parentOrderNo);
        }
        AftersaleApplicationRow application = lifecycleMapper.findLatestRefundApplication(parentOrderNo);
        if (application == null || !isPendingRefundReview(application.aftersaleStatus())) {
            return false;
        }
        return !hasPartialPackageRefundSelection(application);
    }

    private boolean isPendingRefundReview(String aftersaleStatus) {
        String normalized = firstText(aftersaleStatus).replace("-", "_").toLowerCase(Locale.ROOT);
        return "pendingreview".equals(normalized) || "pending_review".equals(normalized);
    }

    private boolean hasPartialPackageRefundSelection(String parentOrderNo) {
        AftersaleApplicationRow application = lifecycleMapper.findLatestRefundApplication(parentOrderNo);
        return hasPartialPackageRefundSelection(application);
    }

    private boolean hasPartialPackageRefundSelection(AftersaleApplicationRow application) {
        if (application == null) {
            return false;
        }
        Map<String, Object> payload = readObjectMap(application.payload());
        Object raw = payload.get("packageRefundItems");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return false;
        }
        return true;
    }

    private String plainDisplayText(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        return raw.replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("<[^>]+>", "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .trim();
    }

    private long parseLongAmount(Object value) {
        if (value instanceof Number number) {
            return Math.max(number.longValue(), 0L);
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Math.max(Long.parseLong(text.trim()), 0L);
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    private String packageItemTrackText(
            Map<String, Object> item,
            String status,
            String fulfillmentType,
            String couponNo,
            FulfillmentRow ticketFulfillment
    ) {
        String name = firstText(stringValue(item.get("itemName")), stringValue(item.get("itemNo")));
        if ("FAILED".equalsIgnoreCase(status)) {
            return name + "：" + firstText(
                    ticketFulfillment == null ? null : ticketFulfillment.errorMessage(),
                    "出票失败"
            );
        }
        if ("MEMBER_COUPON".equalsIgnoreCase(firstText(fulfillmentType, ""))) {
            return StringUtils.hasText(couponNo) ? name + "，券号 " + couponNo : name + "，待发券";
        }
        if (isLocalFastPassItem(stringValue(item.get("itemType")), fulfillmentType)
                || "LOCAL_FAST_PASS".equalsIgnoreCase(firstText(fulfillmentType, ""))) {
            String ticketNo = firstText(stringValue(item.get("ticketNo")), stringValue(item.get("qrCodePayload")));
            return StringUtils.hasText(ticketNo) ? name + "，快速通码 " + ticketNo : name + "，本地快速通出码";
        }
        if ("APK".equalsIgnoreCase(firstText(fulfillmentType, ""))) {
            return name + "，扫主码核销";
        }
        if ("ZHIYOUBAO".equalsIgnoreCase(firstText(fulfillmentType, ""))) {
            return name + "，智游宝出主码";
        }
        return name;
    }

    private boolean usesParentTicket(String fulfillmentType, String itemType) {
        if (isLocalFastPassItem(itemType, fulfillmentType)) {
            return false;
        }
        return "ZHIYOUBAO".equalsIgnoreCase(firstText(fulfillmentType, ""))
                || "TICKET".equalsIgnoreCase(firstText(itemType, ""));
    }

    private boolean isLocalFastPassItem(String itemType, String fulfillmentType) {
        String type = defaultText(itemType, "").toUpperCase(Locale.ROOT);
        if (LOCAL_FAST_PASS_ITEM_TYPES.contains(type)) {
            return true;
        }
        String fulfillment = defaultText(fulfillmentType, "").toUpperCase(Locale.ROOT);
        return "LOCAL_FAST_PASS".equals(fulfillment) || "LOCAL_FAST_PASS_VOUCHER".equals(fulfillment);
    }

    private String resolveFulfillmentType(TicketProductView.PackageItem item) {
        if (item == null) {
            return "MEMBER_COUPON";
        }
        if (isLocalFastPassItem(item.itemType(), item.fulfillmentType())) {
            return "LOCAL_FAST_PASS";
        }
        return defaultText(item.fulfillmentType(), "MEMBER_COUPON");
    }

    private String normalizeFulfillmentType(String fulfillmentType, String itemType) {
        if (isLocalFastPassItem(itemType, fulfillmentType)) {
            return "LOCAL_FAST_PASS";
        }
        return defaultText(fulfillmentType, "MEMBER_COUPON");
    }

    private void issueLocalFastPass(OrderRow parent, TicketProductView.PackageItem item, Map<String, Object> payload) {
        LocalDate visitDate = resolveVisitDate(parent);
        int ticketCount = Math.max(item.quantity(), 1);
        String productCode = firstText(item.refProductCode(), item.itemNo());
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        List<String> ticketNos = new ArrayList<>();
        List<Map<String, Object>> issuedTickets = new ArrayList<>();
        String primaryTicketNo = null;
        String primaryCodeImage = null;
        String primaryQrPayload = null;
        for (int index = 1; index <= ticketCount; index++) {
            String ticketNo = BusinessNoGenerator.nextOrderRelatedNo("TK");
            String qrCodePayload = ticketNo;
            String codeImage = generateLocalTicketQrCodeImage(qrCodePayload);
            String fulfillmentNo = BusinessNoGenerator.nextOrderRelatedNo("FF");
            String lineNo = ticketCount == 1
                    ? "PKG-" + defaultText(item.itemNo(), "ITEM")
                    : "PKG-" + defaultText(item.itemNo(), "ITEM") + "-" + index;
            Map<String, Object> voucherPayload = new LinkedHashMap<>();
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("ticketCode", ticketNo);
            fields.put("voucherCode", ticketNo);
            fields.put("qrCodePayload", qrCodePayload);
            fields.put("codeImage", codeImage);
            fields.put("ticketStatus", "WAIT_USE");
            fields.put("usedNum", "0");
            fields.put("totalNum", "1");
            fields.put("orderCode", parent.orderNo());
            fields.put("subOrderCode", lineNo);
            fields.put("visitDate", visitDate.toString());
            String localProductType = resolveLocalFastPassProductType(item.itemType());
            fields.put("productType", localProductType);
            fields.put("categorySection", localProductType);
            fields.put("packageItemNo", defaultText(item.itemNo(), ""));
            fields.put("packageItemType", defaultText(item.itemType(), ""));
            fields.put("packageTicketIndex", String.valueOf(index));
            voucherPayload.put("source", "LOCAL_FAST_PASS");
            voucherPayload.put("ticketCode", ticketNo);
            voucherPayload.put("voucherCode", ticketNo);
            voucherPayload.put("qrCodePayload", qrCodePayload);
            voucherPayload.put("codeImage", codeImage);
            voucherPayload.put("packageItemNo", defaultText(item.itemNo(), ""));
            voucherPayload.put("fields", fields);
            lifecycleMapper.insertFulfillment(
                    fulfillmentNo,
                    parent.orderNo(),
                    lineNo,
                    "TICKET",
                    "TICKET_CODE",
                    "WAIT_USE",
                    "LOCAL",
                    ticketNo,
                    ticketNo,
                    toJson(voucherPayload),
                    null
            );
            lifecycleMapper.insertTicketInstance(
                    ticketNo,
                    parent.orderNo(),
                    lineNo,
                    productCode,
                    productCode,
                    defaultText(item.itemName(), item.itemNo()),
                    "",
                    "",
                    "",
                    maskName(parent.contactName()),
                    maskName(parent.contactName()),
                    maskMobile(parent.contactPhone()),
                    "",
                    toJson(Map.of(
                            "source", "PACKAGE_LOCAL_FAST_PASS",
                            "itemNo", defaultText(item.itemNo(), ""),
                            "itemType", defaultText(item.itemType(), ""),
                            "ticketIndex", index
                    )),
                    visitDate,
                    visitDate.atTime(LocalTime.MIN).atOffset(DEFAULT_ZONE_OFFSET),
                    visitDate.plusDays(1).atTime(LocalTime.MAX).withNano(0).atOffset(DEFAULT_ZONE_OFFSET),
                    "unused",
                    qrCodePayload,
                    1,
                    1,
                    0,
                    "none",
                    "miniProgram",
                    "",
                    now,
                    toJson(Map.of(
                            "source", "LOCAL_FAST_PASS",
                            "fulfillmentNo", fulfillmentNo,
                            "lineNo", lineNo,
                            "packageItemNo", defaultText(item.itemNo(), ""),
                            "ticketIndex", index
                    )),
                    "order-service"
            );
            lifecycleMapper.insertTicketInstanceOperationLog(
                    BusinessNoGenerator.nextOrderRelatedNo("TL"),
                    ticketNo,
                    parent.orderNo(),
                    "issue",
                    "success",
                    "system",
                    "order-service",
                    "",
                    null,
                    "unused",
                    "LOCAL_FAST_PASS_ISSUE",
                    "套餐快速通自产码出票",
                    toJson(Map.of(
                            "ticketNo", ticketNo,
                            "orderNo", parent.orderNo(),
                            "itemNo", defaultText(item.itemNo(), ""),
                            "ticketIndex", index
                    )),
                    toJson(Map.of("status", "unused", "totalUseTimes", 1)),
                    now
            );
            ticketNos.add(ticketNo);
            Map<String, Object> issued = new LinkedHashMap<>();
            issued.put("ticketNo", ticketNo);
            issued.put("qrCodePayload", qrCodePayload);
            issued.put("codeImage", codeImage);
            issued.put("ticketIndex", index);
            issuedTickets.add(issued);
            if (primaryTicketNo == null) {
                primaryTicketNo = ticketNo;
                primaryCodeImage = codeImage;
                primaryQrPayload = qrCodePayload;
            }
        }
        payload.put("ticketNo", primaryTicketNo);
        payload.put("ticketNos", ticketNos);
        payload.put("tickets", issuedTickets);
        payload.put("fulfillmentNo", null);
        payload.put("qrCodePayload", primaryQrPayload);
        payload.put("codeImage", primaryCodeImage);
        payload.put("qrImage", primaryCodeImage);
        payload.put("qrSource", "LOCAL_FAST_PASS");
        payload.put("visitDate", visitDate.toString());
        payload.put("totalUseTimes", 1);
        payload.put("ticketCount", ticketCount);
    }

    private LocalDate resolveVisitDate(OrderRow parent) {
        List<OrderItemRow> items = lifecycleMapper.findOrderItems(parent.orderNo());
        if (items != null) {
            for (OrderItemRow item : items) {
                Map<String, String> attributes = readStringMap(item.attributes());
                String visitDate = firstText(attributes.get("visitDate"), attributes.get("playDate"));
                if (StringUtils.hasText(visitDate) && visitDate.length() >= 10) {
                    return LocalDate.parse(visitDate.substring(0, 10));
                }
            }
        }
        Map<String, Object> context = readObjectMap(parent.contextPayload());
        String visitDate = firstText(stringValue(context.get("visitDate")), stringValue(context.get("playDate")));
        if (StringUtils.hasText(visitDate) && visitDate.length() >= 10) {
            return LocalDate.parse(visitDate.substring(0, 10));
        }
        throw new BizException("ORDER_PACKAGE_VISIT_DATE_REQUIRED", "套餐快速通出码缺少游玩日期");
    }

    private String generateLocalTicketQrCodeImage(String payload) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 320, 320, hints);
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < matrix.getWidth(); x++) {
                for (int y = 0; y < matrix.getHeight(); y++) {
                    image.setRGB(x, y, matrix.get(x, y) ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
                }
            }
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            ImageIO.write(image, "png", outputStream);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(outputStream.toByteArray());
        } catch (WriterException | java.io.IOException exception) {
            throw new BizException("ORDER_TICKET_QR_CODE_GENERATE_FAILED", "快速通二维码生成失败");
        }
    }

    private String maskName(String value) {
        String text = defaultText(value, "").trim();
        if (text.isEmpty()) {
            return "";
        }
        if (text.length() <= 1) {
            return "*";
        }
        if (text.length() == 2) {
            return text.charAt(0) + "*";
        }
        return text.charAt(0) + "*" + text.charAt(text.length() - 1);
    }

    private String maskMobile(String value) {
        String text = defaultText(value, "").trim();
        if (text.length() < 7) {
            return "";
        }
        return text.substring(0, 3) + "****" + text.substring(text.length() - 4);
    }

    private boolean ticketFailed(FulfillmentRow ticketFulfillment) {
        if (ticketFulfillment == null || !StringUtils.hasText(ticketFulfillment.fulfillmentStatus())) {
            return false;
        }
        String status = ticketFulfillment.fulfillmentStatus().trim().toUpperCase(Locale.ROOT).replace("-", "_");
        return status.contains("FAIL") || "EXCEPTION".equals(status);
    }

    private FulfillmentRow firstTicketFulfillment(String parentOrderNo) {
        List<FulfillmentRow> rows = lifecycleMapper.findFulfillments(parentOrderNo, "TICKET", null);
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        for (FulfillmentRow row : rows) {
            if (ticketFailed(row)) {
                return row;
            }
        }
        return rows.get(0);
    }

    private String parentOrderNo(OrderRow row) {
        return row == null ? null : (StringUtils.hasText(row.parentOrderNo()) ? row.parentOrderNo() : row.orderNo());
    }

    private List<Map<String, Object>> readTravelers(String json) {
        if (!StringUtils.hasText(json)) {
            throw new BizException("ORDER_PACKAGE_TRAVELER_INVALID", "套餐必须填写出行人");
        }
        try {
            List<Map<String, Object>> travelers = objectMapper.readValue(json, OBJECT_MAP_LIST_TYPE);
            return travelers == null ? List.of() : travelers;
        } catch (RuntimeException exception) {
            throw new BizException("ORDER_PACKAGE_TRAVELER_INVALID", "套餐出行人格式不正确");
        }
    }

    private Map<String, Object> readObjectMap(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            Map<String, Object> map = objectMapper.readValue(json, OBJECT_MAP_TYPE);
            return map == null ? Map.of() : map;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String firstCover(TicketProductView product) {
        if (product == null || product.coverImages() == null || product.coverImages().isEmpty()) {
            return null;
        }
        TicketProductView.ImageAsset cover = product.coverImages().get(0);
        return cover == null ? null : cover.url();
    }

    private Map<String, String> readStringMap(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            Map<String, String> map = objectMapper.readValue(json, STRING_MAP_TYPE);
            return map == null ? Map.of() : map;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private String toJson(Map<String, ?> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (RuntimeException exception) {
            return "{}";
        }
    }

    private String firstIdNo(Map<String, Object> traveler) {
        return firstText(
                Objects.toString(traveler.get("idNo"), null),
                Objects.toString(traveler.get("idCard"), null),
                Objects.toString(traveler.get("certificateNo"), null)
        );
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private String resolveLocalFastPassProductType(String itemType) {
        return switch (defaultText(itemType, "").toUpperCase(Locale.ROOT)) {
            case "MASCOT" -> "mascot";
            case "THEATER" -> "theater";
            default -> "fastPass";
        };
    }

    private String trim(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
