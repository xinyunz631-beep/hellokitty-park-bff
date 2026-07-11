CREATE DATABASE IF NOT EXISTS `xxl_job` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `xxl_job`;

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_group`
(
    `id`           INT(11)     NOT NULL AUTO_INCREMENT,
    `app_name`     VARCHAR(64) NOT NULL,
    `title`        VARCHAR(64) NOT NULL,
    `address_type` TINYINT(4)  NOT NULL DEFAULT '0',
    `address_list` TEXT,
    `update_time`  DATETIME             DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_registry`
(
    `id`             BIGINT(20)   NOT NULL AUTO_INCREMENT,
    `registry_group` VARCHAR(50)  NOT NULL,
    `registry_key`   VARCHAR(255) NOT NULL,
    `registry_value` VARCHAR(255) NOT NULL,
    `update_time`    DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `i_g_k_v` (`registry_group`, `registry_key`, `registry_value`) USING BTREE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_info`
(
    `id`                        INT(11)      NOT NULL AUTO_INCREMENT,
    `job_group`                 INT(11)      NOT NULL,
    `job_desc`                  VARCHAR(255) NOT NULL,
    `add_time`                  DATETIME              DEFAULT NULL,
    `update_time`               DATETIME              DEFAULT NULL,
    `author`                    VARCHAR(64)           DEFAULT NULL,
    `alarm_email`               VARCHAR(255)          DEFAULT NULL,
    `schedule_type`             VARCHAR(50)  NOT NULL DEFAULT 'NONE',
    `schedule_conf`             VARCHAR(128)          DEFAULT NULL,
    `misfire_strategy`          VARCHAR(50)  NOT NULL DEFAULT 'DO_NOTHING',
    `executor_route_strategy`   VARCHAR(50)           DEFAULT NULL,
    `executor_handler`          VARCHAR(255)          DEFAULT NULL,
    `executor_param`            TEXT                  DEFAULT NULL,
    `executor_block_strategy`   VARCHAR(50)           DEFAULT NULL,
    `executor_timeout`          INT(11)      NOT NULL DEFAULT '0',
    `executor_fail_retry_count` INT(11)      NOT NULL DEFAULT '0',
    `glue_type`                 VARCHAR(50)  NOT NULL,
    `glue_source`               MEDIUMTEXT,
    `glue_remark`               VARCHAR(128)          DEFAULT NULL,
    `glue_updatetime`           DATETIME              DEFAULT NULL,
    `child_jobid`               VARCHAR(255)          DEFAULT NULL,
    `trigger_status`            TINYINT(4)   NOT NULL DEFAULT '0',
    `trigger_last_time`         BIGINT(13)   NOT NULL DEFAULT '0',
    `trigger_next_time`         BIGINT(13)   NOT NULL DEFAULT '0',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_logglue`
(
    `id`          INT(11)      NOT NULL AUTO_INCREMENT,
    `job_id`      INT(11)      NOT NULL,
    `glue_type`   VARCHAR(50) DEFAULT NULL,
    `glue_source` MEDIUMTEXT,
    `glue_remark` VARCHAR(128) NOT NULL,
    `add_time`    DATETIME    DEFAULT NULL,
    `update_time` DATETIME    DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_log`
(
    `id`                        BIGINT(20)   NOT NULL AUTO_INCREMENT,
    `job_group`                 INT(11)      NOT NULL,
    `job_id`                    INT(11)      NOT NULL,
    `executor_address`          VARCHAR(255) DEFAULT NULL,
    `executor_handler`          VARCHAR(255) DEFAULT NULL,
    `executor_param`            TEXT,
    `executor_sharding_param`   VARCHAR(20)  DEFAULT NULL,
    `executor_fail_retry_count` INT(11)      NOT NULL DEFAULT '0',
    `trigger_time`              DATETIME     DEFAULT NULL,
    `trigger_code`              INT(11)      NOT NULL,
    `trigger_msg`               TEXT,
    `handle_time`               DATETIME     DEFAULT NULL,
    `handle_code`               INT(11)      NOT NULL,
    `handle_msg`                TEXT,
    `alarm_status`              TINYINT(4)   NOT NULL DEFAULT '0',
    PRIMARY KEY (`id`),
    KEY `I_trigger_time` (`trigger_time`),
    KEY `I_handle_code` (`handle_code`),
    KEY `I_jobgroup` (`job_group`),
    KEY `I_jobid` (`job_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_log_report`
(
    `id`            INT(11) NOT NULL AUTO_INCREMENT,
    `trigger_day`   DATETIME         DEFAULT NULL,
    `running_count` INT(11) NOT NULL DEFAULT '0',
    `suc_count`     INT(11) NOT NULL DEFAULT '0',
    `fail_count`    INT(11) NOT NULL DEFAULT '0',
    `update_time`   DATETIME         DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `i_trigger_day` (`trigger_day`) USING BTREE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_lock`
(
    `lock_name` VARCHAR(50) NOT NULL,
    PRIMARY KEY (`lock_name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS `xxl_job_user`
(
    `id`         INT(11)      NOT NULL AUTO_INCREMENT,
    `username`   VARCHAR(50)  NOT NULL,
    `password`   VARCHAR(100) NOT NULL,
    `token`      VARCHAR(100) DEFAULT NULL,
    `role`       TINYINT(4)   NOT NULL,
    `permission` VARCHAR(255) DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `i_username` (`username`) USING BTREE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

INSERT INTO `xxl_job_group` (`id`, `app_name`, `title`, `address_type`, `address_list`, `update_time`)
VALUES (1, 'hellokitty-park-xxl-job-service', 'HelloKitty Park Job Executor', 1, 'http://host.docker.internal:9997', NOW())
ON DUPLICATE KEY UPDATE
    `app_name` = VALUES(`app_name`),
    `title` = VALUES(`title`),
    `address_type` = VALUES(`address_type`),
    `address_list` = VALUES(`address_list`),
    `update_time` = NOW();

INSERT INTO `xxl_job_info` (`id`, `job_group`, `job_desc`, `add_time`, `update_time`, `author`, `alarm_email`,
                            `schedule_type`, `schedule_conf`, `misfire_strategy`, `executor_route_strategy`,
                            `executor_handler`, `executor_param`, `executor_block_strategy`, `executor_timeout`,
                            `executor_fail_retry_count`, `glue_type`, `glue_source`, `glue_remark`, `glue_updatetime`,
                            `child_jobid`)
VALUES (1, 1, '同步节假日到 promotion_holiday_calendar', NOW(), NOW(), 'local', '',
        'CRON', '0 30 2 * * ?', 'DO_NOTHING', 'FIRST',
        'holidaySyncJobHandler', '2026,2027', 'SERIAL_EXECUTION', 120, 0,
        'BEAN', '', 'Local holiday sync job', NOW(), '')
ON DUPLICATE KEY UPDATE
    `job_group` = VALUES(`job_group`),
    `job_desc` = VALUES(`job_desc`),
    `update_time` = NOW(),
    `schedule_type` = VALUES(`schedule_type`),
    `schedule_conf` = VALUES(`schedule_conf`),
    `executor_route_strategy` = VALUES(`executor_route_strategy`),
    `executor_handler` = VALUES(`executor_handler`),
    `executor_param` = VALUES(`executor_param`),
    `executor_block_strategy` = VALUES(`executor_block_strategy`),
    `executor_timeout` = VALUES(`executor_timeout`);

INSERT INTO `xxl_job_info` (`id`, `job_group`, `job_desc`, `add_time`, `update_time`, `author`, `alarm_email`,
                            `schedule_type`, `schedule_conf`, `misfire_strategy`, `executor_route_strategy`,
                            `executor_handler`, `executor_param`, `executor_block_strategy`, `executor_timeout`,
                            `executor_fail_retry_count`, `glue_type`, `glue_source`, `glue_remark`, `glue_updatetime`,
                            `child_jobid`)
VALUES (2, 1, 'Close unpaid orders after 30 minutes', NOW(), NOW(), 'hellokitty', '',
        'CRON', '0 0 1 * * ?', 'DO_NOTHING', 'FIRST',
        'orderUnpaidTimeoutCloseJobHandler', '30', 'SERIAL_EXECUTION', 300, 0,
        'BEAN', '', 'Local order unpaid timeout close job', NOW(), '')
ON DUPLICATE KEY UPDATE
    `job_group` = VALUES(`job_group`),
    `job_desc` = VALUES(`job_desc`),
    `update_time` = NOW(),
    `schedule_type` = VALUES(`schedule_type`),
    `schedule_conf` = VALUES(`schedule_conf`),
    `executor_route_strategy` = VALUES(`executor_route_strategy`),
    `executor_handler` = VALUES(`executor_handler`),
    `executor_param` = VALUES(`executor_param`),
    `executor_block_strategy` = VALUES(`executor_block_strategy`),
    `executor_timeout` = VALUES(`executor_timeout`);

INSERT INTO `xxl_job_info` (`id`, `job_group`, `job_desc`, `add_time`, `update_time`, `author`, `alarm_email`,
                            `schedule_type`, `schedule_conf`, `misfire_strategy`, `executor_route_strategy`,
                            `executor_handler`, `executor_param`, `executor_block_strategy`, `executor_timeout`,
                            `executor_fail_retry_count`, `glue_type`, `glue_source`, `glue_remark`, `glue_updatetime`,
                            `child_jobid`)
VALUES (3, 1, 'Sync Zhiyoubao ticket verification status', NOW(), NOW(), 'hellokitty', '',
        'CRON', '0 0/5 * * * ?', 'DO_NOTHING', 'FIRST',
        'zhiyoubaoStatusSyncJobHandler', 'limit=100', 'SERIAL_EXECUTION', 180, 0,
        'BEAN', '', 'Local Zhiyoubao ticket verification status sync job', NOW(), '')
ON DUPLICATE KEY UPDATE
    `job_group` = VALUES(`job_group`),
    `job_desc` = VALUES(`job_desc`),
    `update_time` = NOW(),
    `schedule_type` = VALUES(`schedule_type`),
    `schedule_conf` = VALUES(`schedule_conf`),
    `executor_route_strategy` = VALUES(`executor_route_strategy`),
    `executor_handler` = VALUES(`executor_handler`),
    `executor_param` = VALUES(`executor_param`),
    `executor_block_strategy` = VALUES(`executor_block_strategy`),
    `executor_timeout` = VALUES(`executor_timeout`);

INSERT INTO `xxl_job_user` (`id`, `username`, `password`, `role`, `permission`)
VALUES (1, 'admin', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 1, NULL)
ON DUPLICATE KEY UPDATE
    `username` = VALUES(`username`),
    `password` = VALUES(`password`),
    `role` = VALUES(`role`),
    `permission` = VALUES(`permission`);

INSERT INTO `xxl_job_lock` (`lock_name`)
VALUES ('schedule_lock')
ON DUPLICATE KEY UPDATE `lock_name` = VALUES(`lock_name`);
