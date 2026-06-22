package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.hotel.HotelBookingRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelBookingRuleView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryAuditLogView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryBatchUpdateResult;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryDayUpdateRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryDayView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventorySaleabilityCheckRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventorySaleabilityCheckView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelProfileUpsertRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelProfileView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelRoomUpsertRequest;
import com.example.hellokitty.adminconfig.dto.hotel.HotelRoomView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelStatusUpdateRequest;
import com.example.hellokitty.adminconfig.repository.HotelAdminRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理后台酒店资料、房型、房态和入住规则业务入口。
 */
@Service
public class HotelAdminService {

    private final HotelAdminRepository hotelAdminRepository;

    public HotelAdminService(HotelAdminRepository hotelAdminRepository) {
        this.hotelAdminRepository = hotelAdminRepository;
    }

    @RateLimited(resource = "admin-config-hotel-profile-list")
    public PageResult<HotelProfileView> profiles(String keyword, String publishStatus, int page, int size) {
        return hotelAdminRepository.findProfiles(keyword, publishStatus, page, size);
    }

    @RateLimited(resource = "admin-config-hotel-profile-detail")
    public HotelProfileView profile(String id) {
        return hotelAdminRepository.findProfile(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-profile-upsert")
    public HotelProfileView createProfile(HotelProfileUpsertRequest request) {
        return hotelAdminRepository.upsertProfile(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-profile-update")
    public HotelProfileView updateProfile(String id, HotelProfileUpsertRequest request) {
        return hotelAdminRepository.upsertProfile(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-profile-status")
    public HotelProfileView updateProfileStatus(String id, HotelStatusUpdateRequest request) {
        return hotelAdminRepository.updateProfileStatus(id, request);
    }

    @RateLimited(resource = "admin-config-hotel-room-list")
    public PageResult<HotelRoomView> rooms(String keyword, String publishStatus, String saleStatus, int page, int size) {
        return hotelAdminRepository.findRooms(keyword, publishStatus, saleStatus, page, size);
    }

    @RateLimited(resource = "admin-config-hotel-room-detail")
    public HotelRoomView room(String id) {
        return hotelAdminRepository.findRoom(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-room-upsert")
    public HotelRoomView createRoom(HotelRoomUpsertRequest request) {
        return hotelAdminRepository.upsertRoom(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-room-update")
    public HotelRoomView updateRoom(String id, HotelRoomUpsertRequest request) {
        return hotelAdminRepository.upsertRoom(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-room-status")
    public HotelRoomView updateRoomStatus(String id, HotelStatusUpdateRequest request) {
        return hotelAdminRepository.updateRoomStatus(id, request);
    }

    @RateLimited(resource = "admin-config-hotel-inventory-list")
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
        return hotelAdminRepository.findInventoryDays(hotelId, roomTypeId, ratePlanId, startDate, endDate, saleStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-inventory-update")
    public HotelInventoryDayView updateInventoryDay(String id, HotelInventoryDayUpdateRequest request) {
        return hotelAdminRepository.updateInventoryDay(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-inventory-batch")
    public HotelInventoryBatchUpdateResult updateInventoryBatch(HotelInventoryBatchUpdateRequest request) {
        return hotelAdminRepository.updateInventoryBatch(request);
    }

    @RateLimited(resource = "admin-config-hotel-inventory-audit")
    public PageResult<HotelInventoryAuditLogView> inventoryAuditLogs(
            String hotelId,
            String roomTypeId,
            String ratePlanId,
            String startDate,
            String endDate,
            int page,
            int size
    ) {
        return hotelAdminRepository.findInventoryAuditLogs(hotelId, roomTypeId, ratePlanId, startDate, endDate, page, size);
    }

    @RateLimited(resource = "admin-config-hotel-inventory-saleability")
    public HotelInventorySaleabilityCheckView checkInventorySaleability(HotelInventorySaleabilityCheckRequest request) {
        return hotelAdminRepository.checkInventorySaleability(request);
    }

    @RateLimited(resource = "admin-config-hotel-rule-list")
    public PageResult<HotelBookingRuleView> rules(String keyword, String publishStatus, int page, int size) {
        return hotelAdminRepository.findRules(keyword, publishStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-rule-upsert")
    public HotelBookingRuleView createRule(HotelBookingRuleUpsertRequest request) {
        return hotelAdminRepository.upsertRule(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-rule-update")
    public HotelBookingRuleView updateRule(String id, HotelBookingRuleUpsertRequest request) {
        return hotelAdminRepository.upsertRule(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-hotel-rule-status")
    public HotelBookingRuleView updateRuleStatus(String id, HotelStatusUpdateRequest request) {
        return hotelAdminRepository.updateRuleStatus(id, request);
    }
}
