package com.example.hellokitty.promotion.controller;

import com.example.hellokitty.promotion.service.PromotionService;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.promotion.PromotionOrderCouponFactsView;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.dto.AvailableCouponsResponse;
import com.example.hellokitty.promotion.dto.PromotionConfirmRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponAssetView;
import com.example.hellokitty.promotion.dto.PromotionCouponClaimRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponClaimResponse;
import com.example.hellokitty.promotion.dto.PromotionCouponExchangeRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponPackagesResponse;
import com.example.hellokitty.promotion.dto.PromotionCouponRefundReturnRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponRefundReturnResponse;
import com.example.hellokitty.promotion.dto.PromotionLockRequest;
import com.example.hellokitty.promotion.dto.PromotionLockResponse;
import com.example.hellokitty.promotion.dto.PromotionMemberCouponsResponse;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import com.example.hellokitty.promotion.dto.PromotionQuoteResponse;
import com.example.hellokitty.promotion.dto.PromotionReleaseRequest;
import com.example.hellokitty.promotion.dto.PromotionSnapshotResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 营销促销服务对 BFF 暴露的内部接口。
 */
@Tag(name = "Promotion 促销接口", description = "门票、乐园商城、园区餐饮统一促销试算、锁定、核销和释放")
@Validated
@RestController
@RequestMapping("/api/promotion")
public class PromotionController {

    private static final Logger log = LoggerFactory.getLogger(PromotionController.class);

    private final PromotionService promotionService;

    public PromotionController(PromotionService promotionService) {
        this.promotionService = promotionService;
    }

    @GetMapping("/status")
    @Operation(summary = "查询促销服务状态")
    public ApiResponse<ModuleStatus> status() {
        log.info("promotion.http.status");
        return ApiResponse.ok(promotionService.status());
    }

    /**
     * 促销试算，返回最优优惠方案。
     */
    @PostMapping("/quote")
    @Operation(summary = "促销试算", description = "根据 sceneType 对门票、商城、餐饮统一计算自动优惠和优惠券最优组合。")
    public ApiResponse<PromotionQuoteResponse> quote(@Valid @RequestBody PromotionQuoteRequest request) {
        log.info("promotion.quote sceneType={} itemCount={} freightAmountCent={}",
                request.sceneType(), request.items().size(), request.freightAmountCent());
        return ApiResponse.ok(promotionService.quote(request));
    }

    /**
     * 查询当前用户券资产。
     */
    @GetMapping("/member/coupons")
    @Operation(summary = "查询会员券资产", description = "由 BFF 注入 userId 后查询当前小程序用户的券资产。")
    public ApiResponse<PromotionMemberCouponsResponse> memberCoupons(
            @NotBlank(message = "用户 ID 不能为空")
            @RequestParam String userId,
            @RequestParam(required = false) PromotionSceneType sceneType,
            @RequestParam(required = false) CouponStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("promotion.member.coupons sceneType={} status={} page={} size={}", sceneType, status, page, size);
        return ApiResponse.ok(promotionService.memberCoupons(sceneType, status, userId, page, size));
    }

    /**
     * 查询当前用户单张券资产。
     */
    @GetMapping("/member/coupons/{couponNo}")
    @Operation(summary = "查询会员单张券资产", description = "由 BFF 注入 userId 后按 couponNo 查询当前小程序用户的单张券资产。")
    public ApiResponse<PromotionCouponAssetView> memberCoupon(
            @NotBlank(message = "用户 ID 不能为空")
            @RequestParam String userId,
            @NotBlank(message = "优惠券号不能为空")
            @PathVariable String couponNo
    ) {
        log.info("promotion.member.coupon couponNo={}", couponNo);
        PromotionCouponAssetView coupon = promotionService.memberCoupon(userId, couponNo);
        if (coupon == null) {
            return ApiResponse.failure("BFF_MEMBER_COUPON_NOT_FOUND", "未找到这张优惠券");
        }
        return ApiResponse.ok(coupon);
    }

