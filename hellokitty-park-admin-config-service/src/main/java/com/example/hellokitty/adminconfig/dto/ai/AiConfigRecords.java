package com.example.hellokitty.adminconfig.dto.ai;

import com.example.hellokitty.adminconfig.client.kimi.KimiPriceChangeParse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * 管理后台 AI 智能配置接口 DTO。
 */
public final class AiConfigRecords {

    private AiConfigRecords() {
    }

    /**
     * 创建调价需求解析的三态响应：DRAFT 草案、AMBIGUOUS 多候选、ANSWER 查询答案。
     */
    public interface CreateDraftResult {
    }

    public record CreateDraftRequest(
            @Size(max = 1000, message = "instruction 最长 1000 字")
            String instruction,
            String imageBase64,
            String imageMediaType
    ) {
    }

    public record ResolveDraftRequest(
            @NotBlank(message = "instruction 不能为空")
            @Size(max = 1000, message = "instruction 最长 1000 字")
            String instruction,
            @NotNull(message = "operation 不能为空")
            KimiPriceChangeParse.KimiPriceChangeOperation operation,
            @NotBlank(message = "candidateKey 不能为空")
            String candidateKey
    ) {
    }

    public record DraftItemView(
            String action,
            String actionLabel,
            String currentText,
            String valueText,
            Long currentPriceCent,
            Long priceCent,
            String domain,
            String targetLabel,
            Map<String, Object> detail
    ) {
    }

    public record AmbiguousCandidateView(
            String key,
            String label,
            Long currentPriceCent,
            Map<String, Object> detail
    ) {
    }

    public record AmbiguityView(
            String message,
            KimiPriceChangeParse.KimiPriceChangeOperation operation,
            List<AmbiguousCandidateView> candidates
    ) {
    }

    public record AmbiguousDraftResult(
            String status,
            String instruction,
            String summary,
            AmbiguityView ambiguity
    ) implements CreateDraftResult {
    }

    public record AnswerResult(
            String status,
            String instruction,
            String answer
    ) implements CreateDraftResult {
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
    ) implements CreateDraftResult {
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
