package com.example.hellokitty.thirdparty.service.pos;

import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PosMobileRequestMapperTest {

    @Test
    void toQuotePayloadShouldConvertDiningProductInfoAndSelectedCoupon() {
        PosMobileRequestMapper mapper = new PosMobileRequestMapper();
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("partyId", "MEMBER_CODE_TOKEN:abc");
        form.add("productInfo", "20100066527,2,50.00,1@@20300015905,1,18.00,2@@");
        form.add("productStoreId", "001");
        form.add("storeType", "dinRoom");
        form.add("productPromoCodeId", "675M9FKD");
        CrmMemberCodeResolveView member = new CrmMemberCodeResolveView(
                "MBR_1",
                "WECHAT",
                "wx-app",
                "openid-1",
                "黄强",
                "177****2750",
                "411***********2639",
                "L2",
                "高级会员"
        );

        Map<String, Object> payload = mapper.toQuotePayload(form, member);

        assertThat(payload).containsEntry("sceneType", "DINING");
        assertThat(payload).containsEntry("userId", "openid-1");
        assertThat(payload).containsEntry("memberLevel", "L2");
        assertThat(payload).containsEntry("channel", "POS");
        assertThat(payload).containsEntry("freightAmountCent", 0L);
        assertThat(payload.get("selectedCouponNos")).isEqualTo(List.of("675M9FKD"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) payload.get("items");
        assertThat(items).hasSize(2);
        assertThat(items.get(0))
                .containsEntry("lineNo", "1")
                .containsEntry("itemId", "20100066527")
                .containsEntry("itemType", "DISH")
                .containsEntry("unitPriceCent", 5000L)
                .containsEntry("quantity", 2);
        assertThat(items.get(1))
                .containsEntry("lineNo", "2")
                .containsEntry("itemId", "20300015905")
                .containsEntry("unitPriceCent", 1800L)
                .containsEntry("quantity", 1);
        @SuppressWarnings("unchecked")
        Map<String, String> context = (Map<String, String>) payload.get("context");
        assertThat(context)
                .containsEntry("storeId", "001")
                .containsEntry("storeType", "dinRoom")
                .containsEntry("source", "POS_LEGACY_MOBILEAPI");
    }

    @Test
    void tryCalcProductInfoShouldNormalizeLegacyReturnQuantity() {
        PosMobileRequestMapper mapper = new PosMobileRequestMapper();

        List<PosMobileProductLine> lines = mapper.parseTryCalcProductInfo(
                "10701049157,-1,79.00",
                "retail"
        );

        assertThat(lines).singleElement().satisfies(line -> {
            assertThat(line.productId()).isEqualTo("10701049157");
            assertThat(line.quantity()).isEqualTo(1);
            assertThat(line.unitPriceCent()).isEqualTo(7900L);
            assertThat(line.itemType()).isEqualTo("SKU");
        });
    }

    @Test
    void tryCalcResponseProductInfoShouldPreserveLegacyReturnQuantity() {
        PosMobileRequestMapper mapper = new PosMobileRequestMapper();

        List<PosMobileProductLine> lines = mapper.parseTryCalcResponseProductInfo(
                "10701049157,-1,79.00",
                "retail"
        );

        assertThat(lines).singleElement().satisfies(line -> {
            assertThat(line.productId()).isEqualTo("10701049157");
            assertThat(line.quantity()).isEqualTo(-1);
            assertThat(line.unitPriceCent()).isEqualTo(7900L);
            assertThat(line.itemType()).isEqualTo("SKU");
        });
    }

    @Test
    void orderProductInfoShouldStillRejectNegativeQuantity() {
        PosMobileRequestMapper mapper = new PosMobileRequestMapper();

        assertThatThrownBy(() -> mapper.parseProductInfo("10701049157,-1,79.00", "retail"))
                .isInstanceOf(BizException.class)
                .hasMessage("productInfo 数量格式错误");
    }
}
