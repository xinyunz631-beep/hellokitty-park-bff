package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.AddressRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUsageRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BlacklistRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BlacklistView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ChangeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CouponHolding;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CouponPackageRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeStatusRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelChangeRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.PointLedgerRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileCreateRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileLookupView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileOperationRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.StoreOption;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.TransactionRecord;
import com.example.hellokitty.adminconfig.repository.MemberAdminRepository.ExportFileDownload;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.MemberAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 管理平台会员中心接口。
 */
@Tag(name = "后台会员中心")
@RestController
@RequestMapping("/api/admin-config/members")
public class MemberAdminController {

    private static final Logger log = LoggerFactory.getLogger(MemberAdminController.class);

    private final MemberAdminService memberAdminService;

    public MemberAdminController(MemberAdminService memberAdminService) {
        this.memberAdminService = memberAdminService;
    }

    @GetMapping("/profiles")
    @Operation(summary = "分页查询会员档案", description = "返回会员基础资料、等级积分、资产摘要和运营状态，不返回真实 openId 或 externalUserId。")
    @RateLimited(resource = "admin-config-http-member-profile-list")
    public ApiResponse<PageResult<ProfileView>> profiles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String levelCode,
            @RequestParam(required = false) String memberType,
            @RequestParam(required = false) String memberSchemeId,
            @RequestParam(required = false) String sourceChannel,
            @RequestParam(required = false) Boolean legacyBound,
            @RequestParam(required = false) String riskFlag,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String registeredStartAt,
            @RequestParam(required = false) String registeredEndAt,
            @RequestParam(required = false) String lastPaidStartAt,
            @RequestParam(required = false) String lastPaidEndAt,
            @RequestParam(required = false) String joinStoreId,
            @RequestParam(required = false) Boolean hasPhone,
            @RequestParam(required = false) Boolean hasPurchasedTicket,
            @RequestParam(required = false) Boolean hasPurchasedFastPass,
            @RequestParam(required = false) Boolean hasPurchasedAnnualCard,
            @RequestParam(required = false) String purchaseStartAt,
            @RequestParam(required = false) String purchaseEndAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员档案 keyword={} levelCode={} memberType={} memberSchemeId={} sourceChannel={} legacyBound={} riskFlag={} status={} registeredStartAt={} registeredEndAt={} lastPaidStartAt={} lastPaidEndAt={} joinStoreId={} hasPhone={} hasPurchasedTicket={} hasPurchasedFastPass={} hasPurchasedAnnualCard={} purchaseStartAt={} purchaseEndAt={} page={} size={}",
                keyword, levelCode, memberType, memberSchemeId, sourceChannel, legacyBound, riskFlag, status,
                registeredStartAt, registeredEndAt, lastPaidStartAt, lastPaidEndAt, joinStoreId, hasPhone,
                hasPurchasedTicket, hasPurchasedFastPass, hasPurchasedAnnualCard, purchaseStartAt, purchaseEndAt,
                pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profiles(
                keyword,
                levelCode,
                memberType,
                memberSchemeId,
                sourceChannel,
                legacyBound,
                riskFlag,
                status,
                registeredStartAt,
                registeredEndAt,
                lastPaidStartAt,
                lastPaidEndAt,
                joinStoreId,
                hasPhone,
                hasPurchasedTicket,
                hasPurchasedFastPass,
                hasPurchasedAnnualCard,
                purchaseStartAt,
                purchaseEndAt,
                pageRequest.page(),
                pageRequest.size()
        ));
    }

    @GetMapping("/profiles/lookup")
    @Operation(summary = "会员补录前置查询", description = "按会员编号、手机号、卡号或关键字查询是否已存在会员，返回会员方案、等级和卡资产摘要。")
    @RateLimited(resource = "admin-config-http-member-profile-lookup")
    public ApiResponse<ProfileLookupView> lookupProfile(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String phoneCountryCode,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String cardNo
    ) {
        log.info("会员补录前置查询 keyword={} memberNo={} phoneCountryCode={} phone={} cardNo={}",
                keyword, memberNo, phoneCountryCode, phone, cardNo);
        return ApiResponse.ok(memberAdminService.lookupProfile(keyword, memberNo, phoneCountryCode, phone, cardNo));
    }

    @GetMapping("/profiles/phone-lookup")
    @Operation(summary = "会员手机号查重", description = "按手机号查询目标会员和卡资产摘要，支持 excludeMemberNo 排除当前会员，不返回渠道身份敏感字段。")
    @RateLimited(resource = "admin-config-http-member-profile-phone-lookup")
    public ApiResponse<Map<String, Object>> lookupMemberPhone(
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String targetPhone,
            @RequestParam(required = false) String excludeMemberNo
    ) {
        String lookupPhone = phone == null ? targetPhone : phone;
        log.info("会员手机号查重 phone={} excludeMemberNo={}", lookupPhone, excludeMemberNo);
        return ApiResponse.ok(memberAdminService.lookupMemberPhone(lookupPhone, excludeMemberNo));
    }

    @PostMapping("/profiles")
    @Operation(summary = "会员补录/线下开卡", description = "创建线下补录会员档案，写入会员编号、卡号、手机号、会员方案、等级、入会门店和操作日志。")
    @RateLimited(resource = "admin-config-http-member-profile-create")
    public ApiResponse<ProfileView> createProfile(@Valid @RequestBody ProfileCreateRequest request) {
        log.info("会员补录/线下开卡 phoneCountryCode={} phone={} cardNo={}",
                request.phoneCountryCode(), request.phone(), request.cardNo());
        return ApiResponse.ok(memberAdminService.createProfile(request));
    }

    @GetMapping("/profiles/{memberNo}")
    @Operation(summary = "查询会员档案详情", description = "memberNo 使用会员编号；返回字段与会员档案列表一致，不返回真实 openId 或 externalUserId。")
    @RateLimited(resource = "admin-config-http-member-profile-detail")
    public ApiResponse<ProfileView> profile(@PathVariable String memberNo) {
        log.info("查询会员档案详情 memberNo={}", memberNo);
        return ApiResponse.ok(memberAdminService.profile(memberNo));
    }

    @GetMapping("/profiles/{memberNo}/coupon-holdings")
    @Operation(summary = "分页查询会员券明细", description = "按会员编号分页返回单券资产，供会员详情券与券包页签使用。")
    @RateLimited(resource = "admin-config-http-member-profile-coupon-holding-list")
    public ApiResponse<PageResult<CouponHolding>> profileCouponHoldings(
            @PathVariable String memberNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("分页查询会员券明细 memberNo={} page={} size={}", memberNo, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profileCouponHoldings(memberNo, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/profiles/{memberNo}/coupon-packages")
    @Operation(summary = "分页查询会员券包明细", description = "按会员编号分页返回券包资产，供会员详情券与券包页签使用。")
    @RateLimited(resource = "admin-config-http-member-profile-coupon-package-list")
    public ApiResponse<PageResult<CouponPackageRecord>> profileCouponPackages(
            @PathVariable String memberNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("分页查询会员券包明细 memberNo={} page={} size={}", memberNo, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profileCouponPackages(memberNo, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/profiles/{memberNo}/transactions")
    @Operation(summary = "分页查询会员交易记录", description = "按会员编号分页返回交易行为，供会员详情交易记录页签使用。")
    @RateLimited(resource = "admin-config-http-member-profile-transaction-list")
    public ApiResponse<PageResult<TransactionRecord>> profileTransactions(
            @PathVariable String memberNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("分页查询会员交易记录 memberNo={} page={} size={}", memberNo, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profileTransactions(memberNo, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/profiles/{memberNo}/level-changes")
    @Operation(summary = "分页查询会员等级异动", description = "按会员编号分页返回等级初始化和调级记录。")
    @RateLimited(resource = "admin-config-http-member-profile-level-change-list")
    public ApiResponse<PageResult<LevelChangeRecord>> profileLevelChanges(
            @PathVariable String memberNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("分页查询会员等级异动 memberNo={} page={} size={}", memberNo, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profileLevelChanges(memberNo, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/profiles/{memberNo}/growth-records")
    @Operation(summary = "分页查询会员成长值记录", description = "按会员编号分页返回成长值流水。")
    @RateLimited(resource = "admin-config-http-member-profile-growth-record-list")
    public ApiResponse<PageResult<GrowthRecordView>> profileGrowthRecords(
            @PathVariable String memberNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("分页查询会员成长值记录 memberNo={} page={} size={}", memberNo, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profileGrowthRecords(memberNo, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/profiles/{memberNo}/points-records")
    @Operation(summary = "分页查询会员积分记录", description = "按会员编号分页返回积分流水。")
    @RateLimited(resource = "admin-config-http-member-profile-points-record-list")
    public ApiResponse<PageResult<PointLedgerRecord>> profilePointsRecords(
            @PathVariable String memberNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("分页查询会员积分记录 memberNo={} page={} size={}", memberNo, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profilePointsRecords(memberNo, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/profiles/{memberNo}/benefit-records")
    @Operation(summary = "分页查询会员权益记录", description = "按会员当前等级和发放记录分页返回可用权益。")
    @RateLimited(resource = "admin-config-http-member-profile-benefit-record-list")
    public ApiResponse<PageResult<BenefitUsageRecord>> profileBenefitRecords(
            @PathVariable String memberNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("分页查询会员权益记录 memberNo={} page={} size={}", memberNo, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profileBenefitRecords(memberNo, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/cards/{cardNo}")
    @Operation(summary = "查询会员卡详情", description = "按会员主卡号读取真实会员档案余额、状态和最近运营流水，不生成 mock 资产。")
    @RateLimited(resource = "admin-config-http-member-card-detail")
    public ApiResponse<Map<String, Object>> memberCard(@PathVariable String cardNo) {
        log.info("查询会员卡详情 cardNo={}", cardNo);
        return ApiResponse.ok(memberAdminService.memberCard(cardNo));
    }

    @PatchMapping("/cards/{cardNo}/operation")
    @Operation(summary = "执行会员卡运营动作", description = "支持调账、冻结/解冻、挂失/解挂、作废、变更绑定门店，写入真实会员操作日志。")
    @RateLimited(resource = "admin-config-http-member-card-operation")
    public ApiResponse<Map<String, Object>> operateMemberCard(
            @PathVariable String cardNo,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("执行会员卡运营动作 cardNo={} operationType={}", cardNo, request == null ? null : request.get("operationType"));
        return ApiResponse.ok(memberAdminService.operateMemberCard(cardNo, request));
    }

    @PostMapping("/cards/{cardNo}/balance-clear/preview")
    @Operation(summary = "预览会员卡清零", description = "根据当前真实本金、赠送金、冻结金额计算可清零金额。")
    @RateLimited(resource = "admin-config-http-member-card-balance-clear-preview")
    public ApiResponse<Map<String, Object>> previewMemberCardBalanceClear(
            @PathVariable String cardNo,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("预览会员卡清零 cardNo={}", cardNo);
        return ApiResponse.ok(memberAdminService.previewMemberCardBalanceClear(cardNo, request));
    }

    @PostMapping("/cards/{cardNo}/balance-clear/confirm")
    @Operation(summary = "确认会员卡清零", description = "按预览规则扣减真实会员卡余额并写入操作日志。")
    @RateLimited(resource = "admin-config-http-member-card-balance-clear-confirm")
    public ApiResponse<Map<String, Object>> confirmMemberCardBalanceClear(
            @PathVariable String cardNo,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("确认会员卡清零 cardNo={}", cardNo);
        return ApiResponse.ok(memberAdminService.confirmMemberCardBalanceClear(cardNo, request));
    }

    @GetMapping("/stores")
    @Operation(summary = "查询会员门店字典", description = "从会员加入门店、商城自提门店等已有真实业务数据中汇总门店选项；无真实数据时返回空分页。")
    @RateLimited(resource = "admin-config-http-member-store-list")
    public ApiResponse<PageResult<StoreOption>> stores(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String storeType,
            @RequestParam(required = false) String scene,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String memberSchemeId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询会员门店字典 keyword={} storeType={} scene={} status={} memberSchemeId={} page={} size={}",
                keyword, storeType, scene, status, memberSchemeId, resolvedPage, resolvedSize);
        return ApiResponse.ok(memberAdminService.stores(keyword, storeType, scene, status, memberSchemeId, resolvedPage, resolvedSize));
    }

    @PostMapping("/profiles/export")
    @Operation(summary = "创建会员档案导出任务", description = "创建 queued 导出任务，后台生成下载文件。")
    @RateLimited(resource = "admin-config-http-member-profile-export-create")
    public ApiResponse<Map<String, Object>> createProfileExport(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("创建会员档案导出任务");
        return ApiResponse.ok(memberAdminService.createProfileExport(user, request));
    }

    @GetMapping("/profiles/export-tasks")
    @Operation(summary = "分页查询会员档案导出任务", description = "返回会员档案导出任务状态、筛选快照和下载文件状态。")
    @RateLimited(resource = "admin-config-http-member-profile-export-task-list")
    public ApiResponse<PageResult<Map<String, Object>>> profileExportTasks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员档案导出任务 keyword={} status={} startAt={} endAt={} page={} size={}",
                keyword, status, startAt, endAt, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profileExportTasks(
                keyword,
                status,
                startAt,
                endAt,
                pageRequest.page(),
                pageRequest.size()
        ));
    }

    @GetMapping("/profiles/export-tasks/{taskId}/download")
    @Operation(summary = "下载会员档案导出文件", description = "任务已生成文件时返回 downloadUrl；文件未生成时返回业务错误。")
    @RateLimited(resource = "admin-config-http-member-profile-export-task-download")
    public ApiResponse<Map<String, Object>> downloadProfileExportTask(@PathVariable String taskId) {
        log.info("下载会员档案导出文件 taskId={}", taskId);
        return ApiResponse.ok(memberAdminService.downloadProfileExportTask(taskId));
    }

    @GetMapping("/profiles/export-tasks/{taskId}/file")
    @Operation(summary = "读取会员档案导出文件", description = "返回导出任务生成的 CSV/XLSX 文件内容。")
    @RateLimited(resource = "admin-config-http-member-profile-export-task-file")
    public ResponseEntity<byte[]> profileExportTaskFile(@PathVariable String taskId) {
        log.info("读取会员档案导出文件 taskId={}", taskId);
        return exportFileResponse(memberAdminService.profileExportTaskFile(taskId));
    }

    @PostMapping("/exports")
    @Operation(summary = "创建会员中心导出任务", description = "通用导出入口；创建 queued 任务后后台生成 profile/address/code/change/blacklist/asset 文件。")
    @RateLimited(resource = "admin-config-http-member-export-create")
    public ApiResponse<Map<String, Object>> createExport(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("创建会员中心导出任务");
        return ApiResponse.ok(memberAdminService.createExport(user, request));
    }

    @GetMapping("/exports")
    @Operation(summary = "分页查询会员中心导出任务", description = "通用导出任务列表；当前返回会员档案导出任务。")
    @RateLimited(resource = "admin-config-http-member-export-task-list")
    public ApiResponse<PageResult<Map<String, Object>>> exportTasks(
            @RequestParam(required = false) String exportObject,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String taskStatus,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员中心导出任务 exportObject={} keyword={} status={} taskStatus={} startAt={} endAt={} page={} size={}",
                exportObject, keyword, status, taskStatus, startAt, endAt, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.exportTasks(
                exportObject,
                keyword,
                status == null ? taskStatus : status,
                startAt,
                endAt,
                pageRequest.page(),
                pageRequest.size()
        ));
    }

    @GetMapping("/exports/{exportId}/download")
    @Operation(summary = "下载会员中心导出文件", description = "任务已生成文件时返回 downloadUrl；文件未生成时返回业务错误。")
    @RateLimited(resource = "admin-config-http-member-export-task-download")
    public ApiResponse<Map<String, Object>> downloadExportTask(@PathVariable String exportId) {
        log.info("下载会员中心导出文件 exportId={}", exportId);
        return ApiResponse.ok(memberAdminService.downloadExportTask(exportId));
    }

    @GetMapping("/exports/{exportId}/file")
    @Operation(summary = "读取会员中心导出文件", description = "返回导出任务生成的 CSV/XLSX 文件内容。")
    @RateLimited(resource = "admin-config-http-member-export-task-file")
    public ResponseEntity<byte[]> exportTaskFile(@PathVariable String exportId) {
        log.info("读取会员中心导出文件 exportId={}", exportId);
        return exportFileResponse(memberAdminService.exportTaskFile(exportId));
    }

    @PostMapping(value = "/imports/upload", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "创建会员批量导入上传任务", description = "登记导入文件和列映射快照，返回 uploaded 任务。")
    @RateLimited(resource = "admin-config-http-member-import-upload")
    public ApiResponse<Map<String, Object>> uploadImport(@RequestBody(required = false) Map<String, Object> request) {
        log.info("创建会员导入上传任务");
        return ApiResponse.ok(memberAdminService.uploadImport(request));
    }

    @PostMapping(value = "/imports/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "创建会员批量导入上传任务", description = "兼容 multipart/form-data，读取 CSV/XLSX 名单并登记 uploaded 任务。")
    @RateLimited(resource = "admin-config-http-member-import-upload-multipart")
    public ApiResponse<Map<String, Object>> uploadImportMultipart(
            @RequestParam(required = false) String importType,
            @RequestParam(required = false) String operator,
            @RequestParam(required = false) MultipartFile file
    ) {
        String fileName = file == null ? null : file.getOriginalFilename();
        log.info("创建会员导入上传任务 multipart importType={} fileName={}", importType, fileName);
        return ApiResponse.ok(memberAdminService.uploadImport(
                importType,
                fileName,
                file == null ? null : file.getContentType(),
                file == null ? null : file.getSize(),
                operator,
                file
        ));
    }

    @PostMapping("/imports/{taskId}/submit")
    @Operation(summary = "提交会员批量导入任务", description = "同步执行会员导入，回填成功/失败统计和错误行。")
    @RateLimited(resource = "admin-config-http-member-import-submit")
    public ApiResponse<Map<String, Object>> submitImport(
            @PathVariable String taskId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("提交会员导入任务 taskId={}", taskId);
        return ApiResponse.ok(memberAdminService.submitImport(taskId, request));
    }

    @GetMapping("/imports")
    @Operation(summary = "分页查询会员批量导入任务", description = "返回导入任务状态、上传文件、提交参数和执行统计。")
    @RateLimited(resource = "admin-config-http-member-import-list")
    public ApiResponse<PageResult<Map<String, Object>>> imports(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员导入任务 keyword={} status={} page={} size={}", keyword, status, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.imports(keyword, status, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/imports/{taskId}/errors")
    @Operation(summary = "查询会员批量导入错误行", description = "返回导入任务校验失败行；未执行时返回空数组。")
    @RateLimited(resource = "admin-config-http-member-import-errors")
    public ApiResponse<PageResult<Map<String, Object>>> importErrors(
            @PathVariable String taskId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员导入错误行 taskId={} page={} size={}", taskId, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.importErrors(taskId, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/asset-adjustments")
    @Operation(summary = "分页查询会员资产调整任务", description = "从真实会员导入任务表按 assetAdjustment 类型过滤，不混入普通会员导入任务。")
    @RateLimited(resource = "admin-config-http-member-asset-adjustment-list")
    public ApiResponse<PageResult<Map<String, Object>>> assetAdjustments(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String taskStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        String normalizedStatus = status == null ? taskStatus : status;
        log.info("查询会员资产调整任务 keyword={} status={} page={} size={}", keyword, normalizedStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.assetAdjustments(keyword, normalizedStatus, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/asset-adjustments/{taskId}")
    @Operation(summary = "查询会员资产调整任务详情", description = "返回上传文件、提交参数、统计和任务状态。")
    @RateLimited(resource = "admin-config-http-member-asset-adjustment-detail")
    public ApiResponse<Map<String, Object>> assetAdjustment(@PathVariable String taskId) {
        log.info("查询会员资产调整任务详情 taskId={}", taskId);
        return ApiResponse.ok(memberAdminService.assetAdjustment(taskId));
    }

    @PostMapping(value = "/asset-adjustments/upload", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "创建会员资产调整上传任务", description = "登记资产调整文件和提交参数，返回 uploaded 任务。")
    @RateLimited(resource = "admin-config-http-member-asset-adjustment-upload")
    public ApiResponse<Map<String, Object>> uploadAssetAdjustment(@RequestBody(required = false) Map<String, Object> request) {
        log.info("创建会员资产调整上传任务");
        return ApiResponse.ok(memberAdminService.uploadAssetAdjustment(request));
    }

    @PostMapping(value = "/asset-adjustments/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "创建会员资产调整上传任务", description = "兼容 multipart/form-data，读取 CSV/XLSX 明细并登记 uploaded 任务。")
    @RateLimited(resource = "admin-config-http-member-asset-adjustment-upload-multipart")
    public ApiResponse<Map<String, Object>> uploadAssetAdjustmentMultipart(
            @RequestParam Map<String, String> request,
            @RequestParam(required = false) MultipartFile file
    ) {
        String fileName = file == null ? null : file.getOriginalFilename();
        log.info("创建会员资产调整上传任务 multipart fileName={}", fileName);
        return ApiResponse.ok(memberAdminService.uploadAssetAdjustment(
                request,
                fileName,
                file == null ? null : file.getContentType(),
                file == null ? null : file.getSize(),
                file
        ));
    }

    @PostMapping("/asset-adjustments/{taskId}/submit")
    @Operation(summary = "提交会员资产调整任务", description = "同步执行会员资产调整，回填成功/失败统计和错误行。")
    @RateLimited(resource = "admin-config-http-member-asset-adjustment-submit")
    public ApiResponse<Map<String, Object>> submitAssetAdjustment(
            @PathVariable String taskId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("提交会员资产调整任务 taskId={}", taskId);
        return ApiResponse.ok(memberAdminService.submitAssetAdjustment(taskId, request));
    }

    @GetMapping("/asset-adjustments/{taskId}/errors")
    @Operation(summary = "查询会员资产调整错误行", description = "返回资产调整任务校验失败行；未执行时返回空数组。")
    @RateLimited(resource = "admin-config-http-member-asset-adjustment-errors")
    public ApiResponse<PageResult<Map<String, Object>>> assetAdjustmentErrors(
            @PathVariable String taskId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员资产调整错误行 taskId={} page={} size={}", taskId, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.assetAdjustmentErrors(taskId, pageRequest.page(), pageRequest.size()));
    }

    @PatchMapping("/profiles/{memberNo}/operation")
    @Operation(summary = "执行会员运营动作", description = "支持调级、调账、冻结、手机号变更、黑名单和注销。")
    @RateLimited(resource = "admin-config-http-member-profile-operation")
    public ApiResponse<ProfileView> operateProfile(
            @PathVariable String memberNo,
            @Valid @RequestBody ProfileOperationRequest request
    ) {
        log.info("执行会员运营动作 memberNo={} operationType={}", memberNo, request.operationType());
        return ApiResponse.ok(memberAdminService.operateProfile(memberNo, request));
    }

    @GetMapping("/change-records")
    @Operation(summary = "分页查询会员变更记录", description = "读取会员档案运营动作日志，不返回渠道身份敏感字段。")
    @RateLimited(resource = "admin-config-http-member-change-record-list")
    public ApiResponse<PageResult<ChangeRecordView>> changeRecords(
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String changeType,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员变更记录 memberNo={} keyword={} changeType={} startAt={} endAt={} page={} size={}",
                memberNo, keyword, changeType, startAt, endAt, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.changeRecords(memberNo, keyword, changeType, startAt, endAt, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/blacklist")
    @Operation(summary = "分页查询会员黑名单", description = "由会员档案 blacklistFlag 和风险标签派生当前黑名单列表。")
    @RateLimited(resource = "admin-config-http-member-blacklist-list")
    public ApiResponse<PageResult<BlacklistView>> blacklist(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员黑名单 keyword={} status={} page={} size={}", keyword, status, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.blacklist(keyword, status, pageRequest.page(), pageRequest.size()));
    }

    @PostMapping("/blacklist")
    @Operation(summary = "加入会员黑名单", description = "复用会员档案运营动作 blacklist，写入操作日志。")
    @RateLimited(resource = "admin-config-http-member-blacklist-add")
    public ApiResponse<ProfileView> addBlacklist(@Valid @RequestBody BlacklistRequest request) {
        log.info("加入会员黑名单 memberNo={}", request.memberNo());
        return ApiResponse.ok(memberAdminService.addBlacklist(request));
    }

    @PatchMapping("/blacklist/{memberNo}/remove")
    @Operation(summary = "移出会员黑名单", description = "复用会员档案运营动作 removeBlacklist，写入操作日志。")
    @RateLimited(resource = "admin-config-http-member-blacklist-remove")
    public ApiResponse<ProfileView> removeBlacklist(
            @PathVariable String memberNo,
            @RequestBody(required = false) BlacklistRequest request
    ) {
        log.info("移出会员黑名单 memberNo={}", memberNo);
        return ApiResponse.ok(memberAdminService.removeBlacklist(memberNo, request));
    }

    @GetMapping("/benefits")
    @Operation(summary = "分页查询会员权益", description = "返回权益配置、关联券模板、领取方式和发放批次。")
    @RateLimited(resource = "admin-config-http-member-benefit-list")
    public ApiResponse<PageResult<BenefitView>> benefits(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String memberSchemeId,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员权益 keyword={} memberSchemeId={} publishStatus={} page={} size={}", keyword, memberSchemeId, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.benefits(keyword, memberSchemeId, publishStatus, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/benefits/{id}")
    @Operation(summary = "查询会员权益详情", description = "id 使用 benefitNo。")
    @RateLimited(resource = "admin-config-http-member-benefit-detail")
    public ApiResponse<BenefitView> benefit(@PathVariable String id) {
        log.info("查询会员权益详情 id={}", id);
        return ApiResponse.ok(memberAdminService.benefit(id));
    }

    @PostMapping("/benefits")
    @Operation(summary = "新增会员权益", description = "保存权益类型、适用等级、关联券模板、发放规则和发布字段。")
    @RateLimited(resource = "admin-config-http-member-benefit-create")
    public ApiResponse<BenefitView> createBenefit(@Valid @RequestBody BenefitUpsertRequest request) {
        log.info("新增会员权益 benefitNo={}", request.benefitNo());
        return ApiResponse.ok(memberAdminService.createBenefit(request));
    }

    @PutMapping("/benefits/{id}")
    @Operation(summary = "编辑会员权益", description = "id 使用 benefitNo；请求体 benefitNo 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-member-benefit-update")
    public ApiResponse<BenefitView> updateBenefit(
            @PathVariable String id,
            @Valid @RequestBody BenefitUpsertRequest request
    ) {
        log.info("编辑会员权益 pathId={} requestBenefitNo={}", id, request.benefitNo());
        return ApiResponse.ok(memberAdminService.updateBenefit(id, request));
    }

    @PostMapping(value = "/benefits/{id}/grant", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "提交会员权益发放批次", description = "按请求提交权益发放批次；无名单时批次会返回 failed。")
    @RateLimited(resource = "admin-config-http-member-benefit-grant")
    public ApiResponse<BenefitView> grantBenefit(
            @PathVariable String id,
            @Valid @RequestBody BenefitGrantRequest request
    ) {
        log.info("提交会员权益发放 id={} fileName={}", id, request.fileName());
        return ApiResponse.ok(memberAdminService.grantBenefit(id, request));
    }

    @PostMapping(value = "/benefits/{id}/grant", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "提交会员权益发放批次", description = "兼容前端上传发放名单的 multipart 请求，同步生成领取记录和批次统计。")
    @RateLimited(resource = "admin-config-http-member-benefit-grant")
    public ApiResponse<BenefitView> grantBenefitMultipart(
            @PathVariable String id,
            @RequestParam(required = false) MultipartFile file,
            @RequestParam(required = false) String fileName,
            @RequestParam(defaultValue = "false") boolean needRegister,
            @RequestParam(required = false) Boolean allowRegister,
            @RequestParam(required = false) String grantReason,
            @RequestParam(required = false) String memberSchemeId,
            @RequestParam(required = false) String memberSchemeName,
            @RequestParam(required = false) String cardLevelCode,
            @RequestParam(required = false) String cardLevelName,
            @RequestParam(required = false) String storeId,
            @RequestParam(required = false) String storeName,
            @RequestParam(required = false) String shopId,
            @RequestParam(required = false) String shopName,
            @RequestParam(required = false) String operatorRemark,
            @RequestParam(required = false) String remark,
            @RequestParam(required = false) String operator
    ) {
        String resolvedFileName = fileName;
        if ((resolvedFileName == null || resolvedFileName.isBlank()) && file != null) {
            resolvedFileName = file.getOriginalFilename();
        }
        log.info("提交会员权益发放 multipart id={} fileName={}", id, resolvedFileName);
        BenefitGrantRequest request = new BenefitGrantRequest(
                resolvedFileName,
                needRegister,
                allowRegister,
                memberSchemeId,
                memberSchemeName,
                cardLevelCode,
                cardLevelName,
                storeId,
                storeName,
                shopId,
                shopName,
                grantReason,
                operatorRemark,
                remark,
                operator
        );
        return ApiResponse.ok(memberAdminService.grantBenefit(id, request, file));
    }

    private ResponseEntity<byte[]> exportFileResponse(ExportFileDownload download) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + download.fileName() + "\"")
                .body(download.content());
    }

    @GetMapping("/levels")
    @Operation(summary = "分页查询会员等级", description = "返回等级门槛、积分倍率、保级规则、关联权益和发布字段。")
    @RateLimited(resource = "admin-config-http-member-level-list")
    public ApiResponse<PageResult<LevelRuleView>> levels(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String memberSchemeId,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员等级 keyword={} memberSchemeId={} publishStatus={} page={} size={}", keyword, memberSchemeId, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.levels(keyword, memberSchemeId, publishStatus, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/levels/{id}")
    @Operation(summary = "查询会员等级详情", description = "id 使用 levelCode。")
    @RateLimited(resource = "admin-config-http-member-level-detail")
    public ApiResponse<LevelRuleView> level(@PathVariable String id) {
        log.info("查询会员等级详情 id={}", id);
        return ApiResponse.ok(memberAdminService.level(id));
    }

    @PostMapping("/levels")
    @Operation(summary = "新增会员等级", description = "保存等级门槛、积分倍率、保级规则和关联权益。")
    @RateLimited(resource = "admin-config-http-member-level-create")
    public ApiResponse<LevelRuleView> createLevel(@Valid @RequestBody LevelRuleUpsertRequest request) {
        log.info("新增会员等级 levelCode={}", request.levelCode());
        return ApiResponse.ok(memberAdminService.createLevel(request));
    }

    @PutMapping("/levels/{id}")
    @Operation(summary = "编辑会员等级", description = "id 使用 levelCode；请求体 levelCode 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-member-level-update")
    public ApiResponse<LevelRuleView> updateLevel(
            @PathVariable String id,
            @Valid @RequestBody LevelRuleUpsertRequest request
    ) {
        log.info("编辑会员等级 pathId={} requestLevelCode={}", id, request.levelCode());
        return ApiResponse.ok(memberAdminService.updateLevel(id, request));
    }

    @GetMapping("/growth")
    @Operation(summary = "分页查询会员成长值记录", description = "返回成长值、积分联动、业务单号和发生时间。")
    @RateLimited(resource = "admin-config-http-member-growth-record-list")
    public ApiResponse<PageResult<GrowthRecordView>> growthRecords(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员成长值记录 keyword={} page={} size={}", keyword, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.growthRecords(keyword, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/growth-schemes")
    @Operation(summary = "分页查询成长值方案", description = "返回成长值入账规则、交易类型、有效期和启停状态。")
    @RateLimited(resource = "admin-config-http-member-growth-scheme-list")
    public ApiResponse<PageResult<GrowthSchemeView>> growthSchemes(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String memberSchemeId,
            @RequestParam(required = false) String schemeStatus,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询成长值方案 keyword={} memberSchemeId={} schemeStatus={} publishStatus={} page={} size={}",
                keyword, memberSchemeId, schemeStatus, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.growthSchemes(
                keyword,
                memberSchemeId,
                schemeStatus,
                publishStatus,
                pageRequest.page(),
                pageRequest.size()
        ));
    }

    @GetMapping("/growth-schemes/{id}")
    @Operation(summary = "查询成长值方案详情", description = "id 使用 schemeId。")
    @RateLimited(resource = "admin-config-http-member-growth-scheme-detail")
    public ApiResponse<GrowthSchemeView> growthScheme(@PathVariable String id) {
        log.info("查询成长值方案详情 id={}", id);
        return ApiResponse.ok(memberAdminService.growthScheme(id));
    }

    @PostMapping("/growth-schemes")
    @Operation(summary = "新增成长值方案", description = "保存成长值入账规则、交易类型、积分联动和发布字段。")
    @RateLimited(resource = "admin-config-http-member-growth-scheme-create")
    public ApiResponse<GrowthSchemeView> createGrowthScheme(@Valid @RequestBody GrowthSchemeUpsertRequest request) {
        log.info("新增成长值方案 schemeId={}", request.schemeId());
        return ApiResponse.ok(memberAdminService.createGrowthScheme(request));
    }

    @PutMapping("/growth-schemes/{id}")
    @Operation(summary = "编辑成长值方案", description = "id 使用 schemeId；请求体 schemeId 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-member-growth-scheme-update")
    public ApiResponse<GrowthSchemeView> updateGrowthScheme(
            @PathVariable String id,
            @Valid @RequestBody GrowthSchemeUpsertRequest request
    ) {
        log.info("编辑成长值方案 pathId={} requestSchemeId={}", id, request.schemeId());
        return ApiResponse.ok(memberAdminService.updateGrowthScheme(id, request));
    }

    @PatchMapping("/growth-schemes/{id}/status")
    @Operation(summary = "启停成长值方案", description = "支持 enabled/disabled。")
    @RateLimited(resource = "admin-config-http-member-growth-scheme-status")
    public ApiResponse<GrowthSchemeView> updateGrowthSchemeStatus(
            @PathVariable String id,
            @Valid @RequestBody GrowthSchemeStatusRequest request
    ) {
        log.info("启停成长值方案 id={} schemeStatus={}", id, request.schemeStatus());
        return ApiResponse.ok(memberAdminService.updateGrowthSchemeStatus(id, request));
    }

    @GetMapping("/schemes")
    @Operation(summary = "分页查询会员方案", description = "返回会员方案总策略，聚合等级、成长值、积分和权益发放策略。")
    @RateLimited(resource = "admin-config-http-member-scheme-list")
    public ApiResponse<PageResult<Map<String, Object>>> schemes(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String schemeStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员方案 keyword={} schemeStatus={} page={} size={}", keyword, schemeStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.schemes(keyword, schemeStatus, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/schemes/{id}")
    @Operation(summary = "查询会员方案详情", description = "id 使用 schemeId。")
    @RateLimited(resource = "admin-config-http-member-scheme-detail")
    public ApiResponse<Map<String, Object>> scheme(@PathVariable String id) {
        log.info("查询会员方案详情 id={}", id);
        return ApiResponse.ok(memberAdminService.scheme(id));
    }

    @GetMapping("/schemes/{id}/configuration")
    @Operation(summary = "查询会员方案聚合配置", description = "按会员方案聚合返回关联等级、成长值方案、权益和门店字典，供补录、权益发放和成长值配置联动。")
    @RateLimited(resource = "admin-config-http-member-scheme-configuration")
    public ApiResponse<Map<String, Object>> schemeConfiguration(@PathVariable String id) {
        log.info("查询会员方案聚合配置 id={}", id);
        return ApiResponse.ok(memberAdminService.schemeConfiguration(id));
    }

    @PostMapping("/schemes")
    @Operation(summary = "新增会员方案", description = "保存成长值总策略、积分总策略、降级策略和权益发放策略。")
    @RateLimited(resource = "admin-config-http-member-scheme-create")
    public ApiResponse<Map<String, Object>> createScheme(@RequestBody(required = false) Map<String, Object> request) {
        log.info("新增会员方案");
        return ApiResponse.ok(memberAdminService.createScheme(request));
    }

    @PutMapping("/schemes/{id}")
    @Operation(summary = "编辑会员方案", description = "id 使用 schemeId；请求体 schemeId 为空时使用路径 id。")
    @RateLimited(resource = "admin-config-http-member-scheme-update")
    public ApiResponse<Map<String, Object>> updateScheme(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("编辑会员方案 id={}", id);
        return ApiResponse.ok(memberAdminService.updateScheme(id, request));
    }

    @GetMapping("/codes")
    @Operation(summary = "分页查询会员码核销记录", description = "返回会员码展示令牌和近 20 条核销流水，不暴露 openId。")
    @RateLimited(resource = "admin-config-http-member-code-list")
    public ApiResponse<PageResult<CodeRecordView>> codes(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员码 keyword={} page={} size={}", keyword, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.codes(keyword, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/addresses")
    @Operation(summary = "分页查询会员地址", description = "返回会员收货联系人、行政区划和默认地址状态。")
    @RateLimited(resource = "admin-config-http-member-address-list")
    public ApiResponse<PageResult<AddressRecordView>> addresses(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员地址 keyword={} page={} size={}", keyword, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.addresses(keyword, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/entries")
    @Operation(summary = "分页查询会员功能入口", description = "返回商城、券、兑换、酒店和服务入口配置，替代旧入口命名。")
    @RateLimited(resource = "admin-config-http-member-entry-list")
    public ApiResponse<PageResult<EntryItemView>> entries(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String itemType,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员入口 keyword={} itemType={} publishStatus={} page={} size={}", keyword, itemType, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.entries(keyword, itemType, publishStatus, pageRequest.page(), pageRequest.size()));
    }

    @GetMapping("/entries/{id}")
    @Operation(summary = "查询会员功能入口详情", description = "id 使用 itemNo。")
    @RateLimited(resource = "admin-config-http-member-entry-detail")
    public ApiResponse<EntryItemView> entry(@PathVariable String id) {
        log.info("查询会员入口详情 id={}", id);
        return ApiResponse.ok(memberAdminService.entry(id));
    }

    @PostMapping("/entries")
    @Operation(summary = "新增会员功能入口", description = "保存商城、券、兑换、酒店和服务入口配置。")
    @RateLimited(resource = "admin-config-http-member-entry-create")
    public ApiResponse<EntryItemView> createEntry(@Valid @RequestBody EntryItemUpsertRequest request) {
        log.info("新增会员入口 itemNo={} itemType={}", request.itemNo(), request.itemType());
        return ApiResponse.ok(memberAdminService.createEntry(request));
    }

    @PutMapping("/entries/{id}")
    @Operation(summary = "编辑会员功能入口", description = "id 使用 itemNo；请求体 itemNo 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-member-entry-update")
    public ApiResponse<EntryItemView> updateEntry(
            @PathVariable String id,
            @Valid @RequestBody EntryItemUpsertRequest request
    ) {
        log.info("编辑会员入口 pathId={} requestItemNo={}", id, request.itemNo());
        return ApiResponse.ok(memberAdminService.updateEntry(id, request));
    }

    private PageRequest pageRequest(int page, Integer current, int size, Integer pageSize) {
        return new PageRequest(current == null ? page : current, pageSize == null ? size : pageSize);
    }

    private record PageRequest(int page, int size) {
    }
}
