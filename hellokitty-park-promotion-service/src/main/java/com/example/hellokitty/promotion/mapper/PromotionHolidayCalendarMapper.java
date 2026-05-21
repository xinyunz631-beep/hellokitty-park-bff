package com.example.hellokitty.promotion.mapper;

import com.example.hellokitty.promotion.repository.model.PromotionHolidayRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 节假日促销日历 MyBatis 查询。
 */
@Mapper
public interface PromotionHolidayCalendarMapper {

    /**
     * 查询指定日期和场景的节假日促销配置，场景配置优先于 ALL 配置。
     */
    PromotionHolidayRecord selectHoliday(
            @Param("sceneType") String sceneType,
            @Param("holidayDate") LocalDate holidayDate
    );
}
