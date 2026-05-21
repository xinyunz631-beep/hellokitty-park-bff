package com.example.hellokitty.xxljob.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.xxljob.holiday.HolidaySyncResult;
import com.example.hellokitty.xxljob.holiday.HolidaySyncService;
import org.springframework.stereotype.Service;

/**
 * 提供给 BFF 调用的调度任务服务门面。
 */
@Service
public class XxlJobService {

    private final HolidaySyncService holidaySyncService;

    public XxlJobService(HolidaySyncService holidaySyncService) {
        this.holidaySyncService = holidaySyncService;
    }

    /**
     * 返回当前调度模块状态。
     */
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-xxl-job-service", "READY");
    }

    /**
     * 手动触发节假日同步，用于控制台或 BFF 运维入口。
     */
    public HolidaySyncResult syncHoliday(String years) {
        return holidaySyncService.syncByJobParam(years);
    }
}
