package com.example.hellokitty.bff.config;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.controller.crm.BffCrmController;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 显式注册 CRM 控制器，避免组件扫描差异导致路由丢失。
 */
@Configuration(proxyBeanMethods = false)
public class CrmWebConfiguration {

    @Bean
    public BffCrmController bffCrmController(MemberClient memberClient) {
        return new BffCrmController(memberClient);
    }
}
