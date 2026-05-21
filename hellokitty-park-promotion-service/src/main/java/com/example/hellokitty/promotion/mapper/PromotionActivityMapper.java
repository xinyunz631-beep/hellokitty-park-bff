package com.example.hellokitty.promotion.mapper;

import com.example.hellokitty.promotion.repository.model.PromotionActivityRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 促销活动 MyBatis 查询。
 */
@Mapper
public interface PromotionActivityMapper {

    /**
     * 查询当前有效且满足节假日可用条件的促销活动。
     */
    List<PromotionActivityRecord> selectAvailableActivities(
            @Param("sceneType") String sceneType,
            @Param("bizTime") OffsetDateTime bizTime,
            @Param("holidayMode") boolean holidayMode
    );
}
