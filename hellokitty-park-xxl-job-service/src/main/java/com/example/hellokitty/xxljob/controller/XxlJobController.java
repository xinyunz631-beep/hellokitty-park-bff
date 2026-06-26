package com.example.hellokitty.xxljob.controller;

import com.example.hellokitty.xxljob.service.XxlJobService;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.xxljob.holiday.HolidaySyncResult;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * XXL-JOB 服务对 BFF 暴露的内部接口。
 */
@Tag(name = "XXL-JOB 调度接口", description = "调度服务状态、节假日同步、深大库存同步和自动退款任务")
@RestController
@RequestMapping("/api/xxl-job")
public class XxlJobController {

    private static final Logger log = LoggerFactory.getLogger(XxlJobController.class);

    private final XxlJobService xxlJobService;

    public XxlJobController(XxlJobService xxlJobService) {
        this.xxlJobService = xxlJobService;
    }

    @GetMapping("/status")
    @Operation(summary = "查询调度服务状态")
    public ApiResponse<ModuleStatus> status() {
        log.info("xxl-job.http.status");
        return ApiResponse.ok(xxlJobService.status());
    }

    /**
     * 手动触发节假日同步。
     *
     * <p>years 为空时同步当前年和下一年；也支持 2026、2026,2027、2026-2028。</p>
     */
    @PostMapping("/holiday/sync")
    @Operation(summary = "手动同步节假日", description = "同步指定年份节假日到 promotion_holiday_calendar，并刷新 Redis 缓存。")
    public ApiResponse<HolidaySyncResult> syncHoliday(@RequestParam(required = false) String years) {
        log.info("xxl-job.holiday.sync years={}", years);
        return ApiResponse.ok(xxlJobService.syncHoliday(years));
    }

    /**
     * 手动触发深大商城/酒店库存同步。
     *
     * <p>methodName 为空时使用配置 shenda.inventory-sync.mall-method-name/hotel-method-name。
     * 也支持 mall=getStorageCountInfo,storage=001041,hotel=disabled。</p>
     */
    @PostMapping("/shenda/mall-inventory/sync")
    @Operation(summary = "手动同步深大商城/酒店库存", description = "从深大真实 METHOD 拉取商城商品库存，旧 MALL_GOODS_STOCK_QUERY 会兼容映射为 getStorageCountInfo；酒店房态默认禁用。")
    public ApiResponse<ShendaMallInventorySyncResult> syncShendaMallInventory(
            @RequestParam(required = false) String methodName
    ) {
        log.info("xxl-job.shenda.inventory.sync methodName={}", methodName);
        return ApiResponse.ok(xxlJobService.syncShendaMallInventory(methodName));
    }

    /**
     * 手动触发未核销票务自动退款。
     */
    @PostMapping("/orders/tickets/no-show-refunds")
    @Operation(summary = "手动退款未核销票务", description = "默认处理上一自然日未核销门票和快速通；支持指定 targetDate 补跑。")
    public ApiResponse<OrderAutoRefundResult> autoRefundNoShowTickets(
            @RequestParam(required = false) LocalDate targetDate,
            @RequestParam(required = false) Integer limit
    ) {
        log.info("xxl-job.order.ticket.no-show-refunds targetDate={} limit={}", targetDate, limit);
        return ApiResponse.ok(xxlJobService.autoRefundNoShowTickets(targetDate, limit));
    }
}
