package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台营销中心配置 Mapper。
 */
@Mapper
public interface MarketingAdminMapper {

    long countRecords(
            @Param("tableName") String tableName,
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("status") String status
    );

    List<MarketingRow> findRecords(
            @Param("tableName") String tableName,
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MarketingRow findRecordByIdentity(
            @Param("tableName") String tableName,
            @Param("identity") String identity
    );

    int upsertRecord(
            @Param("tableName") String tableName,
            @Param("recordId") String recordId,
            @Param("title") String title,
            @Param("publishStatus") String publishStatus,
            @Param("status") String status,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    record MarketingRow(
            String id,
            String recordId,
            String title,
            String publishStatus,
            String status,
            String payload,
            String operator,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
