package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryDayView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelProfileView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelRoomView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelSharedRecords;
import com.example.hellokitty.adminconfig.service.HotelAdminService;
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

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

/**
 * BFF 调用的 admin-config 酒店只读接口。
 */
@Tag(name = "后台酒店内部只读接口")
@RestController
@RequestMapping("/api/admin-config/mini-program/hotels")
public class InternalMiniProgramHotelController {

    private static final Logger log = LoggerFactory.getLogger(InternalMiniProgramHotelController.class);

    private static final String PUBLISHED = "published";

    private static final String ON_SALE = "onSale";

    private final HotelAdminService hotelAdminService;

    public InternalMiniProgramHotelController(HotelAdminService hotelAdminService) {
        this.hotelAdminService = hotelAdminService;
    }

    @GetMapping
    @Operation(summary = "查询小程序可见酒店列表", description = "BFF 使用，只返回已发布酒店资料。")
    @RateLimited(resource = "admin-config-http-mini-program-hotel-list")
    public ApiResponse<PageResult<HotelProfileView>> hotels(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("内部查询小程序酒店列表 keyword={} page={} size={}", keyword, page, size);
        return ApiResponse.ok(hotelAdminService.profiles(keyword, PUBLISHED, page, size));
    }

    @GetMapping("/{hotelId}")
    @Operation(summary = "查询小程序可见酒店详情", description = "BFF 使用，不可见酒店返回业务错误。")
    @RateLimited(resource = "admin-config-http-mini-program-hotel-detail")
    public ApiResponse<HotelProfileView> hotel(@PathVariable String hotelId) {
        log.info("内部查询小程序酒店详情 hotelId={}", hotelId);
        return ApiResponse.ok(requirePublishedProfile(hotelId));
    }

    @GetMapping("/{hotelId}/rooms")
    @Operation(summary = "查询小程序可售酒店房型", description = "BFF 使用，只返回已发布房型和可售价规；传入入住/离店日期时按房态可售库存过滤价规。")
    @RateLimited(resource = "admin-config-http-mini-program-hotel-room-list")
    public ApiResponse<List<HotelRoomView>> rooms(
            @PathVariable String hotelId,
            @RequestParam(required = false) String checkInDate,
            @RequestParam(required = false) String checkOutDate
    ) {
        log.info("内部查询小程序酒店房型 hotelId={} checkInDate={} checkOutDate={}", hotelId, checkInDate, checkOutDate);
        requirePublishedProfile(hotelId);
        List<HotelRoomView> rooms = visibleRooms(hotelId);
        if (!hasText(checkInDate) && !hasText(checkOutDate)) {
            return ApiResponse.ok(rooms);
        }
        return ApiResponse.ok(roomsAvailableForDates(hotelId, checkInDate, checkOutDate, rooms));
    }

    @GetMapping("/{hotelId}/inventory")
    @Operation(summary = "查询小程序酒店房态", description = "BFF 使用，只查询 onSale 房态；最终价格和库存以下单确认接口二次校验为准。")
    @RateLimited(resource = "admin-config-http-mini-program-hotel-inventory-list")
    public ApiResponse<PageResult<HotelInventoryDayView>> inventory(
            @PathVariable String hotelId,
            @RequestParam(required = false) String roomTypeId,
            @RequestParam(required = false) String ratePlanId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        log.info("内部查询小程序酒店房态 hotelId={} roomTypeId={} ratePlanId={} startDate={} endDate={} page={} size={}",
                hotelId, roomTypeId, ratePlanId, startDate, endDate, page, size);
        requirePublishedProfile(hotelId);
        return ApiResponse.ok(hotelAdminService.inventoryDays(
                hotelId,
                roomTypeId,
                ratePlanId,
                startDate,
                endDate,
                ON_SALE,
                page,
                size
        ));
    }

    private HotelProfileView requirePublishedProfile(String hotelId) {
        HotelProfileView profile = hotelAdminService.profile(hotelId);
        if (!PUBLISHED.equals(profile.publishStatus())) {
            throw new BizException("BFF_HOTEL_NOT_AVAILABLE", "酒店未发布或不可见");
        }
        return profile;
    }

