package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.repository.AdminExportCenterRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理后台导出下载中心接口。
 */
@Tag(name = "管理后台导出下载中心")
@RestController
@RequestMapping("/api/admin-config/export-center/tasks")
public class AdminExportCenterController {

    private final AdminExportCenterRepository adminExportCenterRepository;

    public AdminExportCenterController(AdminExportCenterRepository adminExportCenterRepository) {
        this.adminExportCenterRepository = adminExportCenterRepository;
    }

    @GetMapping
    @Operation(summary = "分页查询导出下载任务", description = "聚合会员、营销和三方券导出任务；订单财务导出不进入该中心。")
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
        return ApiResponse.ok(adminExportCenterRepository.tasks(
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

    @GetMapping("/{taskId}/download")
    @Operation(summary = "获取导出任务下载地址", description = "仅 finished 且文件存在时返回 downloadUrl；排队、处理中、失败或过期返回稳定业务错误码。")
    public ApiResponse<Map<String, Object>> download(@PathVariable String taskId) {
        return ApiResponse.ok(adminExportCenterRepository.download(taskId));
    }

    @PostMapping("/{taskId}/retry")
    @Operation(summary = "重试失败导出任务", description = "仅 failed 任务允许重新置为 queued。")
    public ApiResponse<Map<String, Object>> retry(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String taskId
    ) {
        return ApiResponse.ok(adminExportCenterRepository.retry(taskId, operator(user)));
    }

    private String operator(AdminConsoleUser user) {
        if (user == null) {
            return "system";
        }
        return user.displayName();
    }
}
