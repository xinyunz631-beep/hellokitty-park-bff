package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.content.ParkGuidePageView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * 园区导览运行态读取：优先读小程序广告位 park_guide，兼容旧 CMS parkGuide 快照。
 */
@Repository
public class ParkGuideRuntimeRepository {

    static final String PARK_GUIDE_SLOT_CODE = "park_guide";

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    public ParkGuideRuntimeRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public ParkGuidePageView findPage() {
        List<ParkGuideRuntimeViews.ConfigRow> adRows = findAdConfigRows();
        if (!adRows.isEmpty()) {
            return ParkGuideRuntimeViews.toPage(adRows, objectMapper);
        }
        return ParkGuideRuntimeViews.toPage(findCmsConfigRows(), objectMapper);
    }

    private List<ParkGuideRuntimeViews.ConfigRow> findAdConfigRows() {
        return jdbcTemplate.query(
                """
                        SELECT a.id::text AS id,
                               a.ad_no,
                               a.ad_name,
                               a.title,
                               a.subtitle,
                               a.content,
                               a.description,
                               a.sort_order,
                               COALESCE(
                                    NULLIF(BTRIM(a.background_image), ''),
                                    NULLIF(BTRIM(a.material_image), ''),
                                    NULLIF(BTRIM(a.mobile_image_url), ''),
                                    NULLIF(BTRIM(a.image_url), ''),
                                    NULLIF(BTRIM(a.icon_image), '')
                               ) AS image_url,
                               a.jump_type,
                               a.jump_target
                          FROM admin_mini_program_ad a
                          JOIN admin_mini_program_ad_page p
                            ON p.page_code = a.page_code
                           AND p.deleted = FALSE
                           AND p.status = 'ENABLED'
                          JOIN admin_mini_program_ad_slot s
                            ON s.page_code = a.page_code
                           AND s.slot_code = a.slot_code
                           AND s.deleted = FALSE
                           AND s.status = 'ENABLED'
                         WHERE a.deleted = FALSE
                           AND a.status = 'ENABLED'
                           AND a.slot_code = ?
                           AND (a.effective_at IS NULL OR a.effective_at <= CURRENT_TIMESTAMP)
                           AND (a.expired_at IS NULL OR a.expired_at > CURRENT_TIMESTAMP)
                         ORDER BY a.sort_order ASC NULLS LAST, a.id ASC
                        """,
                (rs, rowNum) -> ParkGuideRuntimeViews.fromAd(
                        rs.getString("id"),
                        rs.getString("ad_no"),
                        rs.getString("ad_name"),
                        rs.getString("title"),
                        rs.getString("subtitle"),
                        rs.getString("content"),
                        rs.getString("description"),
                        (Integer) rs.getObject("sort_order"),
                        rs.getString("image_url"),
                        rs.getString("jump_type"),
                        rs.getString("jump_target"),
                        objectMapper
                ),
                PARK_GUIDE_SLOT_CODE
        );
    }

    private List<ParkGuideRuntimeViews.ConfigRow> findCmsConfigRows() {
        return jdbcTemplate.query(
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
    }
}
