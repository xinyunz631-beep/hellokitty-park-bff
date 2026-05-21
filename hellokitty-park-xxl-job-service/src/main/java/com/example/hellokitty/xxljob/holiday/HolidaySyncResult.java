package com.example.hellokitty.xxljob.holiday;

import java.util.List;

/**
 * 节假日同步结果。
 *
 * @param years        同步年份
 * @param fetchedCount 外部接口返回和本地补齐的总数量
 * @param savedCount   入库数量
 * @param cacheCount   刷新 Redis 数量
 */
public record HolidaySyncResult(
        List<Integer> years,
        int fetchedCount,
        int savedCount,
        int cacheCount
) {
}
