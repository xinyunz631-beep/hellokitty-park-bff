package com.example.hellokitty.xxljob.alert;

/**
 * 将 XXL-JOB 执行结果发送到外部告警通道。
 */
public interface XxlJobAlertSender {

    void send(XxlJobExecutionAlertMessage message);
}
