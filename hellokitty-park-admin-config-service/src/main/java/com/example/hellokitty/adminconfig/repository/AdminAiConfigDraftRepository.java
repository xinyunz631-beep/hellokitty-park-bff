package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.ai.AiConfigRecords;
import com.example.hellokitty.adminconfig.mapper.AdminAiConfigDraftMapper;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * AI 智能配置调价草稿仓库，负责原文、解析项和确认人的持久化。
 */
@Repository
public class AdminAiConfigDraftRepository {

    private static final ZoneOffset DEFAULT_OFFSET = ZoneOffset.ofHours(8);
    private static final DateTimeFormatter FRONTEND_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final TypeReference<List<AiConfigRecords.DraftItemView>> ITEM_LIST_TYPE = new TypeReference<>() {
    };
    private static final int INSTRUCTION_EXCERPT_LENGTH = 50;

    private final AdminAiConfigDraftMapper adminAiConfigDraftMapper;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public AdminAiConfigDraftRepository(AdminAiConfigDraftMapper adminAiConfigDraftMapper) {
        this.adminAiConfigDraftMapper = adminAiConfigDraftMapper;
    }

    public AiConfigRecords.DraftView createDraft(
            String draftId,
            String instruction,
            String summary,
            List<AiConfigRecords.DraftItemView> items,
            String operator
    ) {
        int affected = adminAiConfigDraftMapper.insertDraft(
                draftId,
                instruction,
                summary,
                writeItems(items),
                "DRAFT",
                operator,
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存 AI 配置草稿失败");
        }
        return findRequired(draftId);
    }

    public AiConfigRecords.DraftView findRequired(String draftId) {
        AdminAiConfigDraftMapper.DraftRow row = adminAiConfigDraftMapper.findDraftById(draftId);
        if (row == null) {
            throw new BizException("ADMIN_AI_DRAFT_NOT_FOUND", "AI 配置草稿不存在");
        }
        return toView(row);
    }

    public PageResult<AiConfigRecords.DraftSummaryView> findDrafts(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 100));
        long total = adminAiConfigDraftMapper.countDrafts();
        List<AiConfigRecords.DraftSummaryView> list = adminAiConfigDraftMapper
                .findDrafts(normalizedSize, (normalizedPage - 1) * normalizedSize)
                .stream()
                .map(this::toSummaryView)
                .toList();
        return new PageResult<>(total, list, normalizedPage, normalizedSize);
    }

    public void updateApplyResult(String draftId, String status, String operator, String applyMessage) {
        int affected = adminAiConfigDraftMapper.updateDraftApplyResult(
                draftId,
                status,
                operator,
                OffsetDateTime.now(),
                applyMessage
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_AI_DRAFT_NOT_FOUND", "AI 配置草稿不存在");
        }
    }

    private AiConfigRecords.DraftView toView(AdminAiConfigDraftMapper.DraftRow row) {
        return new AiConfigRecords.DraftView(
                row.draftId(),
                row.instruction(),
                row.summary(),
                row.status(),
                readItems(row.items()),
                row.createdBy(),
                formatDate(row.createdAt()),
                row.appliedBy(),
                row.appliedAt() == null ? null : formatDate(row.appliedAt()),
                row.applyMessage()
        );
    }

    private AiConfigRecords.DraftSummaryView toSummaryView(AdminAiConfigDraftMapper.DraftRow row) {
        return new AiConfigRecords.DraftSummaryView(
                row.draftId(),
                excerpt(row.instruction()),
                row.status(),
                readItems(row.items()).size(),
                row.createdBy(),
                formatDate(row.createdAt()),
                row.appliedBy(),
                row.appliedAt() == null ? null : formatDate(row.appliedAt())
        );
    }

    private String excerpt(String instruction) {
        if (instruction == null || instruction.length() <= INSTRUCTION_EXCERPT_LENGTH) {
            return instruction;
        }
        return instruction.substring(0, INSTRUCTION_EXCERPT_LENGTH) + "…";
    }

    private String writeItems(List<AiConfigRecords.DraftItemView> items) {
        try {
            return objectMapper.writeValueAsString(items == null ? List.of() : items);
        } catch (Exception exception) {
            throw new IllegalStateException("序列化 AI 配置草稿明细失败", exception);
        }
    }

    private List<AiConfigRecords.DraftItemView> readItems(String items) {
        try {
            List<AiConfigRecords.DraftItemView> read = objectMapper.readValue(items, ITEM_LIST_TYPE);
            return read == null ? List.of() : read;
        } catch (Exception exception) {
            return List.of();
        }
    }

    private String formatDate(OffsetDateTime value) {
        return value.withOffsetSameInstant(DEFAULT_OFFSET).format(FRONTEND_DATE_TIME);
    }
}
