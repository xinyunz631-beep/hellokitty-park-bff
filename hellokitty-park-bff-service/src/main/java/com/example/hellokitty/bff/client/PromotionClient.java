package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.promotion.PromotionOrderCouponFactsView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 营销促销服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-promotion-service", path = "/api/promotion")
public interface PromotionClient extends ModuleStatusClient {

    /**
     * 转发促销试算请求。
     */
    @PostMapping("/quote")
    ApiResponse<Map<String, Object>> quote(@RequestBody Map<String, Object> request);

    /**
     * 转发优惠锁定请求。
     */
    @PostMapping("/lock")
    ApiResponse<Map<String, Object>> lock(@RequestBody Map<String, Object> request);

    /**
     * 转发优惠核销请求。
     */
    @PostMapping("/confirm")
    ApiResponse<Map<String, Object>> confirm(@RequestBody Map<String, Object> request);

    /**
     * 转发优惠释放请求。
     */
    @PostMapping("/release")
    ApiResponse<Map<String, Object>> release(@RequestBody Map<String, Object> request);

    /**
     * 查询会员券资产。
     */
    @GetMapping("/member/coupons")
    ApiResponse<Map<String, Object>> memberCoupons(
            @RequestParam("userId") String userId,
            @RequestParam(value = "sceneType", required = false) String sceneType,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    );

    /**
     * 查询会员单张券资产。
     */
    @GetMapping("/member/coupons/{couponNo}")
    ApiResponse<Map<String, Object>> memberCoupon(
            @RequestParam("userId") String userId,
            @PathVariable("couponNo") String couponNo
    );

    /**
     * 查询可领取券包。
     */
    @GetMapping("/member/coupon-packages")
    ApiResponse<Map<String, Object>> couponPackages(
            @RequestParam("userId") String userId,
            @RequestParam(value = "sceneType", required = false) String sceneType
    );

    /**
     * 转发领券请求。
     */
    @PostMapping("/coupons/claim")
    ApiResponse<Map<String, Object>> claimCoupon(@RequestBody Map<String, Object> request);

    /**
     * 转发兑换券请求。
     */
    @PostMapping("/coupons/exchange")
    ApiResponse<Map<String, Object>> exchangeCoupon(@RequestBody Map<String, Object> request);

    /**
     * 转发退款退券请求。
     */
    @PostMapping("/coupons/refund-return")
    ApiResponse<Map<String, Object>> refundReturnCoupons(@RequestBody Map<String, Object> request);

    /**
     * 查询订单级优惠券事实。
     */
    @GetMapping("/orders/coupon-facts")
    ApiResponse<PromotionOrderCouponFactsView> orderCouponFacts(
            @RequestParam("userId") String userId,
            @RequestParam("orderNo") String orderNo,
            @RequestParam(value = "promotionSnapshotNo", required = false) String promotionSnapshotNo
    );

    /**
     * 转发可用券查询请求。
     */
    @GetMapping("/coupons/available")
    ApiResponse<Map<String, Object>> availableCoupons(
            @RequestParam("sceneType") String sceneType,
            @RequestParam("userId") String userId,
            @RequestParam("orderAmountCent") long orderAmountCent,
            @RequestParam(value = "itemIds", required = false) java.util.List<String> itemIds,
            @RequestParam(value = "skuIds", required = false) java.util.List<String> skuIds,
            @RequestParam(value = "visitDate", required = false) String visitDate,
            @RequestParam(value = "checkInDate", required = false) String checkInDate,
            @RequestParam(value = "checkOutDate", required = false) String checkOutDate
    );

    @GetMapping("/runtime/mini-program/marketing/claim-activities/{activityId}")
    ApiResponse<Map<String, Object>> miniProgramClaimActivity(@PathVariable("activityId") String activityId);

    @GetMapping("/runtime/mini-program/marketing/claim-activities")
    ApiResponse<PageResult<Map<String, Object>>> freeClaimActivities(
            @RequestParam("userId") String userId,
            @RequestParam(value = "placement", required = false) String placement,
            @RequestParam(value = "displayTab", required = false) String displayTab,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize
    );

    @GetMapping("/runtime/mini-program/marketing/claim-activities/{activityId}")
    ApiResponse<Map<String, Object>> freeClaimActivity(
            @PathVariable("activityId") String activityId,
            @RequestParam("userId") String userId
    );

    @GetMapping("/runtime/mini-program/marketing/claim-activities/{activityId}/member-records")
    ApiResponse<PageResult<Map<String, Object>>> freeClaimActivityMemberRecords(
            @PathVariable("activityId") String activityId,
            @RequestParam("userId") String userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize
    );

    @GetMapping("/runtime/mini-program/marketing/new-user-gift")
    ApiResponse<Map<String, Object>> currentNewUserGift(@RequestParam("memberNo") String memberNo);

    @PostMapping("/runtime/mini-program/marketing/new-user-gift/trigger")
    ApiResponse<Map<String, Object>> triggerNewUserGift(@RequestBody Map<String, Object> payload);

    @PostMapping("/runtime/mini-program/marketing/new-user-gift/{activityId}/confirm")
    ApiResponse<Map<String, Object>> confirmNewUserGift(
            @PathVariable("activityId") String activityId,
            @RequestBody Map<String, Object> payload
    );
}
