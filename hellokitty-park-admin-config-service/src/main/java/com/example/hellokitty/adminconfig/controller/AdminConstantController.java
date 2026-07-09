package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.repository.AdminConstantRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理后台全局常量中心接口。
 */
@Tag(name = "管理后台全局常量中心")
@RestController
@RequestMapping("/api/admin-config/constants")
public class AdminConstantController {

    private final AdminConstantRepository adminConstantRepository;

    public AdminConstantController(AdminConstantRepository adminConstantRepository) {
        this.adminConstantRepository = adminConstantRepository;
    }

    @GetMapping("/groups")
    @Operation(summary = "分页查询常量分组", description = "查询管理后台全局常量分组，支持业务域、场景、配置类型和状态筛选。")
    public ApiResponse<PageResult<Map<String, Object>>> groups(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String bizDomain,
            @RequestParam(required = false) String sceneCode,
            @RequestParam(required = false) String configType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(adminConstantRepository.groups(keyword, bizDomain, sceneCode, configType, status, page, size));
    }

    @PostMapping("/groups")
    @Operation(summary = "新增常量分组", description = "创建全局常量分组，分组编码全局唯一。")
    public ApiResponse<Map<String, Object>> createGroup(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody Map<String, Object> request
    ) {
        return ApiResponse.ok(adminConstantRepository.createGroup(request, operator(user)));
    }

    @PutMapping("/groups/{groupId}")
    @Operation(summary = "编辑常量分组", description = "编辑全局常量分组基础配置。")
    public ApiResponse<Map<String, Object>> updateGroup(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String groupId,
            @RequestBody Map<String, Object> request
    ) {
        return ApiResponse.ok(adminConstantRepository.updateGroup(groupId, request, operator(user)));
    }

    @DeleteMapping("/groups/{groupId}")
    @Operation(summary = "删除常量分组", description = "仅允许删除未被引用且允许删除的非系统内置常量分组。")
    public ApiResponse<Map<String, Object>> deleteGroup(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String groupId
    ) {
        return ApiResponse.ok(adminConstantRepository.deleteGroup(groupId, operator(user)));
    }

    @GetMapping("/items")
    @Operation(summary = "分页查询常量项", description = "按常量分组查询常量项，默认过滤禁用项。")
    public ApiResponse<PageResult<Map<String, Object>>> items(
            @RequestParam(required = false) String groupId,
            @RequestParam(required = false) String groupCode,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean includeDisabled,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(adminConstantRepository.items(groupId, groupCode, keyword, status, includeDisabled, page, size));
    }

    @PostMapping("/items")
    @Operation(summary = "新增常量项", description = "创建全局常量项，同分组下 itemCode 唯一。")
    public ApiResponse<Map<String, Object>> createItem(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody Map<String, Object> request
    ) {
        return ApiResponse.ok(adminConstantRepository.createItem(request, operator(user)));
    }

    @PutMapping("/items/{itemId}")
    @Operation(summary = "编辑常量项", description = "编辑全局常量项，被引用或系统内置项限制编码和值变更。")
    public ApiResponse<Map<String, Object>> updateItem(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String itemId,
            @RequestBody Map<String, Object> request
    ) {
        return ApiResponse.ok(adminConstantRepository.updateItem(itemId, request, operator(user)));
    }

    @DeleteMapping("/items/{itemId}")
    @Operation(summary = "删除常量项", description = "仅允许删除未被引用且非系统内置的常量项。")
    public ApiResponse<Map<String, Object>> deleteItem(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String itemId
    ) {
        return ApiResponse.ok(adminConstantRepository.deleteItem(itemId, operator(user)));
    }

    @GetMapping("/resolve")
    @Operation(summary = "解析常量项", description = "按 groupCode/groupCodes/sceneCode 解析可用常量项，供业务表单和历史快照补齐使用。")
    public ApiResponse<Map<String, Object>> resolve(
            @RequestParam(required = false) String groupCode,
            @RequestParam(required = false) String groupCodes,
            @RequestParam(required = false) String sceneCode,
            @RequestParam(defaultValue = "false") boolean includeDisabled
    ) {
        return ApiResponse.ok(adminConstantRepository.resolve(groupCode, groupCodes, sceneCode, includeDisabled));
    }

    @PostMapping("/resolve-references")
    @Operation(summary = "解析常量引用快照", description = "批量解析业务快照中的常量引用，禁用或缺失时返回历史快照。")
    public ApiResponse<Map<String, Object>> resolveReferences(@RequestBody Map<String, Object> request) {
        return ApiResponse.ok(adminConstantRepository.resolveReferences(request));
    }

    @GetMapping("/items/{itemId}/references")
    @Operation(summary = "查询常量项引用", description = "查询常量项当前被哪些业务对象引用。")
    public ApiResponse<PageResult<Map<String, Object>>> itemReferences(@PathVariable String itemId) {
        return ApiResponse.ok(adminConstantRepository.itemReferences(itemId));
    }

    private String operator(AdminConsoleUser user) {
        return AdminConsoleOperators.operatorName(user);
    }
}
