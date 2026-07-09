package com.example.hellokitty.bff.controller.job;

import com.example.hellokitty.bff.client.XxlJobClient;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * BFF 调度任务接口，只做安全校验后的内部转发。
 */
@Tag(name = "BFF 调度任务接口", description = "小程序或控制台经 BFF 触发后台调度能力")
@RestController
@RequestMapping("/api/bff/xxl-job")
public class BffXxlJobController {

    private static final Logger log = LoggerFactory.getLogger(BffXxlJobController.class);

    private final XxlJobClient xxlJobClient;

    public BffXxlJobController(XxlJobClient xxlJobClient) {
        this.xxlJobClient = xxlJobClient;
    }

    /**
     * 手动触发节假日同步。
     */
    @PostMapping("/holiday/sync")
    @Operation(summary = "手动同步节假日", description = "BFF 校验 JWT 和请求签名后，转发到 xxl-job 服务同步节假日并刷新 Redis。")
    public ApiResponse<Map<String, Object>> syncHoliday(@RequestParam(required = false) String years) {
        log.info("bff.xxl-job.holiday.sync years={}", years);
        return xxlJobClient.syncHoliday(years);
    }
}
