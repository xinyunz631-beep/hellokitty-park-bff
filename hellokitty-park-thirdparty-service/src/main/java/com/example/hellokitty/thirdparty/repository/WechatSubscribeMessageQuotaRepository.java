package com.example.hellokitty.thirdparty.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 同步更新用户按模板记录的微信订阅消息可用次数。
 *
 * <p>发送成功后扣减 1 次；微信返回 43101（无可用订阅授权）时自动清零剩余次数。</p>
 */
@Repository
public class WechatSubscribeMessageQuotaRepository {

    private static final String CONSUME_ONE_SQL = """
            UPDATE crm_member_subscribe_message_quota
               SET remaining_count = GREATEST(remaining_count - 1, 0),
                   total_consumed_count = total_consumed_count + 1,
                   last_consumed_at = CURRENT_TIMESTAMP,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform = 'WECHAT'
               AND app_id = ?
               AND external_user_id = ?
               AND template_id = ?
            """;

    private static final String CLEAR_REMAINING_SQL = """
            UPDATE crm_member_subscribe_message_quota
               SET remaining_count = 0,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform = 'WECHAT'
               AND app_id = ?
               AND external_user_id = ?
               AND template_id = ?
               AND remaining_count > 0
            """;

    private final JdbcTemplate jdbcTemplate;

    public WechatSubscribeMessageQuotaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 微信消息发送成功后将对应模板剩余次数减 1（最低为 0）。 */
    public void consumeOne(String appId, String openId, String templateId) {
        jdbcTemplate.update(CONSUME_ONE_SQL, appId, openId, templateId);
    }

    /** 微信明确返回 43101（用户拒收/无可用次数）时将本地估算次数清零。 */
    public void clearRemaining(String appId, String openId, String templateId) {
        jdbcTemplate.update(CLEAR_REMAINING_SQL, appId, openId, templateId);
    }
}
