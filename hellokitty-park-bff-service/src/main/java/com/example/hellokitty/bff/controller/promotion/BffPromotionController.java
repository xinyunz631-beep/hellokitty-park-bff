package com.example.hellokitty.bff.controller.promotion;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * BFF 促销接口，只做安全校验后的内部转发。
 */
@Tag(name = "BFF 促销接口", description = "小程序门票、商城、餐饮统一促销入口")
@RestController
@RequestMapping("/api/bff/promotion")
public class BffPromotionController {

    private static final Logger log = LoggerFactory.getLogger(BffPromotionController.class);

    private final PromotionClient promotionClient;

    public BffPromotionController(PromotionClient promotionClient) {
        this.promotionClient = promotionClient;
    }

    /**
     * 转发促销试算请求。
     */
    @PostMapping("/quote")
    @Operation(summary = "促销试算", description = "BFF 校验 JWT 和请求签名后，转发到 promotion 服务计算最优优惠。")
    public ApiResponse<Map<String, Object>> quote(@RequestBody Map<String, Object> request) {
        log.info("bff.promotion.quote sceneType={} itemCount={}",
                request.get("sceneType"), collectionSize(request.get("items")));
        return promotionClient.quote(request);
    }

    /**
     * 转发优惠锁定请求。
     */
    @PostMapping("/lock")
    @Operation(summary = "锁定优惠", description = "BFF 转发到 promotion 服务锁定试算快照和优惠券。")
    public ApiResponse<Map<String, Object>> lock(@RequestBody Map<String, Object> request) {
        log.info("bff.promotion.lock quoteSnapshotNo={} orderNo={}",
                request.get("quoteSnapshotNo"), request.get("orderNo"));
        return promotionClient.lock(request);
    }

    /**
     * 转发支付成功后的优惠核销请求。
     */
    @PostMapping("/confirm")
    @Operation(summary = "核销优惠", description = "BFF 转发到 promotion 服务核销已锁定优惠。")
    public ApiResponse<Map<String, Object>> confirm(@RequestBody Map<String, Object> request) {
        log.info("bff.promotion.confirm promotionSnapshotNo={} orderNo={} payNo={}",
                request.get("promotionSnapshotNo"), request.get("orderNo"), request.get("payNo"));
        return promotionClient.confirm(request);
    }

    /**
     * 转发订单取消或支付超时释放优惠请求。
     */
    @PostMapping("/release")
    @Operation(summary = "释放优惠", description = "BFF 转发到 promotion 服务释放已锁定优惠。")
    public ApiResponse<Map<String, Object>> release(@RequestBody Map<String, Object> request) {
        log.info("bff.promotion.release promotionSnapshotNo={} orderNo={} reason={}",
                request.get("promotionSnapshotNo"), request.get("orderNo"), request.get("reason"));
        return promotionClient.release(request);
    }

    /**
     * 查询当前场景可用券。
     */
    @GetMapping("/coupons/available")
    @Operation(summary = "查询可用优惠券", description = "BFF 转发到 promotion 服务查询用户可用券。")
    public ApiResponse<Map<String, Object>> availableCoupons(
            @RequestParam String sceneType,
            @RequestParam String userId,
            @RequestParam(defaultValue = "0") long orderAmountCent
    ) {
        log.info("bff.promotion.coupons.available sceneType={} orderAmountCent={}",
                sceneType, orderAmountCent);
        return promotionClient.availableCoupons(sceneType, userId, orderAmountCent);
    }

    private int collectionSize(Object value) {
        if (value instanceof java.util.Collection<?> collection) {
            return collection.size();
        }
        return 0;
    }
}
