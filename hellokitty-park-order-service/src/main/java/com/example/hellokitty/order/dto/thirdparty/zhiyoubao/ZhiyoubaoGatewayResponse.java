package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 智游宝通用响应。
 */
public record ZhiyoubaoGatewayResponse(
        String transactionName,
        String code,
        String description,
        String rawXml,
        Map<String, String> fields,
        List<Map<String, String>> ticketOrders,
        List<Map<String, String>> scenicOrders
) {

    public ZhiyoubaoGatewayResponse(
            String transactionName,
            String code,
            String description,
            String rawXml,
            Map<String, String> fields
    ) {
        this(transactionName, code, description, rawXml, fields, List.of(), List.of());
    }

    public boolean success() {
        return "0".equals(code);
    }

    public Optional<String> field(String name) {
        String value = fields == null ? null : fields.get(name);
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value);
    }

    public List<Map<String, String>> ticketOrdersOrEmpty() {
        return ticketOrders == null ? List.of() : ticketOrders;
    }

    public List<Map<String, String>> scenicOrdersOrEmpty() {
        return scenicOrders == null ? List.of() : scenicOrders;
    }
}
