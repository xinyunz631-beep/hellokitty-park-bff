package com.example.hellokitty.thirdparty.config;

import com.example.hellokitty.thirdparty.config.alert.FeishuAlertProperties;
import com.example.hellokitty.thirdparty.config.pos.PosMobileApiProperties;
import com.example.hellokitty.thirdparty.config.chuanglan.ChuanglanSmsProperties;
import com.example.hellokitty.thirdparty.config.shenda.ShendaMobileApiProperties;
import com.example.hellokitty.thirdparty.config.zhiyoubao.ZhiyoubaoApiProperties;
import com.example.hellokitty.thirdparty.config.wechat.WechatMiniProgramProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 三方外部系统 API 配置入口。
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({
        ChuanglanSmsProperties.class,
        FeishuAlertProperties.class,
        PosMobileApiProperties.class,
        ShendaMobileApiProperties.class,
        ZhiyoubaoApiProperties.class,
        WechatMiniProgramProperties.class
})
public class ThirdPartyApiConfiguration {
}