    /**
     * 查询当前用户可领取券包。
     */
    @GetMapping("/member/coupon-packages")
    @Operation(summary = "查询可领取券包", description = "由 promotion 券模板同源生成可领取券包，不依赖 admin-config worker。")
    public ApiResponse<PromotionCouponPackagesResponse> couponPackages(
            @NotBlank(message = "用户 ID 不能为空")
            @RequestParam String userId,
            @RequestParam(required = false) PromotionSceneType sceneType
    ) {
        log.info("promotion.member.coupon-packages sceneType={}", sceneType);
        return ApiResponse.ok(promotionService.couponPackages(sceneType, userId));
    }

    /**
     * 领取优惠券。
     */
    @PostMapping("/coupons/claim")
    @Operation(summary = "领取优惠券", description = "按真实券模板发放用户券实例，校验库存和单用户领取限制。")
    public ApiResponse<PromotionCouponClaimResponse> claimCoupon(
            @Valid @RequestBody PromotionCouponClaimRequest request
    ) {
        log.info("promotion.coupons.claim templateNo={}", request.templateNo());
        return ApiResponse.ok(promotionService.claimCoupon(request));
    }

    /**
     * 兑换优惠券。
     */
    @PostMapping("/coupons/exchange")
    @Operation(summary = "兑换优惠券", description = "按真实兑换码占用并发放用户券实例。")
    public ApiResponse<PromotionCouponClaimResponse> exchangeCoupon(
            @Valid @RequestBody PromotionCouponExchangeRequest request
    ) {
        log.info("promotion.coupons.exchange");
        return ApiResponse.ok(promotionService.exchangeCoupon(request));
    }

    /**
     * 下单前锁定优惠方案。
     */
    @PostMapping("/lock")
    @Operation(summary = "锁定优惠", description = "下单前锁定试算快照和已使用优惠券，返回 promotionSnapshotNo。")
    public ApiResponse<PromotionLockResponse> lock(@Valid @RequestBody PromotionLockRequest request) {
        log.info("promotion.lock quoteSnapshotNo={} orderNo={}", request.quoteSnapshotNo(), request.orderNo());
        return ApiResponse.ok(promotionService.lock(request));
    }

    /**
     * 支付成功后核销优惠。
     */
    @PostMapping("/confirm")
    @Operation(summary = "核销优惠", description = "支付成功后将锁定快照改为已核销，并将优惠券改为已使用。")
    public ApiResponse<PromotionSnapshotResponse> confirm(@Valid @RequestBody PromotionConfirmRequest request) {
        log.info("promotion.confirm promotionSnapshotNo={} orderNo={} payNo={}",
                request.promotionSnapshotNo(), request.orderNo(), request.payNo());
        return ApiResponse.ok(promotionService.confirm(request));
    }

    /**
     * 订单取消或支付超时释放优惠。
     */
    @PostMapping("/release")
    @Operation(summary = "释放优惠", description = "订单取消或支付超时后释放锁定的优惠券和促销快照。")
    public ApiResponse<PromotionSnapshotResponse> release(@Valid @RequestBody PromotionReleaseRequest request) {
        log.info("promotion.release promotionSnapshotNo={} orderNo={} reason={}",
                request.promotionSnapshotNo(), request.orderNo(), request.reason());
        return ApiResponse.ok(promotionService.release(request));
    }

    /**
     * 退款成功后退回优惠券。
     */
    @PostMapping("/coupons/refund-return")
    @Operation(summary = "退款退券", description = "退款成功后按当前用户和订单号退回已核销券。")
    public ApiResponse<PromotionCouponRefundReturnResponse> refundReturnCoupons(
            @Valid @RequestBody PromotionCouponRefundReturnRequest request
    ) {
        log.info("promotion.coupons.refund-return orderNo={} refundNo={}", request.orderNo(), request.refundNo());
        return ApiResponse.ok(promotionService.refundReturnCoupons(request));
    }

