package com.example.hellokitty.thirdparty.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;

/**
 * POS legacy mobileapi 登录态仓库。
 */
@Repository
public class PosMobileApiSessionRepository {

    private static final String INSERT_SQL = """
            INSERT INTO thirdparty_pos_mobile_session (
                token_hash, username, expires_at, created_at, last_used_at
            )
            VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (token_hash) DO UPDATE
               SET username = EXCLUDED.username,
                   expires_at = EXCLUDED.expires_at,
                   last_used_at = CURRENT_TIMESTAMP
            """;

    private final JdbcTemplate jdbcTemplate;

    public PosMobileApiSessionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(String tokenHash, String username, OffsetDateTime expiresAt) {
        jdbcTemplate.update(INSERT_SQL, tokenHash, username, expiresAt);
    }

    public boolean touchIfValid(String tokenHash) {
        int affected = jdbcTemplate.update(
                """
                        UPDATE thirdparty_pos_mobile_session
                           SET last_used_at = CURRENT_TIMESTAMP
                         WHERE token_hash = ?
                           AND expires_at > CURRENT_TIMESTAMP
                        """,
                tokenHash
        );
        return affected > 0;
    }
}
