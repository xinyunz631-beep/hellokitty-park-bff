package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.bff.hotel.BffHotelInventoryDayView;
import com.example.hellokitty.bff.hotel.BffHotelProfileView;
import com.example.hellokitty.bff.hotel.BffHotelRoomView;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.bff.verifier.BffCouponVerificationResponse;
import com.example.hellokitty.bff.verifier.BffVerifyCouponRequest;
import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 后台配置服务的 Feign 客户端。
 *
 * <p>BFF 不再依赖 admin-config-service 的 jar，
 * 仅通过该客户端访问它暴露的 HTTP 接口。</p>
 */
@FeignClient(
        name = "hellokitty-park-admin-config-service",
        path = "/api/admin-config"
)
public interface AdminConfigClient extends ModuleStatusClient {

    /**
     * 查询后台默认配置。
     */
    @GetMapping("/defaults")
    ApiResponse<AdminConfigSnapshot> defaults();

    /**
     * 查询 CMS 资源位可见列表。
     */
    @GetMapping("/cms/resources/active")
    ApiResponse<List<CmsResourceSlotView>> activeCmsResources(
            @RequestParam("sceneType") String sceneType,
            @RequestParam("pageCode") String pageCode
    );

    /**
     * 查询单个 CMS 资源位。
     */
    @GetMapping("/cms/resources/{slotCode}")
    ApiResponse<CmsResourceSlotView> cmsResource(@PathVariable("slotCode") String slotCode);

    /**
     * 查询小程序广告公开聚合数据。
     */
    @GetMapping("/content/mini-program/ads")
    ApiResponse<MiniProgramAdPageAdsResponse> miniProgramAds(@RequestParam("pagecode") String pagecode);

    /**
     * 按资源位查询小程序可见广告。
     */
    @GetMapping("/content/mini-program/slots/{slotCode}/ads")
    ApiResponse<List<MiniProgramAdView>> miniProgramSlotAds(@PathVariable("slotCode") String slotCode);

    /**
     * 查询单个小程序可见广告。
     */
    @GetMapping("/content/mini-program/ads/{adNo}")
    ApiResponse<MiniProgramAdView> miniProgramAd(@PathVariable("adNo") String adNo);

    /**
     * 查询 CRM 会员功能入口启用配置。
     */
    @GetMapping("/crm/entries/items/active")
    ApiResponse<List<CrmEntryConfigItemView>> activeCrmEntryItems(@RequestParam("itemType") String itemType);

    /**
     * 查询单个 CRM 会员功能入口配置。
     */
    @GetMapping("/crm/entries/items/{itemNo}")
    ApiResponse<CrmEntryConfigItemView> crmEntryItem(@PathVariable("itemNo") String itemNo);

    /**
     * 查询小程序可领取营销活动。
     */
    @GetMapping("/mini-program/marketing/claim-activities/{activityId}")
    ApiResponse<Map<String, Object>> miniProgramClaimActivity(@PathVariable("activityId") String activityId);

    /**
     * 查询当前会员待展示新人礼。
     */
    @GetMapping("/mini-program/marketing/new-user-gift")
    ApiResponse<Map<String, Object>> currentNewUserGift(@RequestParam("memberNo") String memberNo);

    /**
     * 触发新人注册礼。
     */
    @PostMapping("/mini-program/marketing/new-user-gift/trigger")
    ApiResponse<Map<String, Object>> triggerNewUserGift(@RequestBody Map<String, Object> payload);

    /**
     * 回写新人礼弹窗状态。
     */
    @PostMapping("/mini-program/marketing/new-user-gift/{activityId}/confirm")
    ApiResponse<Map<String, Object>> confirmNewUserGift(
            @PathVariable("activityId") String activityId,
            @RequestBody Map<String, Object> payload
    );

