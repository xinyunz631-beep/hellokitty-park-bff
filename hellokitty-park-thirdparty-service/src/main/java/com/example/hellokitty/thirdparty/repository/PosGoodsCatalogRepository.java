package com.example.hellokitty.thirdparty.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

/**
 * POS 商品名称目录：商城标题优先，其次深大商品主数据。
 */
@Repository
public class PosGoodsCatalogRepository {

    private final JdbcTemplate jdbcTemplate;

    public PosGoodsCatalogRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long findSellPriceCent(String productId) {
        if (!StringUtils.hasText(productId)) {
            return 0L;
        }
        Long price = jdbcTemplate.query(
                """
                        SELECT price
                          FROM (
                                SELECT p.min_price AS price, 1 AS rank
                                  FROM admin_mall_product p
                                 WHERE p.deleted = FALSE
                                   AND (p.spu_id = ? OR p.product_code = ?)
                                   AND COALESCE(p.min_price, 0) > 0
                                UNION ALL
                                SELECT g.sell_price_cent AS price, 2 AS rank
                                  FROM admin_shenda_goods_master g
                                 WHERE g.deleted = FALSE
                                   AND g.goods_code = ?
                                   AND COALESCE(g.sell_price_cent, 0) > 0
                          ) t
                         ORDER BY rank ASC
                         LIMIT 1
                        """,
                rs -> rs.next() ? rs.getLong("price") : 0L,
                productId.trim(),
                productId.trim(),
                productId.trim()
        );
        return price == null ? 0L : Math.max(price, 0L);
    }

    public String findItemName(String productId) {
        if (!StringUtils.hasText(productId)) {
            return "";
        }
        return jdbcTemplate.query(
                """
                        SELECT name
                          FROM (
                                SELECT p.title AS name, 1 AS rank
                                  FROM admin_mall_product p
                                 WHERE p.deleted = FALSE
                                   AND (p.spu_id = ? OR p.product_code = ?)
                                   AND COALESCE(NULLIF(TRIM(p.title), ''), '') != ''
                                UNION ALL
                                SELECT g.goods_name AS name, 2 AS rank
                                  FROM admin_shenda_goods_master g
                                 WHERE g.deleted = FALSE
                                   AND g.goods_code = ?
                                   AND COALESCE(NULLIF(TRIM(g.goods_name), ''), '') != ''
                          ) t
                         ORDER BY rank ASC
                         LIMIT 1
                        """,
                rs -> rs.next() ? defaultText(rs.getString("name")) : "",
                productId.trim(),
                productId.trim(),
                productId.trim()
        );
    }

    private static String defaultText(String value) {
        return value == null ? "" : value.trim();
    }
}
