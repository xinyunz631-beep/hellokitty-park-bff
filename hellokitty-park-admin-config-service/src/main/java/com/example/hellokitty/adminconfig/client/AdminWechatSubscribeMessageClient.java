package com.example.hellokitty.adminconfig.client;

import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessagePreflightRequest;
import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessageSendRequest;
import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessageSendResult;
import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 管理配置服务调用第三方服务的微信小程序订阅消息适配器。
 */
@FeignClient(name = "hellokitty-park-thirdparty-service", path = "/api/thirdparty/miniprogram/subscribe-messages")
public interface AdminWechatSubscribeMessageClient {

    /**
     * 在发券前校验第三方服务中的 AppID、模板 allowlist 和必填消息字段，不触发微信发送。
     */
    @PostMapping("/{templateKey}/preflight")
    ApiResponse<Map<String, Object>> preflight(
            @PathVariable("templateKey") String templateKey,
            @RequestBody WechatSubscribeMessagePreflightRequest request
    );

    /**
     * 向 CRM 当前会员身份发送订阅消息；第三方服务按幂等键重放或拒绝不确定的重复发送。
     */
    @PostMapping("/{templateKey}/send")
    ApiResponse<WechatSubscribeMessageSendResult> send(
            @PathVariable("templateKey") String templateKey,
            @RequestBody WechatSubscribeMessageSendRequest request
    );
}
