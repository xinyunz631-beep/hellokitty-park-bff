package com.example.hellokitty.xxljob.holiday;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;

/**
 * 促销节假日日历入库仓库。
 */
@Repository
public class PromotionHolidaySyncRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public PromotionHolidaySyncRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 将节假日同步到 promotion_holiday_calendar。
     */
    public int upsert(String sceneType, HolidaySyncItem item, long syncVersion, OffsetDateTime syncedAt) {
        String sql = """
                INSERT INTO promotion_holiday_calendar (
                    holiday_no, scene_type, holiday_date, holiday_name, holiday_type,
                    promotion_available, status, description, sync_version, last_sync_at,
                    created_by, updated_by
                ) VALUES (
                    :holidayNo, :sceneType, :holidayDate, :holidayName, :holidayType,
                    :promotionAvailable, 'ENABLED', :description, :syncVersion, :lastSyncAt,
                    'xxl-job', 'xxl-job'
                )
                ON CONFLICT (scene_type, holiday_date) DO UPDATE SET
                    holiday_no = EXCLUDED.holiday_no,
                    holiday_name = EXCLUDED.holiday_name,
                    holiday_type = EXCLUDED.holiday_type,
                    promotion_available = EXCLUDED.promotion_available,
                    status = 'ENABLED',
                    description = EXCLUDED.description,
                    sync_version = EXCLUDED.sync_version,
                    last_sync_at = EXCLUDED.last_sync_at,
                    updated_by = 'xxl-job',
                    updated_at = CURRENT_TIMESTAMP,
                    deleted = FALSE,
                    version = promotion_holiday_calendar.version + 1
                """;
        return jdbcTemplate.update(sql, new MapSqlParameterSource()
                .addValue("holidayNo", holidayNo(sceneType, item))
                .addValue("sceneType", sceneType)
                .addValue("holidayDate", item.holidayDate())
                .addValue("holidayName", item.holidayName())
                .addValue("holidayType", item.holidayType())
                .addValue("promotionAvailable", item.promotionAvailable())
                .addValue("description", item.description() + "，source=" + item.sourceCode())
                .addValue("syncVersion", syncVersion)
                .addValue("lastSyncAt", syncedAt));
    }

    /**
     * 生成节假日配置编号。
     */
    public String holidayNo(String sceneType, HolidaySyncItem item) {
        return "HOLIDAY_" + sceneType + "_" + item.holidayDate().toString().replace("-", "");
    }
}
