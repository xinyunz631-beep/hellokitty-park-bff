package com.example.hellokitty.thirdparty.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.client.wechat.WechatMiniProgramSubscribeMessageClient;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessagePreflightRequest;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessagePreflightResponse;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessageRequest;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 面向内部业务服务的微信小程序订阅消息适配接口。
 */
@Tag(name = "微信小程序订阅消息", description = "校验模板配置并按模板 allowlist 发送订阅消息")
@RestController
@RequestMapping("/api/thirdparty/miniprogram/subscribe-messages")
public class WechatSubscribeMessageController {

    private static final Logger log = LoggerFactory.getLogger(WechatSubscribeMessageController.class);

    private final WechatMiniProgramSubscribeMessageClient client;

    public WechatSubscribeMessageController(WechatMiniProgramSubscribeMessageClient client) {
        this.client = client;
    }

    /**
     * 在会员券发放前校验小程序凭证、订阅模板 allowlist、消息字段和 stable_token；不调用微信消息发送接口。
     */
    @PostMapping("/{templateKey}/preflight")
    @Operation(
            summary = "预检微信订阅消息配置",
            description = "校验 Nacos 中的小程序 App 凭证、模板编号和 data 字段 allowlist，并确认可获取 access_token；不发送订阅消息。"
    )
    public ApiResponse<WechatSubscribeMessagePreflightResponse> preflight(
            @PathVariable("templateKey") String templateKey,
            @Valid @RequestBody WechatSubscribeMessagePreflightRequest request
    ) {
        List<String> dataFields = request.data() == null ? List.of() : request.data().keySet().stream().sorted().toList();
        log.info("thirdparty.wechat.subscribe-message.preflight.start templateKey={} appId={} dataFields={}",
                templateKey, request.appId(), dataFields);
        try {
            WechatSubscribeMessagePreflightResponse response = client.preflight(templateKey, request);
            log.info("thirdparty.wechat.subscribe-message.preflight.success templateKey={} appId={}",
                    templateKey, request.appId());
            return ApiResponse.ok(response);
        } catch (BizException exception) {
            log.warn("thirdparty.wechat.subscribe-message.preflight.failed templateKey={} appId={} code={}",
                    templateKey, request.appId(), exception.code());
            throw exception;
        } catch (RuntimeException exception) {
            log.error("thirdparty.wechat.subscribe-message.preflight.failed templateKey={} appId={} errorType={}",
                    templateKey, request.appId(), exception.getClass().getSimpleName());
            throw exception;
        }
    }

    /**
     * 使用已配置的模板和动态字段向一个已授权用户发送订阅消息；重复请求通过幂等键回放回执。
     */
    @PostMapping("/{templateKey}/send")
    @Operation(
            summary = "发送微信小程序订阅消息",
            description = "按 Nacos allowlist 模板向 OpenID 发送订阅消息；要求请求幂等键，发送结果不确定时拒绝自动重发。"
    )
    public ApiResponse<WechatSubscribeMessageResponse> send(
            @PathVariable("templateKey") String templateKey,
            @Valid @RequestBody WechatSubscribeMessageRequest request
    ) {
        List<String> dataFields = request.data() == null ? List.of() : request.data().keySet().stream().sorted().toList();
        log.info("thirdparty.wechat.subscribe-message.send.start templateKey={} appId={} dataFields={}",
                templateKey, request.appId(), dataFields);
        try {
            WechatSubscribeMessageResponse response = client.send(templateKey, request);
            log.info("thirdparty.wechat.subscribe-message.send.success templateKey={} appId={} replayed={} msgIdPresent={}",
                    templateKey, request.appId(), response.replayed(), response.msgid() != null);
            return ApiResponse.ok(response);
        } catch (BizException exception) {
            log.warn("thirdparty.wechat.subscribe-message.send.failed templateKey={} appId={} code={}",
                    templateKey, request.appId(), exception.code());
            throw exception;
        } catch (RuntimeException exception) {
            log.error("thirdparty.wechat.subscribe-message.send.failed templateKey={} appId={} errorType={}",
                    templateKey, request.appId(), exception.getClass().getSimpleName());
            throw exception;
        }
    }
}
