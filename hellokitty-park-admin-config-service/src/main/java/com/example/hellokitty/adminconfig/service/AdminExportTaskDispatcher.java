package com.example.hellokitty.adminconfig.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 事务提交后调度导出任务，避免后台线程读取未提交任务行。
 */
@Component
public class AdminExportTaskDispatcher {

    private static final Logger log = LoggerFactory.getLogger(AdminExportTaskDispatcher.class);

    private final TaskExecutor taskExecutor;

    public AdminExportTaskDispatcher(@Qualifier("adminExportTaskExecutor") TaskExecutor taskExecutor) {
        this.taskExecutor = taskExecutor;
    }

    public void dispatchAfterCommit(String taskId, Runnable task) {
        Runnable guardedTask = () -> {
            try {
                task.run();
            } catch (RuntimeException exception) {
                log.error("admin export task failed unexpectedly, taskId={}", taskId, exception);
            }
        };
        Runnable submitTask = () -> taskExecutor.execute(guardedTask);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            submitTask.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                submitTask.run();
            }
        });
    }
}
