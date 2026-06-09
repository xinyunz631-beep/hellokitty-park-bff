package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.AddressRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeStatusRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileOperationRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileView;
import com.example.hellokitty.adminconfig.service.MemberAdminService;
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
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员档案 keyword={} status={} page={} size={}", keyword, status, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.profiles(keyword, status, pageRequest.page(), pageRequest.size()));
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

    @GetMapping("/benefits")
    @Operation(summary = "分页查询会员权益", description = "返回权益配置、关联券模板、领取方式和发放批次。")
    @RateLimited(resource = "admin-config-http-member-benefit-list")
    public ApiResponse<PageResult<BenefitView>> benefits(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员权益 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.benefits(keyword, publishStatus, pageRequest.page(), pageRequest.size()));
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

    @PostMapping("/benefits/{id}/grant")
    @Operation(summary = "提交会员权益发放批次", description = "记录权益批量发放任务，实际执行由后续批处理承接。")
    @RateLimited(resource = "admin-config-http-member-benefit-grant")
    public ApiResponse<BenefitView> grantBenefit(
            @PathVariable String id,
            @Valid @RequestBody BenefitGrantRequest request
    ) {
        log.info("提交会员权益发放 id={} fileName={}", id, request.fileName());
        return ApiResponse.ok(memberAdminService.grantBenefit(id, request));
    }

    @GetMapping("/levels")
    @Operation(summary = "分页查询会员等级", description = "返回等级门槛、积分倍率、保级规则、关联权益和发布字段。")
    @RateLimited(resource = "admin-config-http-member-level-list")
    public ApiResponse<PageResult<LevelRuleView>> levels(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员等级 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.levels(keyword, publishStatus, pageRequest.page(), pageRequest.size()));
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
            @RequestParam(required = false) String schemeStatus,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询成长值方案 keyword={} schemeStatus={} publishStatus={} page={} size={}",
                keyword, schemeStatus, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.growthSchemes(
                keyword,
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
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        PageRequest pageRequest = pageRequest(page, current, size, pageSize);
        log.info("查询会员入口 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, pageRequest.page(), pageRequest.size());
        return ApiResponse.ok(memberAdminService.entries(keyword, publishStatus, pageRequest.page(), pageRequest.size()));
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
