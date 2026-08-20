package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.order.client.OrderPromotionClient;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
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
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 跨业态套餐支付后拆子单、发券和主码履约。
 */
@Service
public class PackageOrderFulfillmentService {

    private static final Logger log = LoggerFactory.getLogger(PackageOrderFulfillmentService.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final TypeReference<Map<String, String>> STRING_MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Map<String, Object>>> OBJECT_MAP_LIST_TYPE = new TypeReference<>() {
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

    public void validatePurchase(OrderUnifiedRequest request, LocalDate visitDate, Map<String, String> attributes, boolean creating) {
        TicketProductView product = loadProduct(firstText(attributes.get("productCode"), attributes.get("itemId")));
        if (product == null || !"package".equalsIgnoreCase(product.productType())) {
            return;
        }
        LocalDate today = LocalDate.now(DEFAULT_ZONE);
        if (!visitDate.isAfter(today)) {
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
        if (creating) {
            validateTravelers(attributes.get("travelers"), product);
        }
    }

    public void assertRefundable(String orderNo) {
        List<PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return;
        }
        boolean used = rows.stream().anyMatch(row -> row.usedQuantity() > 0 || "USED".equalsIgnoreCase(row.status())
                || "PARTIAL".equalsIgnoreCase(row.status()));
        if (used) {
            throw new BizException("ORDER_PACKAGE_PARTIAL_USED_REFUND_FORBIDDEN", "套餐已有子项核销，不能线上退款");
        }
    }

    public void fulfillAfterPaid(String orderNo, Consumer<String> ticketFulfiller) {
        OrderRow parent = lifecycleMapper.findOrderByOrderNo(orderNo);
        TicketProductView product = loadPackageProduct(orderNo);
        if (parent == null || product == null) {
            ticketFulfiller.accept(orderNo);
            return;
        }
        lifecycleMapper.updateOrderPackageLink(orderNo, null, "package");
        List<TicketProductView.PackageItem> items = product.packageItems() == null ? List.of() : product.packageItems();
        Map<String, List<TicketProductView.PackageItem>> grouped = items.stream()
                .collect(Collectors.groupingBy(TicketProductView.PackageItem::itemType, LinkedHashMap::new, Collectors.toList()));
        List<PackageFulfillmentRow> existing = lifecycleMapper.findPackageFulfillments(orderNo);
        boolean alreadySplit = existing != null && !existing.isEmpty();
        if (!alreadySplit) {
            for (Map.Entry<String, List<TicketProductView.PackageItem>> entry : grouped.entrySet()) {
                String itemType = entry.getKey();
                String childOrderNo = childOrderNo(orderNo, itemType);
                createChildOrder(parent, childOrderNo, itemType, entry.getValue());
                for (TicketProductView.PackageItem item : entry.getValue()) {
                    String couponNo = null;
                    if ("MEMBER_COUPON".equalsIgnoreCase(item.fulfillmentType())) {
                        try {
                            couponNo = issueCoupons(parent, childOrderNo, item);
                        } catch (RuntimeException exception) {
                            log.error(
                                    "order.package.coupon.issue.failed parentOrderNo={} childOrderNo={} itemNo={} error={}",
                                    orderNo,
                                    childOrderNo,
                                    item.itemNo(),
                                    exception.getMessage(),
                                    exception
                            );
                        }
                    }
                    lifecycleMapper.insertPackageFulfillment(
                            orderNo,
                            childOrderNo,
                            item.itemNo(),
                            item.itemType(),
                            item.itemName(),
                            Math.max(item.quantity(), 1),
                            defaultText(item.fulfillmentType(), "MEMBER_COUPON"),
                            verifySource(item),
                            "UNUSED",
                            couponNo,
                            toJson(Map.of("refProductCode", defaultText(item.refProductCode(), ""),
                                    "couponTemplateId", defaultText(item.couponTemplateId(), "")))
                    );
                }
            }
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
        }
        lifecycleMapper.updateStatus(
                orderNo,
                List.of("PAID", "FULFILLING", "WAIT_USE"),
                "WAIT_USE",
                "WAIT_USE",
                null,
                null
        );
        log.info("order.package.fulfilled parentOrderNo={} itemTypes={}", orderNo, grouped.keySet());
    }

    public Map<String, Object> packageDetail(OrderRow row, boolean listView) {
        if (row == null) {
            return null;
        }
        String parentOrderNo = StringUtils.hasText(row.parentOrderNo()) ? row.parentOrderNo() : row.orderNo();
        List<PackageFulfillmentRow> fulfillments = lifecycleMapper.findPackageFulfillments(parentOrderNo);
        if ((fulfillments == null || fulfillments.isEmpty()) && !"package".equalsIgnoreCase(row.orderType())) {
            TicketProductView product = loadPackageProduct(row.orderNo());
            if (product == null) {
                return null;
            }
        }
        TicketProductView product = loadPackageProduct(parentOrderNo);
        List<Map<String, Object>> items = new ArrayList<>();
        int fulfilledCount = 0;
        if (fulfillments != null) {
            for (PackageFulfillmentRow fulfillment : fulfillments) {
                String status = resolveStatus(fulfillment);
                if ("USED".equals(status)) {
                    fulfilledCount++;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("itemNo", fulfillment.itemNo());
                item.put("itemType", fulfillment.itemType());
                item.put("itemName", fulfillment.itemName());
                item.put("quantity", fulfillment.quantity());
                item.put("usedQuantity", fulfillment.usedQuantity());
                item.put("fulfillmentType", fulfillment.fulfillmentType());
                item.put("verifySource", fulfillment.verifySource());
                item.put("verifySourceText", verifySourceText(fulfillment));
                item.put("status", status);
                item.put("statusText", statusText(status, fulfillment));
                item.put("couponNo", fulfillment.couponNo());
                item.put("subOrderNo", fulfillment.childOrderNo());
                items.add(item);
            }
        }
        boolean allFulfilled = !items.isEmpty() && fulfilledCount == items.size();
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("productCode", product == null ? null : product.productCode());
        detail.put("productTitle", product == null ? null : product.title());
        detail.put("advancePurchaseText", "需提前一天购买");
        detail.put("refundRule", product == null ? "入园后不可部分退款" : firstText(product.refundRule(), "入园后不可部分退款"));
        detail.put("allFulfilled", allFulfilled);
        if (!listView) {
            detail.put("items", items);
        }
        return detail;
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
        return (int) rows.stream().filter(item -> "USED".equals(resolveStatus(item))).count();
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

    private void createChildOrder(OrderRow parent, String childOrderNo, String itemType, List<TicketProductView.PackageItem> items) {
        if (lifecycleMapper.findOrderByOrderNo(childOrderNo) != null) {
            return;
        }
        long amountCent = items.stream()
                .mapToLong(item -> Math.max(item.unitSettlePriceCent() == null ? 0L : item.unitSettlePriceCent(), 0L)
                        * Math.max(item.quantity(), 1))
                .sum();
        String sceneType = childSceneType(itemType);
        lifecycleMapper.insertOrder(
                childOrderNo,
                parent.userId(),
                parent.platform(),
                parent.appId(),
                parent.externalUserId(),
                sceneType,
                "PENDING_PAYMENT",
                parent.paymentChannel(),
                parent.channel(),
                parent.memberLevel(),
                amountCent,
                0L,
                0L,
                0L,
                amountCent,
                parent.quoteSnapshotNo(),
                parent.promotionSnapshotNo(),
                parent.selectedCouponNos(),
                toJson(Map.of("parentOrderNo", parent.orderNo(), "orderType", itemType, "packageChild", "true")),
                parent.contactName(),
                parent.contactPhone(),
                parent.remark()
        );
        lifecycleMapper.updatePaid(childOrderNo, parent.payNo(), parent.paymentChannel(), OffsetDateTime.now());
        lifecycleMapper.updateStatus(childOrderNo, List.of("PAID"), "WAIT_USE", "WAIT_USE", null, null);
        lifecycleMapper.updateOrderPackageLink(childOrderNo, parent.orderNo(), itemType);
        Map<String, String> parentAttributes = parentItemAttributes(parent.orderNo());
        int line = 1;
        for (TicketProductView.PackageItem item : items) {
            Map<String, String> attributes = new LinkedHashMap<>();
            attributes.put("itemNo", item.itemNo());
            attributes.put("fulfillmentType", defaultText(item.fulfillmentType(), ""));
            attributes.put("couponTemplateId", defaultText(item.couponTemplateId(), ""));
            attributes.put("parentOrderNo", parent.orderNo());
            if ("ZHIYOUBAO".equalsIgnoreCase(item.fulfillmentType())) {
                attributes.put("visitDate", defaultText(parentAttributes.get("visitDate"), ""));
                attributes.put("travelers", defaultText(parentAttributes.get("travelers"), ""));
                attributes.put("zhiyoubaoGoodsCode", firstText(item.refProductCode(), parentAttributes.get("zhiyoubaoGoodsCode")));
                attributes.put("productType", "package");
            }
            lifecycleMapper.insertOrderItem(
                    childOrderNo,
                    "LINE-" + line++,
                    firstText(item.refProductCode(), item.itemNo()),
                    item.itemType(),
                    item.itemName(),
                    item.itemType(),
                    null,
                    Math.max(item.unitSettlePriceCent() == null ? 0L : item.unitSettlePriceCent(), 0L),
                    Math.max(item.quantity(), 1),
                    Math.max(item.unitSettlePriceCent() == null ? 0L : item.unitSettlePriceCent(), 0L) * Math.max(item.quantity(), 1),
                    toJson(attributes)
            );
        }
    }

    private String issueCoupons(OrderRow parent, String childOrderNo, TicketProductView.PackageItem item) {
        String templateId = trim(item.couponTemplateId());
        if (templateId == null) {
            log.warn("order.package.coupon.skip itemNo={} reason=missing-template", item.itemNo());
            return null;
        }
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("userId", parent.userId());
        request.put("orderNo", childOrderNo);
        request.put("source", "PACKAGE_GRANT");
        request.put("sourceName", "套餐发放");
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

    private String childOrderNo(String parentOrderNo, String itemType) {
        return parentOrderNo + "-" + itemType;
    }

    private String childSceneType(String itemType) {
        return switch (itemType) {
            case "DINING" -> "DINING";
            case "PHOTO", "MALL_COUPON" -> "MALL";
            default -> "TICKET";
        };
    }

    private String verifySource(TicketProductView.PackageItem item) {
        return switch (defaultText(item.fulfillmentType(), "").toUpperCase(Locale.ROOT)) {
            case "ZHIYOUBAO" -> "ZHIYOUBAO";
            case "APK" -> "APK";
            default -> "POS";
        };
    }

    private String verifySourceText(PackageFulfillmentRow row) {
        return switch (defaultText(row.itemType(), "").toUpperCase(Locale.ROOT)) {
            case "DINING" -> "城堡餐厅 POS 核销";
            case "PHOTO" -> "旅拍门店核销";
            case "MALL_COUPON" -> "商品店铺 POS 核销";
            case "TICKET" -> "智游宝入园核销";
            default -> "扫主二维码核销";
        };
    }

    private String resolveStatus(PackageFulfillmentRow row) {
        if (row.usedQuantity() >= row.quantity() && row.quantity() > 0) {
            return "USED";
        }
        if (row.usedQuantity() > 0) {
            return "PARTIAL";
        }
        return defaultText(row.status(), "UNUSED");
    }

    private String statusText(String status, PackageFulfillmentRow row) {
        return switch (status) {
            case "USED" -> "已使用";
            case "PARTIAL" -> "已用 " + row.usedQuantity() + "/" + row.quantity();
            default -> "TICKET".equalsIgnoreCase(row.itemType()) ? "未入园" : "未使用";
        };
    }

    private String parentOrderNo(OrderRow row) {
        return row == null ? null : (StringUtils.hasText(row.parentOrderNo()) ? row.parentOrderNo() : row.orderNo());
    }

    private Map<String, String> parentItemAttributes(String parentOrderNo) {
        List<OrderItemRow> items = lifecycleMapper.findOrderItems(parentOrderNo);
        if (items == null || items.isEmpty()) {
            return Map.of();
        }
        return readStringMap(items.get(0).attributes());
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

    private String trim(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
