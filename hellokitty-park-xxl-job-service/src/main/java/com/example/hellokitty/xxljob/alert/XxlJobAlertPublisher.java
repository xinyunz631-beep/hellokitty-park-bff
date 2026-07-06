package com.example.hellokitty.xxljob.alert;

/**
 * 发布 XXL-JOB 执行结果告警消息。
 */
public interface XxlJobAlertPublisher {

    void publish(XxlJobExecutionAlertMessage message);
}
