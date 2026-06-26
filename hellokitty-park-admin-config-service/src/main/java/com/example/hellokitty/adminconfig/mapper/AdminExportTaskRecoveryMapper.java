package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;

/**
 * 管理后台导出任务恢复 Mapper。
 */
@Mapper
public interface AdminExportTaskRecoveryMapper {

    int failStaleMemberExportTasks(
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt,
            @Param("staleBefore") OffsetDateTime staleBefore,
            @Param("failureReason") String failureReason
    );

    int failStaleOrderExportTasks(
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt,
            @Param("staleBefore") OffsetDateTime staleBefore,
            @Param("failureReason") String failureReason
    );

    int failStaleMarketingCouponExportTasks(
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt,
            @Param("staleBefore") OffsetDateTime staleBefore,
            @Param("failureReason") String failureReason
    );

    int failStaleThirdPartyCouponExportTasks(
            @Param("now") OffsetDateTime now,
            @Param("staleBefore") OffsetDateTime staleBefore,
            @Param("failureReason") String failureReason
    );

    int failStaleGenericExportCenterTasks(
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt,
            @Param("staleBefore") OffsetDateTime staleBefore,
            @Param("failureReason") String failureReason
    );
}
