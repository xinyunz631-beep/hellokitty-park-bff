package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 内部服务状态接口的统一客户端契约。
 */
public interface ModuleStatusClient {

    /**
     * 查询内部服务状态。
     */
    @GetMapping("/status")
    ApiResponse<ModuleStatus> status();
}
