package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * XXL-JOB 服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-xxl-job-service", path = "/api/xxl-job")
public interface XxlJobClient extends ModuleStatusClient {

    /**
     * 手动触发节假日同步。
     */
    @PostMapping("/holiday/sync")
    ApiResponse<Map<String, Object>> syncHoliday(@RequestParam(name = "years", required = false) String years);
}
