package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.repository.AdminExportCenterRepository.ExportFileDownload;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminExportCenterService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 管理后台导出下载中心接口。
 */
@Tag(name = "管理后台导出下载中心")
@RestController
@RequestMapping("/api/admin-config/export-center")
public class AdminExportCenterController {

    private final AdminExportCenterService adminExportCenterService;

    public AdminExportCenterController(AdminExportCenterService adminExportCenterService) {
        this.adminExportCenterService = adminExportCenterService;
    }

    @GetMapping("/tasks")
    @Operation(summary = "分页查询导出下载任务", description = "聚合非订单导出任务；订单明细和订单财务导出不进入该中心。")
    public ApiResponse<PageResult<Map<String, Object>>> tasks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String bizDomain,
            @RequestParam(required = false) String exportObject,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String createdStartAt,
            @RequestParam(required = false) String createdEndAt,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) Integer pageSize
    ) {
        return ApiResponse.ok(adminExportCenterService.tasks(
                keyword,
                bizDomain,
                exportObject,
                status,
                createdStartAt,
                createdEndAt,
                current == null ? page : current,
                pageSize == null ? size : pageSize
        ));
    }

    @GetMapping("/tasks/{taskId}")
    @Operation(summary = "查询导出任务详情")
    public ApiResponse<Map<String, Object>> detail(@PathVariable String taskId) {
        return ApiResponse.ok(adminExportCenterService.detail(taskId));
    }

    @PostMapping("/tasks")
    @Operation(summary = "创建导出任务", description = "非订单业务页通过统一入口创建导出任务；订单对象需使用订单中心专项导出。")
    public ApiResponse<Map<String, Object>> createTask(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        return ApiResponse.ok(adminExportCenterService.createTask(user, request));
    }

    @GetMapping("/tasks/{taskId}/download")
    @Operation(summary = "获取导出任务下载地址", description = "仅 finished 且文件存在时返回 downloadUrl；新生成或已恢复的任务长期有效，排队、处理中、失败或未恢复的历史过期任务返回稳定业务错误码。")
    public ApiResponse<Map<String, Object>> download(@PathVariable String taskId) {
        return ApiResponse.ok(adminExportCenterService.download(taskId));
    }

    @GetMapping("/tasks/{taskId}/file")
    @Operation(summary = "下载导出任务文件", description = "通用导出中心生成的文件流下载地址。")
    public ResponseEntity<byte[]> file(@PathVariable String taskId) {
        ExportFileDownload file = adminExportCenterService.file(taskId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(file.fileName()))
                .body(file.content());
    }

    @PostMapping("/tasks/{taskId}/retry")
    @Operation(summary = "重试失败导出任务", description = "仅 failed 任务允许重新置为 queued。")
    public ApiResponse<Map<String, Object>> retry(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String taskId
    ) {
        return ApiResponse.ok(adminExportCenterService.retry(user, taskId));
    }

    @PostMapping("/estimate")
    @Operation(summary = "预估导出任务", description = "非订单导出创建前返回预计数量、敏感字段和风险提示，不落库。")
    public ApiResponse<Map<String, Object>> estimate(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        return ApiResponse.ok(adminExportCenterService.estimate(user, request));
    }

    @GetMapping("/options")
    @Operation(summary = "查询导出字段和模板选项")
    public ApiResponse<Map<String, Object>> options(
            @RequestParam(required = false) String bizDomain,
            @RequestParam(required = false) String exportObject
    ) {
        return ApiResponse.ok(adminExportCenterService.options(bizDomain, exportObject));
    }

    private String contentDisposition(String fileName) {
        String encoded = java.net.URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return "attachment; filename=\"" + fileName.replace("\"", "") + "\"; filename*=UTF-8''" + encoded;
    }
}
