package com.example.hellokitty.bff.client;

import org.springframework.cloud.openfeign.FeignClient;

/**
 * 会员服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-member-service", path = "/api/member")
public interface MemberClient extends ModuleStatusClient {
}
