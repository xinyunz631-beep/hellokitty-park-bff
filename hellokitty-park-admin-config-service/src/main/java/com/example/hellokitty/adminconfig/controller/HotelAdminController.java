package com.example.hellokitty.adminconfig.controller;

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
import com.example.hellokitty.adminconfig.service.HotelAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理平台酒店中心接口。
 */
@Tag(name = "后台酒店中心")
@RestController
@RequestMapping("/api/admin-config/hotel")
public class HotelAdminController {

    private static final Logger log = LoggerFactory.getLogger(HotelAdminController.class);

    private final HotelAdminService hotelAdminService;

    public HotelAdminController(HotelAdminService hotelAdminService) {
        this.hotelAdminService = hotelAdminService;
    }

    @GetMapping("/profiles")
    @Operation(summary = "分页查询酒店资料", description = "返回酒店首页资料、图集、定位、入住离店和发布生命周期字段。")
    @RateLimited(resource = "admin-config-http-hotel-profile-list")
    public ApiResponse<PageResult<HotelProfileView>> profiles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询酒店资料 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(hotelAdminService.profiles(keyword, publishStatus, resolvedPage, resolvedSize));
    }

    @GetMapping("/profiles/{id}")
    @Operation(summary = "查询酒店资料详情", description = "id 支持 hotelId 或数据库 id。")
    @RateLimited(resource = "admin-config-http-hotel-profile-detail")
    public ApiResponse<HotelProfileView> profile(@PathVariable String id) {
        log.info("查询酒店资料详情 id={}", id);
        return ApiResponse.ok(hotelAdminService.profile(id));
    }

    @PostMapping("/profiles")
    @Operation(summary = "新增酒店资料", description = "保存酒店首屏、定位、联系方式、图集、预订限制和发布字段。")
    @RateLimited(resource = "admin-config-http-hotel-profile-create")
    public ApiResponse<HotelProfileView> createProfile(@Valid @RequestBody HotelProfileUpsertRequest request) {
        log.info("新增酒店资料 hotelId={} hotelName={}", request.hotelId(), request.hotelName());
        return ApiResponse.ok(hotelAdminService.createProfile(request));
    }

    @PutMapping("/profiles/{id}")
    @Operation(summary = "编辑酒店资料", description = "id 支持 hotelId；请求体 hotelId 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-hotel-profile-update")
    public ApiResponse<HotelProfileView> updateProfile(
            @PathVariable String id,
            @Valid @RequestBody HotelProfileUpsertRequest request
    ) {
        log.info("编辑酒店资料 pathId={} requestHotelId={}", id, request.hotelId());
        return ApiResponse.ok(hotelAdminService.updateProfile(id, request));
    }

    @PatchMapping("/profiles/{id}/status")
    @Operation(summary = "变更酒店资料发布状态", description = "支持 draft/pendingReview/published/offline/archived。")
    @RateLimited(resource = "admin-config-http-hotel-profile-status")
    public ApiResponse<HotelProfileView> updateProfileStatus(
            @PathVariable String id,
            @Valid @RequestBody HotelStatusUpdateRequest request
    ) {
        log.info("变更酒店资料状态 id={} publishStatus={}", id, request.publishStatus());
        return ApiResponse.ok(hotelAdminService.updateProfileStatus(id, request));
    }

    @GetMapping("/rooms")
    @Operation(summary = "分页查询酒店房型和套餐", description = "返回房型、图集、设施、筛选标签、价规、渠道和发布生命周期字段。")
    @RateLimited(resource = "admin-config-http-hotel-room-list")
    public ApiResponse<PageResult<HotelRoomView>> rooms(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(required = false) String saleStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询酒店房型 keyword={} publishStatus={} saleStatus={} page={} size={}",
                keyword, publishStatus, saleStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(hotelAdminService.rooms(keyword, publishStatus, saleStatus, resolvedPage, resolvedSize));
    }

    @GetMapping("/rooms/{id}")
    @Operation(summary = "查询酒店房型和套餐详情", description = "id 支持 roomTypeId 或数据库 id。")
    @RateLimited(resource = "admin-config-http-hotel-room-detail")
    public ApiResponse<HotelRoomView> room(@PathVariable String id) {
        log.info("查询酒店房型详情 id={}", id);
        return ApiResponse.ok(hotelAdminService.room(id));
    }

    @PostMapping("/rooms")
    @Operation(summary = "新增酒店房型和套餐", description = "保存房型、设施、筛选标签、价规、权益和发布字段。")
    @RateLimited(resource = "admin-config-http-hotel-room-create")
    public ApiResponse<HotelRoomView> createRoom(@Valid @RequestBody HotelRoomUpsertRequest request) {
        log.info("新增酒店房型 roomTypeId={} title={}", request.roomTypeId(), request.titleTemplate());
        return ApiResponse.ok(hotelAdminService.createRoom(request));
    }

    @PutMapping("/rooms/{id}")
    @Operation(summary = "编辑酒店房型和套餐", description = "id 支持 roomTypeId；请求体 roomTypeId 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-hotel-room-update")
    public ApiResponse<HotelRoomView> updateRoom(
            @PathVariable String id,
            @Valid @RequestBody HotelRoomUpsertRequest request
    ) {
        log.info("编辑酒店房型 pathId={} requestRoomTypeId={}", id, request.roomTypeId());
        return ApiResponse.ok(hotelAdminService.updateRoom(id, request));
    }

    @PatchMapping("/rooms/{id}/status")
    @Operation(summary = "变更酒店房型发布状态", description = "支持 draft/pendingReview/published/offline/archived。")
    @RateLimited(resource = "admin-config-http-hotel-room-status")
    public ApiResponse<HotelRoomView> updateRoomStatus(
            @PathVariable String id,
            @Valid @RequestBody HotelStatusUpdateRequest request
    ) {
        log.info("变更酒店房型状态 id={} publishStatus={}", id, request.publishStatus());
        return ApiResponse.ok(hotelAdminService.updateRoomStatus(id, request));
    }

    @GetMapping("/inventory")
    @Operation(summary = "分页查询酒店房态库存日历", description = "按酒店、房型、价规、日期和售卖状态查询价格、库存、满房和停售状态。")
    @RateLimited(resource = "admin-config-http-hotel-inventory-list")
    public ApiResponse<PageResult<HotelInventoryDayView>> inventoryDays(
            @RequestParam(required = false) String hotelId,
            @RequestParam(required = false) String roomTypeId,
            @RequestParam(required = false) String ratePlanId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String saleStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询酒店房态 hotelId={} roomTypeId={} ratePlanId={} startDate={} endDate={} page={} size={}",
                hotelId, roomTypeId, ratePlanId, startDate, endDate, resolvedPage, resolvedSize);
        return ApiResponse.ok(hotelAdminService.inventoryDays(
                hotelId,
                roomTypeId,
                ratePlanId,
                startDate,
                endDate,
                saleStatus,
                resolvedPage,
                resolvedSize
        ));
    }

    @PutMapping("/inventory/{id}")
    @Operation(summary = "编辑单日酒店房态库存", description = "id 使用房态日历返回的 inventoryId。")
    @RateLimited(resource = "admin-config-http-hotel-inventory-update")
    public ApiResponse<HotelInventoryDayView> updateInventoryDay(
            @PathVariable String id,
            @Valid @RequestBody HotelInventoryDayUpdateRequest request
    ) {
        log.info("编辑酒店房态 id={} saleStatus={}", id, request.saleStatus());
        return ApiResponse.ok(hotelAdminService.updateInventoryDay(id, request));
    }

    @PostMapping("/inventory/batch")
    @Operation(summary = "批量处理酒店房态库存", description = "按日期范围、星期、房型和价规批量更新价格、库存、停售和入住限制。")
    @RateLimited(resource = "admin-config-http-hotel-inventory-batch")
    public ApiResponse<HotelInventoryBatchUpdateResult> updateInventoryBatch(
            @Valid @RequestBody HotelInventoryBatchUpdateRequest request
    ) {
        log.info("批量处理酒店房态 hotelId={} roomTypeCount={} ratePlanCount={} startDate={} endDate={}",
                request.hotelId(),
                request.roomTypeIds() == null ? 0 : request.roomTypeIds().size(),
                request.ratePlanIds() == null ? 0 : request.ratePlanIds().size(),
                request.startDate(),
                request.endDate());
        return ApiResponse.ok(hotelAdminService.updateInventoryBatch(request));
    }

    @GetMapping("/inventory/audit")
    @Operation(summary = "分页查询酒店房态审计日志", description = "按酒店、房型、价规和日期范围查询价量态调整日志。")
    @RateLimited(resource = "admin-config-http-hotel-inventory-audit")
    public ApiResponse<PageResult<HotelInventoryAuditLogView>> inventoryAuditLogs(
            @RequestParam(required = false) String hotelId,
            @RequestParam(required = false) String roomTypeId,
            @RequestParam(required = false) String ratePlanId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询酒店房态审计日志 hotelId={} roomTypeId={} ratePlanId={} startDate={} endDate={} page={} size={}",
                hotelId, roomTypeId, ratePlanId, startDate, endDate, resolvedPage, resolvedSize);
        return ApiResponse.ok(hotelAdminService.inventoryAuditLogs(
                hotelId,
                roomTypeId,
                ratePlanId,
                startDate,
                endDate,
                resolvedPage,
                resolvedSize
        ));
    }

    @PostMapping("/inventory/saleability-check")
    @Operation(summary = "校验酒店房态可售性", description = "按入住离店日期、房型和价规返回可售结果、限制标签和试算金额。")
    @RateLimited(resource = "admin-config-http-hotel-inventory-saleability")
    public ApiResponse<HotelInventorySaleabilityCheckView> checkInventorySaleability(
            @Valid @RequestBody HotelInventorySaleabilityCheckRequest request
    ) {
        log.info("校验酒店可售 hotelId={} roomTypeId={} ratePlanId={} checkInDate={} checkOutDate={}",
                request.hotelId(), request.roomTypeId(), request.ratePlanId(), request.checkInDate(), request.checkOutDate());
        return ApiResponse.ok(hotelAdminService.checkInventorySaleability(request));
    }

    @GetMapping("/rules")
    @Operation(summary = "分页查询酒店入住和取消规则", description = "返回入住人数、联系人、发票、取消规则、核验方式和发布字段。")
    @RateLimited(resource = "admin-config-http-hotel-rule-list")
    public ApiResponse<PageResult<HotelBookingRuleView>> rules(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询酒店规则 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(hotelAdminService.rules(keyword, publishStatus, resolvedPage, resolvedSize));
    }

    @PostMapping("/rules")
    @Operation(summary = "新增酒店入住和取消规则", description = "保存入住人数、联系人手机号、发票、取消政策和核验方式。")
    @RateLimited(resource = "admin-config-http-hotel-rule-create")
    public ApiResponse<HotelBookingRuleView> createRule(@Valid @RequestBody HotelBookingRuleUpsertRequest request) {
        log.info("新增酒店规则 ruleId={}", request.ruleId());
        return ApiResponse.ok(hotelAdminService.createRule(request));
    }

    @PutMapping("/rules/{id}")
    @Operation(summary = "编辑酒店入住和取消规则", description = "id 支持 ruleId；请求体 ruleId 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-hotel-rule-update")
    public ApiResponse<HotelBookingRuleView> updateRule(
            @PathVariable String id,
            @Valid @RequestBody HotelBookingRuleUpsertRequest request
    ) {
        log.info("编辑酒店规则 pathId={} requestRuleId={}", id, request.ruleId());
        return ApiResponse.ok(hotelAdminService.updateRule(id, request));
    }

    @PatchMapping("/rules/{id}/status")
    @Operation(summary = "变更酒店规则发布状态", description = "支持 draft/pendingReview/published/offline/archived。")
    @RateLimited(resource = "admin-config-http-hotel-rule-status")
    public ApiResponse<HotelBookingRuleView> updateRuleStatus(
            @PathVariable String id,
            @Valid @RequestBody HotelStatusUpdateRequest request
    ) {
        log.info("变更酒店规则状态 id={} publishStatus={}", id, request.publishStatus());
        return ApiResponse.ok(hotelAdminService.updateRuleStatus(id, request));
    }
}