    @PostMapping("/internal/coupons/issue")
    @Operation(summary = "套餐发放会员券", description = "订单支付成功后按券模板给会员发券，供 POS 核销餐饮/旅拍/商品抵扣券。")
    public ApiResponse<Map<String, Object>> issuePackageCoupons(@RequestBody Map<String, Object> request) {
        log.info("promotion.internal.coupons.issue orderNo={}", request == null ? null : request.get("orderNo"));
        return ApiResponse.ok(promotionService.issuePackageCoupons(request == null ? Map.of() : request));
    }

    @PostMapping("/internal/coupons/void-package-grant")
    @Operation(summary = "作废套餐发放券", description = "套餐整单退款成功后，作废该订单发放且尚未核销的 PACKAGE_GRANT 券。")
    public ApiResponse<Map<String, Object>> voidPackageGrantCoupons(@RequestBody Map<String, Object> request) {
        log.info("promotion.internal.coupons.void-package-grant orderNo={}", request == null ? null : request.get("orderNo"));
        return ApiResponse.ok(promotionService.voidPackageGrantCoupons(request == null ? Map.of() : request));
    }

    @PostMapping("/internal/coupons/restore-package-grant")
    @Operation(summary = "恢复套餐发放券", description = "驳回套餐退款申请后，把申请时作废且未核销的 PACKAGE_GRANT 券恢复为可用。")
    public ApiResponse<Map<String, Object>> restorePackageGrantCoupons(@RequestBody Map<String, Object> request) {
        log.info("promotion.internal.coupons.restore-package-grant orderNo={}", request == null ? null : request.get("orderNo"));
        return ApiResponse.ok(promotionService.restorePackageGrantCoupons(request == null ? Map.of() : request));
    }

    /**
     * 查询订单级优惠券事实。
     */
    @GetMapping("/orders/coupon-facts")
    @Operation(summary = "查询订单级优惠券事实", description = "按订单号和促销快照回读实际使用、锁定、释放和退款返还券号。")
    public ApiResponse<PromotionOrderCouponFactsView> orderCouponFacts(
            @NotBlank(message = "用户 ID 不能为空")
            @RequestParam String userId,
            @NotBlank(message = "订单号不能为空")
            @RequestParam String orderNo,
            @RequestParam(required = false) String promotionSnapshotNo
    ) {
        log.info("promotion.orders.coupon-facts orderNo={} promotionSnapshotNo={}", orderNo, promotionSnapshotNo);
        return ApiResponse.ok(promotionService.orderCouponFacts(userId, orderNo, promotionSnapshotNo));
    }

    /**
     * 查询用户在某个场景下的可用券。
     */
    @GetMapping("/coupons/available")
    @Operation(summary = "查询可用优惠券", description = "按促销场景和用户查询当前订单金额可用的优惠券。")
    public ApiResponse<AvailableCouponsResponse> availableCoupons(
            @RequestParam PromotionSceneType sceneType,
            @NotBlank(message = "用户 ID 不能为空")
            @RequestParam String userId,
            @Min(value = 0, message = "订单金额不能小于 0")
            @RequestParam(defaultValue = "0") long orderAmountCent,
            @RequestParam(required = false) List<String> itemIds,
            @RequestParam(required = false) List<String> skuIds,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @RequestParam(required = false) LocalDate visitDate,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @RequestParam(required = false) LocalDate checkInDate,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @RequestParam(required = false) LocalDate checkOutDate
    ) {
        log.info("promotion.coupons.available sceneType={} orderAmountCent={} itemIds={} skuIds={} visitDate={} checkInDate={} checkOutDate={}",
                sceneType, orderAmountCent, itemIds, skuIds, visitDate, checkInDate, checkOutDate);
        return ApiResponse.ok(promotionService.availableCoupons(
                sceneType,
                userId,
                orderAmountCent,
                itemIds,
                skuIds,
                visitDate,
                checkInDate,
                checkOutDate
        ));
    }
}
