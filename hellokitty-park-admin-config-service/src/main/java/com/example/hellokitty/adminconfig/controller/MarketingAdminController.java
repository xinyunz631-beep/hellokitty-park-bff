package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository.RecordType;
import com.example.hellokitty.adminconfig.service.MarketingAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 管理平台营销中心接口。
 */
@Tag(name = "后台营销中心")
@RestController
@RequestMapping("/api/admin-config/marketing")
public class MarketingAdminController {

    private static final Logger log = LoggerFactory.getLogger(MarketingAdminController.class);

    private final MarketingAdminService marketingAdminService;

    public MarketingAdminController(MarketingAdminService marketingAdminService) {
        this.marketingAdminService = marketingAdminService;
    }

    @GetMapping("/campaigns")
    @Operation(summary = "分页查询营销活动", description = "返回活动入口、预算、目标人群、券模板和关联对象配置。")
    @RateLimited(resource = "admin-config-http-marketing-campaign-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> campaigns(@RequestParam Map<String, String> query) {
        log.info("查询营销活动 query={}", query);
        return ApiResponse.ok(marketingAdminService.list(RecordType.CAMPAIGN, query));
    }

    @GetMapping("/campaigns/{id}")
    @Operation(summary = "查询营销活动详情")
    @RateLimited(resource = "admin-config-http-marketing-campaign-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> campaign(@PathVariable String id) {
        return ApiResponse.ok(marketingAdminService.detail(RecordType.CAMPAIGN, id));
    }

    @PostMapping("/campaigns")
    @Operation(summary = "新增营销活动")
    @RateLimited(resource = "admin-config-http-marketing-campaign-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createCampaign(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.CAMPAIGN, payload));
    }

    @PutMapping("/campaigns/{id}")
    @Operation(summary = "编辑营销活动")
    @RateLimited(resource = "admin-config-http-marketing-campaign-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateCampaign(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.update(RecordType.CAMPAIGN, id, payload));
    }

    @GetMapping("/coupons")
    @Operation(summary = "分页查询优惠券模板", description = "返回券面、适用范围、有效期、发放规则、库存和核销统计字段。")
    @RateLimited(resource = "admin-config-http-marketing-coupon-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> coupons(@RequestParam Map<String, String> query) {
        log.info("查询优惠券模板 query={}", query);
        return ApiResponse.ok(marketingAdminService.list(RecordType.COUPON_TEMPLATE, query));
    }

    @GetMapping("/coupons/{id}")
    @Operation(summary = "查询优惠券模板详情")
    @RateLimited(resource = "admin-config-http-marketing-coupon-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> coupon(@PathVariable String id) {
        return ApiResponse.ok(marketingAdminService.detail(RecordType.COUPON_TEMPLATE, id));
    }

    @PostMapping("/coupons")
    @Operation(summary = "新增优惠券模板")
    @RateLimited(resource = "admin-config-http-marketing-coupon-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createCoupon(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.COUPON_TEMPLATE, payload));
    }

    @PutMapping("/coupons/{id}")
    @Operation(summary = "编辑优惠券模板")
    @RateLimited(resource = "admin-config-http-marketing-coupon-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateCoupon(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.update(RecordType.COUPON_TEMPLATE, id, payload));
    }

    @GetMapping("/coupon-packages")
    @Operation(summary = "分页查询券包")
    @RateLimited(resource = "admin-config-http-marketing-package-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> couponPackages(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.COUPON_PACKAGE, query));
    }

    @PostMapping("/coupon-packages")
    @Operation(summary = "新增券包")
    @RateLimited(resource = "admin-config-http-marketing-package-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createCouponPackage(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.COUPON_PACKAGE, payload));
    }

    @PutMapping("/coupon-packages/{id}")
    @Operation(summary = "编辑券包")
    @RateLimited(resource = "admin-config-http-marketing-package-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateCouponPackage(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.update(RecordType.COUPON_PACKAGE, id, payload));
    }

