package com.example.hellokitty.bff.controller.hotel;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.hotel.BffHotelDetailResponse;
import com.example.hellokitty.bff.hotel.BffHotelInventoryDayView;
import com.example.hellokitty.bff.hotel.BffHotelProfileView;
import com.example.hellokitty.bff.hotel.BffHotelRoomView;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序酒店展示和可订房态接口。
 */
@Tag(name = "BFF 酒店接口", description = "小程序酒店列表、房型价规和房态库存读取入口")
@RestController
@RequestMapping("/api/bff/hotels")
public class BffHotelController {

    private static final Logger log = LoggerFactory.getLogger(BffHotelController.class);

    private final AdminConfigClient adminConfigClient;

    public BffHotelController(AdminConfigClient adminConfigClient) {
        this.adminConfigClient = adminConfigClient;
    }

    @GetMapping
    @Operation(summary = "查询酒店列表", description = "小程序酒店首页使用，只返回后台已发布酒店资料。")
    @RateLimited(resource = "bff-hotel-list")
    public ApiResponse<PageResult<BffHotelProfileView>> hotels(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("bff.hotels.list keyword={} page={} size={}", keyword, resolvedPage, resolvedSize);
        return adminConfigClient.miniProgramHotels(keyword, resolvedPage, resolvedSize);
    }

    @GetMapping("/{hotelId}")
    @Operation(summary = "查询酒店详情", description = "返回酒店资料和可售房型价规，前端下单时使用 hotelId、roomTypeId 和 ratePlanId。")
    @RateLimited(resource = "bff-hotel-detail")
    public ApiResponse<BffHotelDetailResponse> hotel(@PathVariable String hotelId) {
        log.info("bff.hotels.detail hotelId={}", hotelId);
        BffHotelProfileView profile = requireOk(adminConfigClient.miniProgramHotel(hotelId));
        List<BffHotelRoomView> rooms = requireOk(adminConfigClient.miniProgramHotelRooms(hotelId, null, null));
        return ApiResponse.ok(new BffHotelDetailResponse(profile, rooms));
    }

    @GetMapping("/{hotelId}/rooms")
    @Operation(summary = "查询酒店可售房型", description = "返回房型和可售价规；日期库存以房态接口和确认单二次校验为准。")
    @RateLimited(resource = "bff-hotel-room-list")
    public ApiResponse<List<BffHotelRoomView>> rooms(
            @PathVariable String hotelId,
            @RequestParam(required = false) String checkInDate,
            @RequestParam(required = false) String checkOutDate
    ) {
        log.info("bff.hotels.rooms hotelId={} checkInDate={} checkOutDate={}", hotelId, checkInDate, checkOutDate);
        return adminConfigClient.miniProgramHotelRooms(hotelId, checkInDate, checkOutDate);
    }

    @GetMapping("/{hotelId}/inventory")
    @Operation(summary = "查询酒店房态日历", description = "按酒店、房型、价规和日期查询可售库存，前端选房和确认单前使用。")
    @RateLimited(resource = "bff-hotel-inventory-list")
    public ApiResponse<PageResult<BffHotelInventoryDayView>> inventory(
            @PathVariable String hotelId,
            @RequestParam(required = false) String roomTypeId,
            @RequestParam(required = false) String ratePlanId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("bff.hotels.inventory hotelId={} roomTypeId={} ratePlanId={} startDate={} endDate={} page={} size={}",
                hotelId, roomTypeId, ratePlanId, startDate, endDate, resolvedPage, resolvedSize);
        return adminConfigClient.miniProgramHotelInventory(
                hotelId,
                roomTypeId,
                ratePlanId,
                startDate,
                endDate,
                resolvedPage,
                resolvedSize
        );
    }

    private <T> T requireOk(ApiResponse<T> response) {
        if (response == null || !response.success()) {
            throw new BizException("BFF_HOTEL_SOURCE_UNAVAILABLE", response == null ? "admin-config 服务无响应" : response.message());
        }
        return response.data();
    }
}
