package com.example.hellokitty.adminconfig.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * 管理后台 AI 智能配置接口 DTO。
 */
public final class AiConfigRecords {

    private AiConfigRecords() {
    }

    public record CreateDraftRequest(
            @NotBlank(message = "instruction 不能为空")
            @Size(max = 1000, message = "instruction 最长 1000 字")
            String instruction
    ) {
    }

    public record DraftItemView(
            String domain,
            String targetLabel,
            Long currentPriceCent,
            Long priceCent,
            Map<String, Object> detail
    ) {
    }

    public record DraftView(
            String draftId,
            String instruction,
            String summary,
            String status,
            List<DraftItemView> items,
            String createdBy,
            String createdAt,
            String appliedBy,
            String appliedAt,
            String applyMessage
    ) {
    }

    public record DraftSummaryView(
            String draftId,
            String instruction,
            String status,
            int itemCount,
            String createdBy,
            String createdAt,
            String appliedBy,
            String appliedAt
    ) {
    }

    public record ApplyDraftResponse(
            String draftId,
            String status,
            int appliedItems,
            String message
    ) {
    }
}
