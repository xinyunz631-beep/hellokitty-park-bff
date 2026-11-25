package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 会员券订阅通知 outbox 的持久化入口。
 */
@Mapper
public interface CouponNotificationMapper {

    /** 查询待投递的订阅通知事件。 */
    List<CouponNotificationEventRow> findPendingEvents(
            @Param("now") OffsetDateTime now,
            @Param("limit") int limit
    );

    /** 按事件编号读取订阅通知事件。 */
    CouponNotificationEventRow findEventById(@Param("eventId") String eventId);

    /** 查询券实例、券模板及会员当前微信身份。 */
    CouponNotificationCouponRow findCouponDetailsByCouponNo(@Param("couponNo") String couponNo);

    /** 将已发布到 RabbitMQ 的事件更新为 QUEUED。 */
    int markQueued(@Param("eventId") String eventId, @Param("now") OffsetDateTime now);

    /** 记录 MQ 投递失败并安排退避重试。 */
    int schedulePublishRetry(
            @Param("eventId") String eventId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("nextAttemptAt") OffsetDateTime nextAttemptAt,
            @Param("now") OffsetDateTime now
    );

    /** 保存微信发送结果；重复消费不会覆盖终态。 */
    int completeEvent(
            @Param("eventId") String eventId,
            @Param("status") String status,
            @Param("messageId") String messageId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("now") OffsetDateTime now
    );

    /** 同步更新原管理端发券接口的异步通知状态。 */
    int updateGrantOperationResult(
            @Param("couponNo") String couponNo,
            @Param("messageStatus") String messageStatus,
            @Param("messageId") String messageId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("now") OffsetDateTime now
    );
}
