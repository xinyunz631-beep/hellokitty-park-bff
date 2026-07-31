package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * AI 智能配置调价草稿 MyBatis Mapper。
 */
@Mapper
public interface AdminAiConfigDraftMapper {

    int insertDraft(
            @Param("draftId") String draftId,
            @Param("instruction") String instruction,
            @Param("summary") String summary,
            @Param("itemsJson") String itemsJson,
            @Param("status") String status,
            @Param("createdBy") String createdBy,
            @Param("createdAt") OffsetDateTime createdAt
    );

    DraftRow findDraftById(@Param("draftId") String draftId);

    long countDrafts();

    List<DraftRow> findDrafts(@Param("limit") int limit, @Param("offset") int offset);

    int updateDraftApplyResult(
            @Param("draftId") String draftId,
            @Param("status") String status,
            @Param("appliedBy") String appliedBy,
            @Param("appliedAt") OffsetDateTime appliedAt,
            @Param("applyMessage") String applyMessage
    );

    record DraftRow(
            String draftId,
            String instruction,
            String summary,
            String items,
            String status,
            String createdBy,
            OffsetDateTime createdAt,
            String appliedBy,
            OffsetDateTime appliedAt,
            String applyMessage
    ) {
    }
}
