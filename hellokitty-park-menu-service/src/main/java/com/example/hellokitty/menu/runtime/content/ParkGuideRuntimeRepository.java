package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.content.ParkGuidePageView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * 园区导览运行态读取，复用管理端 parkGuide 内容快照。
 */
@Repository
public class ParkGuideRuntimeRepository {

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    public ParkGuideRuntimeRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public ParkGuidePageView findPage() {
        List<ParkGuideRuntimeViews.ConfigRow> rows = jdbcTemplate.query(
                """
                        SELECT config_id,
                               title,
                               summary,
                               sort_order,
                               payload::text AS payload
                          FROM admin_system_config
                         WHERE deleted = FALSE
                           AND kind = 'assets'
                           AND status = 'active'
                           AND publish_status = 'published'
                           AND payload ->> 'resourceType' = 'parkGuide'
                           AND (
                                channels ? 'miniProgram'
                                OR payload -> 'channels' ? 'miniProgram'
                           )
                           AND effective_at <= CURRENT_TIMESTAMP
                           AND (expired_at IS NULL OR expired_at > CURRENT_TIMESTAMP)
                         ORDER BY sort_order ASC NULLS LAST, updated_at DESC, id DESC
                        """,
                (rs, rowNum) -> new ParkGuideRuntimeViews.ConfigRow(
                        rs.getString("config_id"),
                        rs.getString("title"),
                        rs.getString("summary"),
                        (Integer) rs.getObject("sort_order"),
                        rs.getString("payload")
                )
        );
        return ParkGuideRuntimeViews.toPage(rows, objectMapper);
    }
}
