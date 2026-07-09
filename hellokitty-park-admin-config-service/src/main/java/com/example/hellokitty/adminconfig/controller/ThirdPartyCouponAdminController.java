package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.marketing.ThirdPartyCouponRecords;
import com.example.hellokitty.adminconfig.service.ThirdPartyCouponAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 管理平台三方券库存接口。
 */
@Tag(name = "后台营销中心三方券")
@RestController
@RequestMapping("/api/admin-config/marketing")
public class ThirdPartyCouponAdminController {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyCouponAdminController.class);

    private final ThirdPartyCouponAdminService service;

    public ThirdPartyCouponAdminController(ThirdPartyCouponAdminService service) {
        this.service = service;
    }

    @GetMapping("/third-party-coupons")
    @Operation(summary = "分页查询三方券模板", description = "查询后台三方兑换券模板和库存汇总，不调用智游宝或深大票务接口。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-list")
    public ApiResponse<PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord>> templates(
            @RequestParam Map<String, String> query
    ) {
        log.info("查询三方券模板 query={}", query);
        return ApiResponse.ok(service.templates(query));
    }

    @PostMapping("/third-party-coupons")
    @Operation(summary = "新增三方券模板", description = "保存三方券模板和供应商归类字段，仅作为后台库存管理模板。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-create")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> createTemplate(
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("新增三方券模板");
        return ApiResponse.ok(service.createTemplate(request == null ? Map.of() : request));
    }

    @GetMapping("/third-party-coupons/{thirdPartyCouponId}")
    @Operation(summary = "查询三方券模板详情")
    @RateLimited(resource = "admin-config-http-third-party-coupon-detail")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> template(
            @PathVariable String thirdPartyCouponId
    ) {
        return ApiResponse.ok(service.template(thirdPartyCouponId));
    }

    @PutMapping("/third-party-coupons/{thirdPartyCouponId}")
    @Operation(summary = "编辑三方券模板")
    @RateLimited(resource = "admin-config-http-third-party-coupon-update")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> updateTemplate(
            @PathVariable String thirdPartyCouponId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        return ApiResponse.ok(service.updateTemplate(thirdPartyCouponId, request == null ? Map.of() : request));
    }

    @PatchMapping("/third-party-coupons/{thirdPartyCouponId}/operation")
    @Operation(summary = "操作三方券模板", description = "支持 enable/disable/archive 等运营动作，仅变更后台模板状态。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-operation")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> operateTemplate(
            @PathVariable String thirdPartyCouponId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        return ApiResponse.ok(service.operateTemplate(thirdPartyCouponId, request == null ? Map.of() : request));
    }

    @GetMapping("/third-party-coupons/{thirdPartyCouponId}/batches")
    @Operation(summary = "分页查询三方券导入批次")
    @RateLimited(resource = "admin-config-http-third-party-coupon-batch-list")
    public ApiResponse<PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord>> batches(
            @PathVariable String thirdPartyCouponId,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(service.batches(thirdPartyCouponId, query));
    }

    @PostMapping("/third-party-coupons/{thirdPartyCouponId}/batches")
    @Operation(summary = "创建三方券导入批次", description = "按请求中的 codes/codeRows/rows/items 写入真实三方券码库存，失败行进入上传记录。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-batch-create")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> createBatch(
            @PathVariable String thirdPartyCouponId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("创建三方券导入批次 thirdPartyCouponId={}", thirdPartyCouponId);
        return ApiResponse.ok(service.createBatch(thirdPartyCouponId, request == null ? Map.of() : request));
    }

    @PostMapping(value = "/third-party-coupons/{thirdPartyCouponId}/batches:upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传文件创建三方券导入批次", description = "接收 XLSX 文件，服务端保存文件、解析券码、落上传记录和三方券库存。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-batch-upload")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> createBatchByUpload(
            @PathVariable String thirdPartyCouponId,
            @RequestParam Map<String, String> request,
            @RequestPart("file") MultipartFile file
    ) {
        log.info("上传文件创建三方券导入批次 thirdPartyCouponId={} fileName={}",
                thirdPartyCouponId, file == null ? null : file.getOriginalFilename());
        return ApiResponse.ok(service.createBatchByUpload(thirdPartyCouponId, request == null ? Map.of() : request, file));
    }

    @PatchMapping("/third-party-coupon-batches/{batchId}/operation")
    @Operation(summary = "操作三方券导入批次", description = "支持 pause/resume/close/void/archive；void 会作废本批次未使用库存码。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-batch-operation")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> operateBatch(
            @PathVariable String batchId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        return ApiResponse.ok(service.operateBatch(batchId, request == null ? Map.of() : request));
    }

    @GetMapping("/third-party-coupon-batches/{batchId}/upload-records")
    @Operation(summary = "分页查询三方券批次上传记录")
    @RateLimited(resource = "admin-config-http-third-party-coupon-upload-record-list")
    public ApiResponse<PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord>> uploadRecords(
            @PathVariable String batchId,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(service.uploadRecords(batchId, query));
    }

    @PostMapping("/third-party-coupon-uploads/{uploadRecordId}/failures/export")
    @Operation(summary = "导出三方券上传失败明细", description = "根据上传记录失败快照生成 CSV 导出文件并落导出任务。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-upload-failure-export")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> exportFailures(
            @PathVariable String uploadRecordId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        return ApiResponse.ok(service.exportFailures(uploadRecordId, request == null ? Map.of() : request));
    }

    @GetMapping("/third-party-coupon-batches/{batchId}/statistics")
    @Operation(summary = "查询三方券批次库存统计")
    @RateLimited(resource = "admin-config-http-third-party-coupon-batch-statistics")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> statistics(@PathVariable String batchId) {
        return ApiResponse.ok(service.statistics(batchId));
    }

    @GetMapping("/third-party-coupon-batches/{batchId}/codes")
    @Operation(summary = "分页查询三方券批次码库存")
    @RateLimited(resource = "admin-config-http-third-party-coupon-code-list")
    public ApiResponse<PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord>> codes(
            @PathVariable String batchId,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(service.codes(batchId, query));
    }

    @PostMapping("/third-party-coupon-batches/{batchId}/codes/export")
    @Operation(summary = "导出三方券批次码清单", description = "按批次和筛选条件生成 CSV 导出文件并落导出任务。")
    @RateLimited(resource = "admin-config-http-third-party-coupon-code-export")
    public ApiResponse<ThirdPartyCouponRecords.ThirdPartyCouponRecord> exportCodes(
            @PathVariable String batchId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        return ApiResponse.ok(service.exportCodes(batchId, request == null ? Map.of() : request));
    }
}
