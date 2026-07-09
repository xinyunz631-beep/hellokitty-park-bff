package com.example.hellokitty.xxljob.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.xxljob.holiday.HolidaySyncResult;
import com.example.hellokitty.xxljob.holiday.HolidaySyncService;
import com.example.hellokitty.xxljob.order.OrderAutoTicketRefundClient;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncResult;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * 提供给 BFF 调用的调度任务服务门面。
 */
@Service
public class XxlJobService {

    private final HolidaySyncService holidaySyncService;

    private final ShendaMallInventorySyncService shendaMallInventorySyncService;

    private final OrderAutoTicketRefundClient orderAutoTicketRefundClient;

    public XxlJobService(
            HolidaySyncService holidaySyncService,
            ShendaMallInventorySyncService shendaMallInventorySyncService,
            OrderAutoTicketRefundClient orderAutoTicketRefundClient
    ) {
        this.holidaySyncService = holidaySyncService;
        this.shendaMallInventorySyncService = shendaMallInventorySyncService;
        this.orderAutoTicketRefundClient = orderAutoTicketRefundClient;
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

    /**
     * 手动触发深大商城/酒店库存同步，用于控制台或 BFF 运维入口。
     */
    public ShendaMallInventorySyncResult syncShendaMallInventory(String methodName) {
        return shendaMallInventorySyncService.syncByJobParam(methodName);
    }

    /**
     * 手动触发未核销票务自动退款，用于调度任务验收和补跑。
     */
    public OrderAutoRefundResult autoRefundNoShowTickets(LocalDate targetDate, Integer limit) {
        return orderAutoTicketRefundClient.refundNoShowTickets(targetDate, limit);
    }
}
