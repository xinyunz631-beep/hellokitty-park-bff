package com.example.hellokitty.xxljob.holiday;

import java.util.List;

/**
 * 外部节假日数据客户端。
 */
public interface HolidayProviderClient {

    /**
     * 拉取指定年份的节假日数据。
     */
    List<HolidaySyncItem> fetchYear(int year);
}
