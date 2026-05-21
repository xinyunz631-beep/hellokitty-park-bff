package com.example.hellokitty.member.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

/**
 * 会员业务入口，由 BFF 通过 Bean 直接注入调用。
 */
@Service
public class MemberService {

    /**
     * 返回用于聚合检查的轻量模块状态。
     */
    @RateLimited(resource = "member-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-member-service", "UP");
    }
}
