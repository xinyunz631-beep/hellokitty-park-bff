package com.example.hellokitty.bff.client;

import com.example.hellokitty.bff.hotel.BffHotelInventoryDayView;
import com.example.hellokitty.bff.hotel.BffHotelProfileView;
import com.example.hellokitty.bff.hotel.BffHotelRoomView;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.bff.verifier.BffCouponVerificationResponse;
import com.example.hellokitty.bff.verifier.BffTicketVerificationResponse;
import com.example.hellokitty.bff.verifier.BffVerifierLoginRequest;
import com.example.hellokitty.bff.verifier.BffVerifierSessionView;
import com.example.hellokitty.bff.verifier.BffVerifyCouponRequest;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.order.OrderCancelRequest;
import com.example.hellokitty.common.order.OrderAggregateCountsView;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderCreateResult;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderPaymentStartedRequest;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.common.order.OrderStatusCountsView;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.common.order.OrderView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 订单服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-order-service", path = "/api/order")
public interface OrderClient extends ModuleStatusClient {

    @PostMapping("/orders")
    ApiResponse<OrderView> create(@RequestBody OrderCreateRequest request);

    @PostMapping("/orders/confirm")
    ApiResponse<OrderConfirmResponse> confirm(
            @RequestParam("userId") String userId,
            @RequestBody OrderUnifiedRequest request
    );

    @PostMapping("/orders/unified")
    ApiResponse<OrderCreateResult> createUnified(
            @RequestParam("userId") String userId,
            @RequestParam("platform") String platform,
            @RequestParam("appId") String appId,
            @RequestParam("externalUserId") String externalUserId,
            @RequestBody OrderUnifiedRequest request
    );

    @PostMapping("/orders/{orderNo}/payment-started")
    ApiResponse<OrderView> paymentStarted(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody OrderPaymentStartedRequest request
    );

    @PostMapping("/orders/{orderNo}/cancel")
    ApiResponse<OrderOperationResponse> cancel(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody OrderCancelRequest request
    );

    @PostMapping("/orders/{orderNo}/refunds")
    ApiResponse<OrderOperationResponse> refund(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody OrderRefundRequest request
    );

    @PostMapping("/orders/{orderNo}/refund-applications")
    ApiResponse<OrderOperationResponse> createRefundApplication(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestParam(value = "source", required = false) String source,
            @RequestBody(required = false) OrderRefundRequest request
    );

    @PostMapping("/orders/{orderNo}/confirm-receive")
    ApiResponse<OrderConfirmReceiveResponse> confirmReceive(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody(required = false) OrderConfirmReceiveRequest request
    );

    @GetMapping("/orders/{orderNo}")
    ApiResponse<OrderView> detail(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId
    );