    /**
     * 查询小程序可见酒店列表。
     */
    @GetMapping("/mini-program/hotels")
    ApiResponse<PageResult<BffHotelProfileView>> miniProgramHotels(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询小程序可见酒店详情。
     */
    @GetMapping("/mini-program/hotels/{hotelId}")
    ApiResponse<BffHotelProfileView> miniProgramHotel(@PathVariable("hotelId") String hotelId);

    /**
     * 查询小程序可售酒店房型和价规。
     */
    @GetMapping("/mini-program/hotels/{hotelId}/rooms")
    ApiResponse<List<BffHotelRoomView>> miniProgramHotelRooms(
            @PathVariable("hotelId") String hotelId,
            @RequestParam(value = "checkInDate", required = false) String checkInDate,
            @RequestParam(value = "checkOutDate", required = false) String checkOutDate
    );

    /**
     * 查询小程序酒店房态库存日历。
     */
    @GetMapping("/mini-program/hotels/{hotelId}/inventory")
    ApiResponse<PageResult<BffHotelInventoryDayView>> miniProgramHotelInventory(
            @PathVariable("hotelId") String hotelId,
            @RequestParam(value = "roomTypeId", required = false) String roomTypeId,
            @RequestParam(value = "ratePlanId", required = false) String ratePlanId,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询小程序可见票务商品列表。
     */
    @GetMapping("/mini-program/tickets/products")
    ApiResponse<PageResult<BffTicketRecords.ProductView>> miniProgramTicketProducts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "productType", required = false) String productType,
            @RequestParam(value = "categorySection", required = false) String categorySection,
            @RequestParam(value = "visitDate", required = false) String visitDate,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询小程序可见票务商品详情。
     */
    @GetMapping("/mini-program/tickets/products/{productCode}")
    ApiResponse<BffTicketRecords.ProductView> miniProgramTicketProduct(@PathVariable("productCode") String productCode);

    /**
     * 查询小程序票务库存日历。
     */
    @GetMapping("/mini-program/tickets/products/{productCode}/calendar")
    ApiResponse<PageResult<BffTicketRecords.InventoryDayView>> miniProgramTicketCalendar(
            @PathVariable("productCode") String productCode,
            @RequestParam(value = "skuId", required = false) String skuId,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 批量查询小程序票务库存日历摘要。
     */
    @PostMapping("/mini-program/tickets/products/calendar-batch")
    ApiResponse<BffTicketRecords.CalendarBatchResponse> miniProgramTicketCalendarBatch(
            @RequestBody BffTicketRecords.CalendarBatchRequest request
    );

    /**
     * 查询当前会员年卡列表。
     */
    @GetMapping("/mini-program/members/annual-cards")
    ApiResponse<Map<String, Object>> miniProgramAnnualCards(
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "externalUserId", required = false) String externalUserId,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询会员年卡详情。
     */
    @GetMapping("/mini-program/members/annual-cards/{cardId}")
    ApiResponse<Map<String, Object>> miniProgramAnnualCard(
            @PathVariable("cardId") String cardId,
            @RequestParam(value = "externalUserId", required = false) String externalUserId
    );

    /**
     * 查询小程序可见商城商品列表。
     */
    @GetMapping("/mini-program/mall/products")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallProducts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "categoryId", required = false) String categoryId,
            @RequestParam(value = "merchantId", required = false) String merchantId,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询小程序可见商城商品详情。
     */
    @GetMapping("/mini-program/mall/products/{id}")
    ApiResponse<Map<String, Object>> miniProgramMallProduct(@PathVariable("id") String id);

    /**
     * 查询小程序可见商城分类树。
     */
    @GetMapping("/mini-program/mall/categories/tree")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallCategoryTree(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询小程序可见商城推荐位。
     */
    @GetMapping("/mini-program/mall/recommendations")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallRecommendations(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "placement", required = false) String placement,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询小程序可见商城赠品规则。
     */
    @GetMapping("/mini-program/mall/gifts")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallGifts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询商城商品配置。
     */
    @GetMapping("/mall/products")
    ApiResponse<PageResult<Map<String, Object>>> mallProducts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "publishStatus", required = false) String publishStatus,
            @RequestParam(value = "saleStatus", required = false) String saleStatus,
            @RequestParam(value = "categoryId", required = false) String categoryId,
            @RequestParam(value = "merchantId", required = false) String merchantId,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询商城商品详情。
     */
    @GetMapping("/mall/products/{id}")
    ApiResponse<Map<String, Object>> mallProduct(@PathVariable("id") String id);

    /**
     * 查询商城分类。
     */
    @GetMapping("/mall/categories")
    ApiResponse<PageResult<Map<String, Object>>> mallCategories(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "publishStatus", required = false) String publishStatus,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询商城分类树。
     */
    @GetMapping("/mall/categories/tree")
    ApiResponse<PageResult<Map<String, Object>>> mallCategoryTree(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "publishStatus", required = false) String publishStatus,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询商城推荐位。
     */
    @GetMapping("/mall/recommendations")
    ApiResponse<PageResult<Map<String, Object>>> mallRecommendations(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "publishStatus", required = false) String publishStatus,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询商城赠品规则。
     */
    @GetMapping("/mall/gifts")
    ApiResponse<PageResult<Map<String, Object>>> mallGifts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "publishStatus", required = false) String publishStatus,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 查询小程序商城订单评价。
     */
    @GetMapping("/mini-program/orders/reviews")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramOrderReviews(
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "orderNo", required = false) String orderNo,
            @RequestParam(value = "itemId", required = false) String itemId,
            @RequestParam(value = "businessType", required = false) String businessType,
            @RequestParam(value = "reviewStatus", required = false) String reviewStatus,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    /**
     * 提交小程序商城订单评价。
     */
    @PostMapping("/mini-program/orders/reviews")
    ApiResponse<Map<String, Object>> createMiniProgramOrderReview(@RequestBody Map<String, Object> request);

    /**
     * 通过后台核销服务调用智游宝核销电子券，并保留设备核销记录。
     */
    @PostMapping("/coupon-verifications/verify")
    ApiResponse<BffCouponVerificationResponse> verifyCoupon(@RequestBody BffVerifyCouponRequest request);

    /**
     * 按设备号查询后台保存的核销记录。
     */
    @GetMapping("/coupon-verifications")
    ApiResponse<List<BffCouponVerificationResponse>> couponVerificationRecords(
            @RequestParam("page") int page,
            @RequestParam("pageSize") int pageSize,
            @RequestParam("deviceNo") String deviceNo
    );

    /**
     * 通过后台核销服务核销本地快速通票码，并保留设备核销记录。
     */
    @PostMapping("/ticket-verifications/verify")
    ApiResponse<BffCouponVerificationResponse> verifyTicket(@RequestBody BffVerifyCouponRequest request);

    /**
     * 按设备号查询后台保存的快速通票码核销记录。
     */
    @GetMapping("/ticket-verifications")
    ApiResponse<List<BffCouponVerificationResponse>> ticketVerificationRecords(
            @RequestParam("page") int page,
            @RequestParam("pageSize") int pageSize,
            @RequestParam("deviceNo") String deviceNo
    );
}
