package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.ai.AiConfigRecords;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminAiConfigService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理平台 AI 智能配置接口：自然语言调价草稿和人工确认应用。
 */
@Tag(name = "后台 AI 智能配置")
@RestController
@RequestMapping("/api/admin-config/ai")
public class AdminAiConfigController {

    private static final Logger log = LoggerFactory.getLogger(AdminAiConfigController.class);

    private final AdminAiConfigService adminAiConfigService;

    public AdminAiConfigController(AdminAiConfigService adminAiConfigService) {
        this.adminAiConfigService = adminAiConfigService;
    }

    @PostMapping("/config-drafts")
    @Operation(summary = "创建 AI 调价草稿", description = "把自然语言调价需求解析为结构化调价草稿，不直接改价。")
    @RateLimited(resource = "admin-config-http-ai-draft-create")
    public ApiResponse<AiConfigRecords.CreateDraftResult> createDraft(
            @Valid @RequestBody AiConfigRecords.CreateDraftRequest request,
            @AuthenticationPrincipal AdminConsoleUser user
    ) {
        log.info("admin.ai.http.draft.create operator={}", AdminConsoleOperators.operatorName(user));
        return ApiResponse.ok(adminAiConfigService.createDraft(request, user));
    }

    @PostMapping("/config-drafts/resolve")
    @Operation(summary = "按选定候选创建 AI 调价草稿", description = "多候选点选后重算候选并校验 candidateKey，生成普通调价草稿。")
    @RateLimited(resource = "admin-config-http-ai-draft-resolve")
    public ApiResponse<AiConfigRecords.DraftView> resolveDraft(
            @Valid @RequestBody AiConfigRecords.ResolveDraftRequest request,
            @AuthenticationPrincipal AdminConsoleUser user
    ) {
        log.info("admin.ai.http.draft.resolve candidateKey={} operator={}",
                request == null ? null : request.candidateKey(), AdminConsoleOperators.operatorName(user));
        return ApiResponse.ok(adminAiConfigService.resolveDraft(request, user));
    }

    @GetMapping("/config-drafts/{id}")
    @Operation(summary = "查询 AI 调价草稿详情", description = "返回草稿原文、AI 解读、调价项和确认信息。")
    @RateLimited(resource = "admin-config-http-ai-draft-detail")
    public ApiResponse<AiConfigRecords.DraftView> draft(@PathVariable String id) {
        log.info("admin.ai.http.draft.detail draftId={}", id);
        return ApiResponse.ok(adminAiConfigService.draft(id));
    }

    @GetMapping("/config-drafts")
    @Operation(summary = "分页查询 AI 调价草稿", description = "按创建时间倒序返回草稿摘要。")
    @RateLimited(resource = "admin-config-http-ai-draft-list")
    public ApiResponse<PageResult<AiConfigRecords.DraftSummaryView>> drafts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        log.info("admin.ai.http.draft.list page={} pageSize={}", page, pageSize);
        return ApiResponse.ok(adminAiConfigService.drafts(page, pageSize));
    }

    @PostMapping("/config-drafts/{id}/apply")
    @Operation(summary = "确认应用 AI 调价草稿", description = "人工确认后按草稿明细复用现有票务、酒店和商城管理服务落价。")
    @RateLimited(resource = "admin-config-http-ai-draft-apply")
    public ApiResponse<AiConfigRecords.ApplyDraftResponse> applyDraft(
            @PathVariable String id,
            @AuthenticationPrincipal AdminConsoleUser user
    ) {
        log.info("admin.ai.http.draft.apply draftId={} operator={}", id, AdminConsoleOperators.operatorName(user));
        return ApiResponse.ok(adminAiConfigService.applyDraft(id, user));
    }
}
