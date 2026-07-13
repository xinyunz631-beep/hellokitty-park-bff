package com.example.hellokitty.thirdparty.service.pos;

import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * POS 旧 mobileapi 表单协议到内部促销协议的转换器。
 */
@Component
public class PosMobileRequestMapper {

    private static final String SOURCE = "POS_LEGACY_MOBILEAPI";

    public Map<String, Object> toQuotePayload(MultiValueMap<String, String> form, CrmMemberCodeResolveView member) {
        return toQuotePayload(form, member, false);
    }

    /**
     * 旧 POS 在退单界面仍调用 tryCalcOrder，并用负数量表示退货；会员权益试算按绝对数量计算。
     */
    public Map<String, Object> toTryCalcQuotePayload(MultiValueMap<String, String> form,
                                                     CrmMemberCodeResolveView member) {
        return toQuotePayload(form, member, true);
    }

    private Map<String, Object> toQuotePayload(MultiValueMap<String, String> form,
                                               CrmMemberCodeResolveView member,
                                               boolean normalizeReturnQuantity) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sceneType", sceneType(formValue(form, "storeType")));
        payload.put("userId", requireText(member.externalUserId(), "会员 externalUserId 为空"));
        payload.put("memberLevel", member.levelCode());
        payload.put("channel", "POS");
        payload.put("items", parseItems(
                formValue(form, "productInfo"),
                formValue(form, "storeType"),
                normalizeReturnQuantity
        ));
        payload.put("freightAmountCent", 0L);
        payload.put("selectedCouponNos", selectedCouponNos(formValue(form, "productPromoCodeId")));
        payload.put("context", context(form));
        return payload;
    }

    public List<PosMobileProductLine> parseProductInfo(String productInfo, String storeType) {
        return parseLines(productInfo, storeType, QuantityMode.POSITIVE_ONLY);
    }

    /**
     * 解析 tryCalcOrder 商品行，兼容旧 POS 退单负数量，但不改变正式下单的正数量约束。
     */
    public List<PosMobileProductLine> parseTryCalcProductInfo(String productInfo, String storeType) {
        return parseLines(productInfo, storeType, QuantityMode.ABSOLUTE);
    }

    /**
     * 解析 tryCalcOrder 返回给 POS 的商品行，保留退单负数量以便 POS 生成负应收。
     */
    public List<PosMobileProductLine> parseTryCalcResponseProductInfo(String productInfo, String storeType) {
        return parseLines(productInfo, storeType, QuantityMode.SIGNED);
    }

    private List<Map<String, Object>> parseItems(String productInfo, String storeType,
                                                 boolean normalizeReturnQuantity) {
        QuantityMode quantityMode = normalizeReturnQuantity
                ? QuantityMode.ABSOLUTE
                : QuantityMode.POSITIVE_ONLY;
        return parseLines(productInfo, storeType, quantityMode).stream()
                .map(line -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("lineNo", line.lineNo());
                    item.put("itemId", line.productId());
                    item.put("itemType", itemType(storeType));
                    item.put("itemName", line.productId());
                    item.put("categoryId", null);
                    item.put("brandId", null);
                    item.put("unitPriceCent", line.unitPriceCent());
                    item.put("quantity", line.quantity());
                    item.put("attributes", Map.of(
                            "storeType", String.valueOf(storeType),
                            "shendaRowNo", line.lineNo()
                    ));
                    return item;
                })
                .toList();
    }

    private List<PosMobileProductLine> parseLines(String productInfo, String storeType,
                                                  QuantityMode quantityMode) {
        String text = requireText(productInfo, "productInfo 不能为空");
        List<PosMobileProductLine> lines = new ArrayList<>();
        for (String rawLine : text.split("@@")) {
            if (!StringUtils.hasText(rawLine)) {
                continue;
            }
            String[] parts = rawLine.split(",");
            if (parts.length < 3) {
                throw new BizException("POS_PRODUCT_INFO_INVALID", "productInfo 明细格式错误");
            }
            String productId = requireText(parts[0], "productInfo 商品 ID 不能为空");
            int quantity = parseQuantity(parts[1], quantityMode);
            long unitPriceCent = parseAmountCent(parts[2]);
            String lineNo = parts.length >= 4 && StringUtils.hasText(parts[3])
                    ? parts[3].trim()
                    : String.valueOf(lines.size() + 1);
            lines.add(new PosMobileProductLine(lineNo, productId, quantity, unitPriceCent, itemType(storeType)));
        }
        if (lines.isEmpty()) {
            throw new BizException("POS_PRODUCT_INFO_INVALID", "productInfo 明细不能为空");
        }
        return lines;
    }

    private Map<String, String> context(MultiValueMap<String, String> form) {
        Map<String, String> context = new LinkedHashMap<>();
        context.put("storeId", defaultText(formValue(form, "productStoreId"), ""));
        context.put("storeType", defaultText(formValue(form, "storeType"), ""));
        context.put("source", SOURCE);
        return context;
    }

    private List<String> selectedCouponNos(String productPromoCodeId) {
        if (!StringUtils.hasText(productPromoCodeId)) {
            return List.of();
        }
        return List.of(productPromoCodeId.trim());
    }

    private String sceneType(String storeType) {
        if ("dinRoom".equalsIgnoreCase(defaultText(storeType, ""))) {
            return "DINING";
        }
        return "MALL";
    }

    private String itemType(String storeType) {
        if ("dinRoom".equalsIgnoreCase(defaultText(storeType, ""))) {
            return "DISH";
        }
        return "SKU";
    }

    private String formValue(MultiValueMap<String, String> form, String key) {
        return form == null ? null : form.getFirst(key);
    }

    private String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("POS_MOBILE_API_REQUEST_INVALID", message);
        }
        return value.trim();
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private int parseQuantity(String value, QuantityMode quantityMode) {
        try {
            int quantity = new BigDecimal(requireText(value, "productInfo 数量不能为空")).intValueExact();
            if (quantity < 0 && quantityMode == QuantityMode.ABSOLUTE) {
                quantity = Math.negateExact(quantity);
            }
            if (quantity == 0 || (quantity < 0 && quantityMode == QuantityMode.POSITIVE_ONLY)) {
                throw new ArithmeticException("quantity must be positive");
            }
            return quantity;
        } catch (ArithmeticException exception) {
            throw new BizException("POS_PRODUCT_INFO_INVALID", "productInfo 数量格式错误");
        }
    }

    private long parseAmountCent(String value) {
        try {
            return new BigDecimal(requireText(value, "productInfo 单价不能为空"))
                    .movePointRight(2)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
        } catch (ArithmeticException exception) {
            throw new BizException("POS_PRODUCT_INFO_INVALID", "productInfo 单价格式错误");
        }
    }

    private enum QuantityMode {
        POSITIVE_ONLY,
        ABSOLUTE,
        SIGNED
    }
}