    @PostMapping("/coupon-packages/{id}/grant")
    @Operation(summary = "赠送券包给会员", description = "后台只接收手机号和发放参数，不暴露会员内部标识。")
    @RateLimited(resource = "admin-config-http-marketing-package-grant")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> grantCouponPackage(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.grantPackage(id, payload));
    }

    @PostMapping("/coupon-packages/{id}/copy")
    @Operation(summary = "复制券包模板", description = "复制券包主数据和包内券配置，重置关联批次、会员实例和风险标签。")
    @RateLimited(resource = "admin-config-http-marketing-package-copy")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> copyCouponPackage(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.copyCouponPackage(id, payload));
    }

    @PatchMapping("/coupon-packages/{id}/operation")
    @Operation(summary = "操作券包模板状态", description = "支持停用、作废、恢复和归档券包模板，保留历史投放和会员券包实例记录。")
    @RateLimited(resource = "admin-config-http-marketing-package-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operateCouponPackage(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.operateCouponPackage(id, payload));
    }

    @PostMapping("/coupon-packages/{id}/batches")
    @Operation(summary = "创建券包批次", description = "基于券包模板创建券包批次，并同步回写模板的关联批次和冻结状态。")
    @RateLimited(resource = "admin-config-http-marketing-package-batch-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createCouponPackageBatch(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.createCouponPackageBatch(id, payload));
    }

    @GetMapping("/coupon-package-instances")
    @Operation(summary = "分页查询会员券包实例", description = "从 CRM 会员券实例按 packageNo 聚合，返回包内券号、会员、来源、状态和操作流水。")
    @RateLimited(resource = "admin-config-http-marketing-package-instance-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> couponPackageInstances(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.couponPackageInstances(query));
    }

    @GetMapping("/coupon-package-instances/{packageNo}")
    @Operation(summary = "查询会员券包实例详情", description = "按 packageNo 回查包内会员券实例，不返回会员内部标识。")
    @RateLimited(resource = "admin-config-http-marketing-package-instance-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> couponPackageInstance(@PathVariable String packageNo) {
        return ApiResponse.ok(marketingAdminService.couponPackageInstance(packageNo));
    }

    @PatchMapping("/coupon-package-instances/{packageNo}/operation")
    @Operation(summary = "运营会员券包实例", description = "按 packageNo 聚合包内真实会员券实例，支持作废、标记过期和释放锁定。")
    @RateLimited(resource = "admin-config-http-marketing-package-instance-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operateCouponPackageInstance(
            @PathVariable String packageNo,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.operateCouponPackageInstance(packageNo, payload));
    }

    @GetMapping("/coupon-instances")
    @Operation(summary = "分页查询会员券实例", description = "支持 keyword/couponStatus/memberNo/couponTemplateId/batchId/issueTaskId/activityId/packageNo/source/orderNo/businessType 过滤，返回券实例来源、券包、订单核销和操作流水字段。")
    @RateLimited(resource = "admin-config-http-marketing-coupon-instance-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> couponInstances(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.couponInstances(query));
    }

    @GetMapping("/coupon-instances/statistics")
    @Operation(summary = "查询会员券实例统计", description = "按券实例列表同一套筛选条件统计总数、状态分布、会员数、券包数和核销率。")
    @RateLimited(resource = "admin-config-http-marketing-coupon-instance-statistics")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> couponInstanceStatistics(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.couponInstanceStatistics(query));
    }

    @PostMapping("/coupon-instances/export")
    @Operation(summary = "创建会员券实例导出任务", description = "记录真实筛选快照和当前匹配总数，文件由后续异步 worker 生成。")
    @RateLimited(resource = "admin-config-http-marketing-coupon-instance-export")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createCouponInstanceExport(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.createCouponInstanceExport(payload));
    }

    @GetMapping("/coupon-instances/{couponNo}")
    @Operation(summary = "查询会员券实例详情", description = "按 couponNo 查询单张会员券实例，合并活动、券包、订单、核销、退款返还和操作流水字段，不返回会员内部标识。")
    @RateLimited(resource = "admin-config-http-marketing-coupon-instance-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> couponInstance(@PathVariable String couponNo) {
        return ApiResponse.ok(marketingAdminService.couponInstance(couponNo));
    }

    @PatchMapping("/coupon-instances/{couponNo}/operation")
    @Operation(summary = "运营会员券实例", description = "支持作废、标记过期、释放锁定；不模拟订单退款或人工核销流水。")
    @RateLimited(resource = "admin-config-http-marketing-coupon-instance-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operateCouponInstance(
            @PathVariable String couponNo,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.operateCouponInstance(couponNo, payload));
    }

    @GetMapping("/coupon-instances/{couponNo}/verify-history")
    @Operation(summary = "查询会员券实例核销历史", description = "读取真实 admin_coupon_verification 核销流水，不构造 mock 记录。")
    @RateLimited(resource = "admin-config-http-marketing-coupon-instance-verify-history")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> couponInstanceVerifyHistory(
            @PathVariable String couponNo,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(marketingAdminService.couponInstanceVerifyHistory(couponNo, query));
    }

    @GetMapping("/member-coupon-assets")
    @Operation(summary = "分页查询会员券资产", description = "按会员聚合 CRM 会员券实例，返回状态分布和最新券资产。")
    @RateLimited(resource = "admin-config-http-marketing-member-coupon-asset-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> memberCouponAssets(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.memberCouponAssets(query));
    }

    @PostMapping("/member-coupon-assets/{memberNo}/grant")
    @Operation(summary = "给会员发券", description = "基于真实会员档案创建 CRM 发券任务、收件人和会员券实例。")
    @RateLimited(resource = "admin-config-http-marketing-member-coupon-asset-grant")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> grantMemberCouponAsset(
            @PathVariable String memberNo,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.grantMemberCouponAsset(memberNo, payload));
    }

    @GetMapping("/coupon-batches")
    @Operation(summary = "分页查询券批次")
    @RateLimited(resource = "admin-config-http-marketing-batch-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> couponBatches(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.COUPON_BATCH, query));
    }

    @PostMapping("/coupon-batches")
    @Operation(summary = "新增券批次")
    @RateLimited(resource = "admin-config-http-marketing-batch-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createCouponBatch(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.COUPON_BATCH, payload));
    }

    @PatchMapping("/coupon-batches/{id}/status")
    @Operation(summary = "更新券批次状态")
    @RateLimited(resource = "admin-config-http-marketing-batch-status")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateCouponBatchStatus(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.patchStatus(RecordType.COUPON_BATCH, id, payload));
    }

    @PatchMapping("/coupon-batches/{id}/stock")
    @Operation(summary = "调整券批次库存")
    @RateLimited(resource = "admin-config-http-marketing-batch-stock")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateCouponBatchStock(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.updateBatchStock(id, payload == null ? Map.of() : payload));
    }

    @GetMapping("/coupon-codes")
    @Operation(summary = "分页查询券码")
    @RateLimited(resource = "admin-config-http-marketing-code-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> couponCodes(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.couponCodes(query));
    }

    @GetMapping("/coupon-codes/batch-ledgers")
    @Operation(summary = "查询券码批次台账")
    @RateLimited(resource = "admin-config-http-marketing-code-batch-ledgers")
    public ApiResponse<List<MarketingAdminRecords.MarketingRecord>> couponCodeBatchLedgers() {
        return ApiResponse.ok(marketingAdminService.couponCodeBatchLedgers());
    }

    @PostMapping("/coupon-codes/generate")
    @Operation(summary = "生成自有券码")
    @RateLimited(resource = "admin-config-http-marketing-code-generate")
    public ApiResponse<List<MarketingAdminRecords.MarketingRecord>> generateCouponCodes(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.generateCodes(payload == null ? Map.of() : payload));
    }

    @PostMapping("/coupon-codes/import")
    @Operation(summary = "导入三方券码")
    @RateLimited(resource = "admin-config-http-marketing-code-import")
    public ApiResponse<List<MarketingAdminRecords.MarketingRecord>> importCouponCodes(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.importCodes(payload == null ? Map.of() : payload));
    }

    @PatchMapping("/coupon-codes/{id}/status")
    @Operation(summary = "更新券码状态")
    @RateLimited(resource = "admin-config-http-marketing-code-status")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateCouponCodeStatus(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.patchStatus(RecordType.COUPON_CODE, id, payload));
    }

    @GetMapping("/claim-activities")
    @Operation(summary = "分页查询领券活动")
    @RateLimited(resource = "admin-config-http-marketing-claim-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> claimActivities(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.CLAIM_ACTIVITY, query));
    }

    @PostMapping("/claim-activities")
    @Operation(summary = "新增领券活动")
    @RateLimited(resource = "admin-config-http-marketing-claim-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createClaimActivity(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.CLAIM_ACTIVITY, payload));
    }

    @PatchMapping("/claim-activities/{id}/operation")
    @Operation(summary = "操作领券活动")
    @RateLimited(resource = "admin-config-http-marketing-claim-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operateClaimActivity(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.patchStatus(RecordType.CLAIM_ACTIVITY, id, payload));
    }

    @GetMapping("/new-user-gifts")
    @Operation(summary = "分页查询新人注册礼活动")
    @RateLimited(resource = "admin-config-http-marketing-new-user-gift-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> newUserGifts(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.NEW_USER_GIFT_ACTIVITY, query));
    }

    @GetMapping("/new-user-gifts/{id}")
    @Operation(summary = "查询新人注册礼活动详情")
    @RateLimited(resource = "admin-config-http-marketing-new-user-gift-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> newUserGift(@PathVariable String id) {
        return ApiResponse.ok(marketingAdminService.detail(RecordType.NEW_USER_GIFT_ACTIVITY, id));
    }

    @PostMapping("/new-user-gifts")
    @Operation(summary = "新增新人注册礼活动")
    @RateLimited(resource = "admin-config-http-marketing-new-user-gift-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createNewUserGift(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.NEW_USER_GIFT_ACTIVITY, payload));
    }

    @PutMapping("/new-user-gifts/{id}")
    @Operation(summary = "编辑新人注册礼活动")
    @RateLimited(resource = "admin-config-http-marketing-new-user-gift-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateNewUserGift(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.update(RecordType.NEW_USER_GIFT_ACTIVITY, id, payload));
    }

    @PatchMapping("/new-user-gifts/{id}/operation")
    @Operation(summary = "操作新人注册礼活动")
    @RateLimited(resource = "admin-config-http-marketing-new-user-gift-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operateNewUserGift(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.patchStatus(RecordType.NEW_USER_GIFT_ACTIVITY, id, payload));
    }

    @GetMapping("/new-user-gifts/{id}/records")
    @Operation(summary = "分页查询新人注册礼触发记录")
    @RateLimited(resource = "admin-config-http-marketing-new-user-gift-record-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> newUserGiftRecords(
            @PathVariable String id,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(marketingAdminService.newUserGiftRecords(id, query));
    }

    @PostMapping("/new-user-gifts/{id}/records/{recordId}/retry")
    @Operation(summary = "重试新人注册礼发放记录")
    @RateLimited(resource = "admin-config-http-marketing-new-user-gift-record-retry")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> retryNewUserGiftRecord(
            @PathVariable String id,
            @PathVariable String recordId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.retryNewUserGiftRecord(id, recordId, payload == null ? Map.of() : payload));
    }

    @GetMapping("/issue-tasks")
    @Operation(summary = "分页查询发券任务")
    @RateLimited(resource = "admin-config-http-marketing-task-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> issueTasks(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.ISSUE_TASK, query));
    }

    @PostMapping("/issue-tasks")
    @Operation(summary = "新增发券任务")
    @RateLimited(resource = "admin-config-http-marketing-task-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createIssueTask(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.ISSUE_TASK, payload));
    }

    @PostMapping(value = "/issue-tasks/import-recipients/parse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "解析定向发券导入名单", description = "解析 XLSX/XLS/CSV/TXT 会员名单，自动兼容有无表头并按手机号去重，同时预查会员匹配概况。")
    @RateLimited(resource = "admin-config-http-marketing-task-import-parse")
    public ApiResponse<Map<String, Object>> parseIssueTaskImportFile(@RequestPart("file") MultipartFile file) {
        log.info("解析定向发券导入名单 fileName={}", file == null ? null : file.getOriginalFilename());
        return ApiResponse.ok(marketingAdminService.parseIssueTaskImportFile(file));
    }

    @PatchMapping("/issue-tasks/{id}/operation")
    @Operation(summary = "操作发券任务")
    @RateLimited(resource = "admin-config-http-marketing-task-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operateIssueTask(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.patchStatus(RecordType.ISSUE_TASK, id, payload));
    }

    @GetMapping("/issue-tasks/{id}/recipients")
    @Operation(summary = "分页查询发券任务收件人", description = "支持 page/pageSize/status/keyword/chunkNo，返回 total 和 list。")
    @RateLimited(resource = "admin-config-http-marketing-task-recipient-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> issueTaskRecipients(
            @PathVariable String id,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(marketingAdminService.recipients(id, query));
    }

    @GetMapping("/issue-tasks/{id}/failures")
    @Operation(summary = "分页查询发券失败行", description = "支持 page/pageSize/keyword/chunkNo，返回 recipientStatus、couponNos、packageNos、failureReason 和 retryCount。")
    @RateLimited(resource = "admin-config-http-marketing-task-failure-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> issueTaskFailures(
            @PathVariable String id,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(marketingAdminService.issueTaskFailures(id, query));
    }

    @PostMapping("/issue-tasks/{id}/failures/export")
    @Operation(summary = "创建发券失败行导出任务")
    @RateLimited(resource = "admin-config-http-marketing-task-failure-export")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> exportIssueTaskFailures(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.createIssueTaskFailureExport(id, payload));
    }

    @PostMapping("/issue-tasks/{id}/failures/retry")
    @Operation(summary = "重试发券失败行", description = "按现有发券任务 retry 执行链重试，并写入任务操作流水。")
    @RateLimited(resource = "admin-config-http-marketing-task-failure-retry")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> retryIssueTaskFailures(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.retryIssueTaskFailures(id, payload));
    }

    @GetMapping("/segments")
    @Operation(summary = "分页查询人群分组")
    @RateLimited(resource = "admin-config-http-marketing-segment-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> segments(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.SEGMENT, query));
    }

    @PostMapping("/segments")
    @Operation(summary = "新增人群分组")
    @RateLimited(resource = "admin-config-http-marketing-segment-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createSegment(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.SEGMENT, payload));
    }

    @GetMapping("/budgets")
    @Operation(summary = "分页查询预算与核销", description = "返回预算使用、券实例和核销流水汇总字段。")
    @RateLimited(resource = "admin-config-http-marketing-budget-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> budgets(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.BUDGET, query));
    }

    @GetMapping("/mutex-schemes")
    @Operation(summary = "分页查询共享互斥方案")
    @RateLimited(resource = "admin-config-http-marketing-mutex-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> mutexSchemes(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.MUTEX_SCHEME, query));
    }

    @GetMapping("/mutex-schemes/{id}")
    @Operation(summary = "查询共享互斥方案详情")
    @RateLimited(resource = "admin-config-http-marketing-mutex-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> mutexScheme(@PathVariable String id) {
        return ApiResponse.ok(marketingAdminService.detail(RecordType.MUTEX_SCHEME, id));
    }

    @PostMapping("/mutex-schemes")
    @Operation(summary = "新增共享互斥方案")
    @RateLimited(resource = "admin-config-http-marketing-mutex-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> createMutexScheme(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.MUTEX_SCHEME, payload));
    }

    @PutMapping("/mutex-schemes/{id}")
    @Operation(summary = "编辑共享互斥方案")
    @RateLimited(resource = "admin-config-http-marketing-mutex-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateMutexScheme(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.update(RecordType.MUTEX_SCHEME, id, payload));
    }

    @PutMapping("/mutex-schemes")
    @Operation(summary = "编辑共享互斥方案", description = "兼容 collection PUT；按请求体 schemeId/id/recordId 定位同一套共享互斥方案更新。")
    @RateLimited(resource = "admin-config-http-marketing-mutex-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> updateMutexSchemeByPayload(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        String id = requiredPayloadIdentity(payload, "schemeId", "id", "recordId");
        return ApiResponse.ok(marketingAdminService.update(RecordType.MUTEX_SCHEME, id, payload));
    }

    private String requiredPayloadIdentity(Map<String, Object> payload, String... keys) {
        if (payload != null) {
            for (String key : keys) {
                Object value = payload.get(key);
                if (value instanceof String text && !text.isBlank()) {
                    return text.trim();
                }
            }
        }
        throw new BizException("ADMIN_MARKETING_PARAM_INVALID", String.join("/", keys) + " 不能为空");
    }
}
