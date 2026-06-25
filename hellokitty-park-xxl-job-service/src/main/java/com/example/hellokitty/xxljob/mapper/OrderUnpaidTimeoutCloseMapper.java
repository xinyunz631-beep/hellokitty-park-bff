package com.example.hellokitty.xxljob.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 未支付订单超时关闭 Mapper。
 */
@Mapper
public interface OrderUnpaidTimeoutCloseMapper {

    int insertTimeoutCloseEvents(@Param("timeoutMinutes") int timeoutMinutes);

    int releaseInventoryLocks(@Param("timeoutMinutes") int timeoutMinutes);

    int releasePromotionCoupons(@Param("timeoutMinutes") int timeoutMinutes);

    int releasePromotionSnapshots(@Param("timeoutMinutes") int timeoutMinutes);

    int closeExpiredUnpaidOrders(@Param("timeoutMinutes") int timeoutMinutes);
}