    private List<HotelRoomView> visibleRooms(String hotelId) {
        return hotelAdminService.rooms(null, PUBLISHED, ON_SALE, 1, 500).list().stream()
                .filter(room -> hotelId.equals(room.hotelId()))
                .map(this::visibleRatePlans)
                .filter(room -> !room.ratePlans().isEmpty())
                .toList();
    }

    private HotelRoomView visibleRatePlans(HotelRoomView room) {
        List<HotelSharedRecords.RatePlan> ratePlans = room.ratePlans() == null
                ? List.of()
                : room.ratePlans().stream()
                .filter(ratePlan -> ON_SALE.equals(ratePlan.status()))
                .toList();
        return new HotelRoomView(
                room.roomTypeId(),
                room.hotelId(),
                room.kind(),
                room.inventoryType(),
                room.titleTemplate(),
                room.subtitleTemplate(),
                room.imageUrl(),
                room.galleryImages(),
                room.floorText(),
                room.areaText(),
                room.bedText(),
                room.breakfastText(),
                room.baseAdultCount(),
                room.baseChildCount(),
                room.maxAdultCount(),
                room.maxChildCount(),
                room.capacityText(),
                room.includeText(),
                room.facilityTags(),
                room.filterKeys(),
                room.sortOrder(),
                ratePlans,
                room.auditRecords(),
                room.publishStatus(),
                room.channels(),
                room.effectiveAt(),
                room.expiredAt(),
                room.operator(),
                room.updatedAt()
        );
    }

    private List<HotelRoomView> roomsAvailableForDates(
            String hotelId,
            String checkInDate,
            String checkOutDate,
            List<HotelRoomView> rooms
    ) {
        Set<String> availableRatePlanKeys = availableRatePlanKeys(hotelId, checkInDate, inventoryEndDate(checkInDate, checkOutDate));
        if (availableRatePlanKeys.isEmpty()) {
            return List.of();
        }
        return rooms.stream()
                .map(room -> roomWithRatePlans(room, room.ratePlans().stream()
                        .filter(ratePlan -> availableRatePlanKeys.contains(ratePlanKey(room.roomTypeId(), ratePlan.ratePlanId())))
                        .toList()))
                .filter(room -> !room.ratePlans().isEmpty())
                .toList();
    }

    private Set<String> availableRatePlanKeys(String hotelId, String startDate, String endDate) {
        int page = 1;
        long total;
        Set<String> result = new java.util.LinkedHashSet<>();
        do {
            PageResult<HotelInventoryDayView> inventory = hotelAdminService.inventoryDays(
                    hotelId,
                    null,
                    null,
                    startDate,
                    endDate,
                    ON_SALE,
                    page,
                    200
            );
            inventory.list().stream()
                    .filter(day -> day.availableStock() > day.safetyStock())
                    .filter(day -> !day.stopSell())
                    .map(day -> ratePlanKey(day.roomTypeId(), day.ratePlanId()))
                    .forEach(result::add);
            total = inventory.total();
            page++;
        } while ((long) (page - 1) * 200 < total);
        return result;
    }

    private HotelRoomView roomWithRatePlans(HotelRoomView room, List<HotelSharedRecords.RatePlan> ratePlans) {
        return new HotelRoomView(
                room.roomTypeId(),
                room.hotelId(),
                room.kind(),
                room.inventoryType(),
                room.titleTemplate(),
                room.subtitleTemplate(),
                room.imageUrl(),
                room.galleryImages(),
                room.floorText(),
                room.areaText(),
                room.bedText(),
                room.breakfastText(),
                room.baseAdultCount(),
                room.baseChildCount(),
                room.maxAdultCount(),
                room.maxChildCount(),
                room.capacityText(),
                room.includeText(),
                room.facilityTags(),
                room.filterKeys(),
                room.sortOrder(),
                ratePlans,
                room.auditRecords(),
                room.publishStatus(),
                room.channels(),
                room.effectiveAt(),
                room.expiredAt(),
                room.operator(),
                room.updatedAt()
        );
    }

    private String inventoryEndDate(String checkInDate, String checkOutDate) {
        if (!hasText(checkOutDate)) {
            return checkInDate;
        }
        try {
            return LocalDate.parse(checkOutDate.trim()).minusDays(1).toString();
        } catch (DateTimeParseException ex) {
            return checkOutDate;
        }
    }

    private String ratePlanKey(String roomTypeId, String ratePlanId) {
        return roomTypeId + "#" + ratePlanId;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
