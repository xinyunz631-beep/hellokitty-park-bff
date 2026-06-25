package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台系统配置 Mapper。
 */
@Mapper
public interface AdminSystemConfigMapper {

    long countConfigs(
            @Param("keywordLike") String keywordLike,
            @Param("kind") String kind,
            @Param("status") String status
    );

    List<SystemConfigRow> findConfigs(
            @Param("keywordLike") String keywordLike,
            @Param("kind") String kind,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    SystemConfigRow findConfigById(@Param("configId") String configId);

    int upsertConfig(
            @Param("configId") String configId,
            @Param("configCode") String configCode,
            @Param("title") String title,
            @Param("kind") String kind,
            @Param("bizDomain") String bizDomain,
            @Param("status") String status,
            @Param("ownerTeam") String ownerTeam,
            @Param("ownerName") String ownerName,
            @Param("summary") String summary,
            @Param("sortOrder") Integer sortOrder,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("payload") String payload
    );

    record SystemConfigRow(
            String configId,
            String configCode,
            String title,
            String kind,
            String bizDomain,
            String status,
            String ownerTeam,
            String ownerName,
            String summary,
            Integer sortOrder,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            String payload,
            OffsetDateTime updatedAt
    ) {
    }
}