    @GetMapping("/orders/{orderNo}")
    ApiResponse<OrderView> detailForScope(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "idCard", required = false) String idCard,
            @RequestParam(value = "includeNonMemberOrders", required = false) Boolean includeNonMemberOrders
    );

    @GetMapping("/orders/{orderNo}/status-snapshot")
    ApiResponse<OrderStatusSnapshotView> statusSnapshot(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId
    );

    @GetMapping("/orders/{orderNo}/package-items/{itemNo}")
    ApiResponse<Map<String, Object>> packageItemDetail(
            @PathVariable("orderNo") String orderNo,
            @PathVariable("itemNo") String itemNo,
            @RequestParam("userId") String userId,
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "idCard", required = false) String idCard,
            @RequestParam(value = "includeNonMemberOrders", required = false) Boolean includeNonMemberOrders
    );

    /**
     * 主动查询智游宝订单详情并同步本地核销状态。
     */
    @GetMapping("/thirdparty/zhiyoubao/orders/{orderCode}/check-status")
    ApiResponse<Map<String, Object>> syncZhiyoubaoStatus(
            @PathVariable("orderCode") String orderCode
    );

    @GetMapping("/orders")
    ApiResponse<OrderPageResult<OrderView>> list(
            @RequestParam("userId") String userId,
            @RequestParam(value = "sceneType", required = false) String sceneType,
            @RequestParam(value = "startAt", required = false) String startAt,
            @RequestParam(value = "endAt", required = false) String endAt,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/orders")
    ApiResponse<OrderPageResult<OrderView>> listForScope(
            @RequestParam("userId") String userId,
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "idCard", required = false) String idCard,
            @RequestParam(value = "includeNonMemberOrders", required = false) Boolean includeNonMemberOrders,
            @RequestParam(value = "sceneType", required = false) String sceneType,
            @RequestParam(value = "startAt", required = false) String startAt,
            @RequestParam(value = "endAt", required = false) String endAt,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/orders")
    ApiResponse<OrderPageResult<OrderView>> listForScope(
            @RequestParam("userId") String userId,
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "idCard", required = false) String idCard,
            @RequestParam(value = "includeNonMemberOrders", required = false) Boolean includeNonMemberOrders,
            @RequestParam(value = "sceneType", required = false) String sceneType,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "startAt", required = false) String startAt,
            @RequestParam(value = "endAt", required = false) String endAt,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/orders/aggregate-counts")
    ApiResponse<OrderAggregateCountsView> aggregateCountsForScope(
            @RequestParam("userId") String userId,
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "idCard", required = false) String idCard,
            @RequestParam(value = "includeNonMemberOrders", required = false) Boolean includeNonMemberOrders,
            @RequestParam(value = "sceneType", required = false) String sceneType,
            @RequestParam(value = "startAt", required = false) String startAt,
            @RequestParam(value = "endAt", required = false) String endAt
    );

    @GetMapping("/orders/status-counts")
    ApiResponse<OrderStatusCountsView> statusCounts(@RequestParam("userId") String userId);

    @GetMapping("/runtime/hotels")
    ApiResponse<PageResult<BffHotelProfileView>> miniProgramHotels(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/hotels/{hotelId}")
    ApiResponse<BffHotelProfileView> miniProgramHotel(@PathVariable("hotelId") String hotelId);

    @GetMapping("/runtime/hotels/{hotelId}/rooms")
    ApiResponse<List<BffHotelRoomView>> miniProgramHotelRooms(
            @PathVariable("hotelId") String hotelId,
            @RequestParam(value = "checkInDate", required = false) String checkInDate,
            @RequestParam(value = "checkOutDate", required = false) String checkOutDate
    );

    @GetMapping("/runtime/hotels/{hotelId}/inventory")
    ApiResponse<PageResult<BffHotelInventoryDayView>> miniProgramHotelInventory(
            @PathVariable("hotelId") String hotelId,
            @RequestParam(value = "roomTypeId", required = false) String roomTypeId,
            @RequestParam(value = "ratePlanId", required = false) String ratePlanId,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/tickets/products")
    ApiResponse<PageResult<BffTicketRecords.ProductView>> miniProgramTicketProducts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "productType", required = false) String productType,
            @RequestParam(value = "categorySection", required = false) String categorySection,
            @RequestParam(value = "visitDate", required = false) String visitDate,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/tickets/products/{productCode}")
    ApiResponse<BffTicketRecords.ProductView> miniProgramTicketProduct(@PathVariable("productCode") String productCode);

    @GetMapping("/runtime/tickets/packages/{productCode}")
    ApiResponse<BffTicketRecords.ProductView> miniProgramTicketPackage(
            @PathVariable("productCode") String productCode,
            @RequestParam(value = "visitDate", required = false) String visitDate
    );

    @GetMapping("/runtime/tickets/products/{productCode}/calendar")
    ApiResponse<PageResult<BffTicketRecords.InventoryDayView>> miniProgramTicketCalendar(
            @PathVariable("productCode") String productCode,
            @RequestParam(value = "skuId", required = false) String skuId,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @PostMapping("/runtime/tickets/products/calendar-batch")
    ApiResponse<BffTicketRecords.CalendarBatchResponse> miniProgramTicketCalendarBatch(
            @RequestBody BffTicketRecords.CalendarBatchRequest request
    );

    @GetMapping("/runtime/tickets/booking-window")
    ApiResponse<BffTicketRecords.BookingWindowView> miniProgramTicketBookingWindow();

    @PostMapping("/runtime/tickets/checkout/available-dates")
    ApiResponse<BffTicketRecords.CheckoutAvailableDatesResponse> miniProgramTicketCheckoutAvailableDates(
            @RequestBody BffTicketRecords.CheckoutAvailableDatesRequest request
    );

    @GetMapping("/runtime/members/annual-cards")
    ApiResponse<Map<String, Object>> miniProgramAnnualCards(
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "externalUserId", required = false) String externalUserId,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/members/annual-cards/{cardId}")
    ApiResponse<Map<String, Object>> miniProgramAnnualCard(
            @PathVariable("cardId") String cardId,
            @RequestParam(value = "externalUserId", required = false) String externalUserId
    );

    @GetMapping("/runtime/mall/products")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallProducts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "categoryId", required = false) String categoryId,
            @RequestParam(value = "merchantId", required = false) String merchantId,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/mall/products/{id}")
    ApiResponse<Map<String, Object>> miniProgramMallProduct(@PathVariable("id") String id);

    @GetMapping("/runtime/mall/categories/tree")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallCategoryTree(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/mall/recommendations")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallRecommendations(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "placement", required = false) String placement,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/mall/gifts")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramMallGifts(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/runtime/orders/reviews")
    ApiResponse<PageResult<Map<String, Object>>> miniProgramOrderReviews(
            @RequestParam(value = "memberNo", required = false) String memberNo,
            @RequestParam(value = "orderNo", required = false) String orderNo,
            @RequestParam(value = "itemId", required = false) String itemId,
            @RequestParam(value = "businessType", required = false) String businessType,
            @RequestParam(value = "reviewStatus", required = false) String reviewStatus,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @PostMapping("/runtime/orders/reviews")
    ApiResponse<Map<String, Object>> createMiniProgramOrderReview(@RequestBody Map<String, Object> request);

    @PostMapping("/runtime/verifier/auth/login")
    ApiResponse<BffVerifierSessionView> verifierLogin(@RequestBody BffVerifierLoginRequest request);

    @PostMapping("/runtime/verifier/coupon-verifications/verify")
    ApiResponse<BffCouponVerificationResponse> verifyCoupon(@RequestBody BffVerifyCouponRequest request);

    @GetMapping("/runtime/verifier/coupon-verifications")
    ApiResponse<List<BffCouponVerificationResponse>> couponVerificationRecords(
            @RequestParam("page") int page,
            @RequestParam("pageSize") int pageSize,
            @RequestParam("deviceNo") String deviceNo
    );

    @PostMapping("/runtime/verifier/ticket-verifications/verify")
    ApiResponse<BffTicketVerificationResponse> verifyTicket(@RequestBody BffVerifyCouponRequest request);

    @GetMapping("/runtime/verifier/ticket-verifications")
    ApiResponse<List<BffTicketVerificationResponse>> ticketVerificationRecords(
            @RequestParam("page") int page,
            @RequestParam("pageSize") int pageSize,
            @RequestParam("deviceNo") String deviceNo,
            @RequestParam("verificationDate") String verificationDate
    );
}
