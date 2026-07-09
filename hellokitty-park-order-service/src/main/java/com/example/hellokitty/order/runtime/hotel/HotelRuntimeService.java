package com.example.hellokitty.order.runtime.hotel;

import com.example.hellokitty.order.runtime.hotel.HotelBookingRuleUpsertRequest;
import com.example.hellokitty.order.runtime.hotel.HotelBookingRuleView;
import com.example.hellokitty.order.runtime.hotel.HotelInventoryAuditLogView;
import com.example.hellokitty.order.runtime.hotel.HotelInventoryBatchUpdateRequest;
import com.example.hellokitty.order.runtime.hotel.HotelInventoryBatchUpdateResult;
import com.example.hellokitty.order.runtime.hotel.HotelInventoryDayUpdateRequest;
import com.example.hellokitty.order.runtime.hotel.HotelInventoryDayView;
import com.example.hellokitty.order.runtime.hotel.HotelInventorySaleabilityCheckRequest;
import com.example.hellokitty.order.runtime.hotel.HotelInventorySaleabilityCheckView;
import com.example.hellokitty.order.runtime.hotel.HotelProfileUpsertRequest;
import com.example.hellokitty.order.runtime.hotel.HotelProfileView;
import com.example.hellokitty.order.runtime.hotel.HotelRoomUpsertRequest;
import com.example.hellokitty.order.runtime.hotel.HotelRoomView;
import com.example.hellokitty.order.runtime.hotel.HotelStatusUpdateRequest;
import com.example.hellokitty.order.runtime.hotel.HotelRuntimeRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理后台酒店资料、房型、房态和入住规则业务入口。
 */
@Service
public class HotelRuntimeService {

    private final HotelRuntimeRepository hotelRuntimeRepository;

    public HotelRuntimeService(HotelRuntimeRepository hotelRuntimeRepository) {
        this.hotelRuntimeRepository = hotelRuntimeRepository;
    }

    @RateLimited(resource = "order-runtime-hotel-profile-list")
    public PageResult<HotelProfileView> profiles(String keyword, String publishStatus, int page, int size) {
        return hotelRuntimeRepository.findProfiles(keyword, publishStatus, page, size);
    }

    @RateLimited(resource = "order-runtime-hotel-profile-detail")
    public HotelProfileView profile(String id) {
        return hotelRuntimeRepository.findProfile(id);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-profile-upsert")
    public HotelProfileView createProfile(HotelProfileUpsertRequest request) {
        return hotelRuntimeRepository.upsertProfile(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-profile-update")
    public HotelProfileView updateProfile(String id, HotelProfileUpsertRequest request) {
        return hotelRuntimeRepository.upsertProfile(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-profile-status")
    public HotelProfileView updateProfileStatus(String id, HotelStatusUpdateRequest request) {
        return hotelRuntimeRepository.updateProfileStatus(id, request);
    }

    @RateLimited(resource = "order-runtime-hotel-room-list")
    public PageResult<HotelRoomView> rooms(String keyword, String publishStatus, String saleStatus, int page, int size) {
        return hotelRuntimeRepository.findRooms(keyword, publishStatus, saleStatus, page, size);
    }

    @RateLimited(resource = "order-runtime-hotel-room-detail")
    public HotelRoomView room(String id) {
        return hotelRuntimeRepository.findRoom(id);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-room-upsert")
    public HotelRoomView createRoom(HotelRoomUpsertRequest request) {
        return hotelRuntimeRepository.upsertRoom(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-room-update")
    public HotelRoomView updateRoom(String id, HotelRoomUpsertRequest request) {
        return hotelRuntimeRepository.upsertRoom(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-room-status")
    public HotelRoomView updateRoomStatus(String id, HotelStatusUpdateRequest request) {
        return hotelRuntimeRepository.updateRoomStatus(id, request);
    }

    @RateLimited(resource = "order-runtime-hotel-inventory-list")
    public PageResult<HotelInventoryDayView> inventoryDays(
            String hotelId,
            String roomTypeId,
            String ratePlanId,
            String startDate,
            String endDate,
            String saleStatus,
            int page,
            int size
    ) {
        return hotelRuntimeRepository.findInventoryDays(hotelId, roomTypeId, ratePlanId, startDate, endDate, saleStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-inventory-update")
    public HotelInventoryDayView updateInventoryDay(String id, HotelInventoryDayUpdateRequest request) {
        return hotelRuntimeRepository.updateInventoryDay(id, request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-inventory-batch")
    public HotelInventoryBatchUpdateResult updateInventoryBatch(HotelInventoryBatchUpdateRequest request) {
        return hotelRuntimeRepository.updateInventoryBatch(request);
    }

    @RateLimited(resource = "order-runtime-hotel-inventory-audit")
    public PageResult<HotelInventoryAuditLogView> inventoryAuditLogs(
            String hotelId,
            String roomTypeId,
            String ratePlanId,
            String startDate,
            String endDate,
            int page,
            int size
    ) {
        return hotelRuntimeRepository.findInventoryAuditLogs(hotelId, roomTypeId, ratePlanId, startDate, endDate, page, size);
    }

    @RateLimited(resource = "order-runtime-hotel-inventory-saleability")
    public HotelInventorySaleabilityCheckView checkInventorySaleability(HotelInventorySaleabilityCheckRequest request) {
        return hotelRuntimeRepository.checkInventorySaleability(request);
    }

    @RateLimited(resource = "order-runtime-hotel-rule-list")
    public PageResult<HotelBookingRuleView> rules(String keyword, String publishStatus, int page, int size) {
        return hotelRuntimeRepository.findRules(keyword, publishStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-rule-upsert")
    public HotelBookingRuleView createRule(HotelBookingRuleUpsertRequest request) {
        return hotelRuntimeRepository.upsertRule(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-rule-update")
    public HotelBookingRuleView updateRule(String id, HotelBookingRuleUpsertRequest request) {
        return hotelRuntimeRepository.upsertRule(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-hotel-rule-status")
    public HotelBookingRuleView updateRuleStatus(String id, HotelStatusUpdateRequest request) {
        return hotelRuntimeRepository.updateRuleStatus(id, request);
    }
}
