package com.example.hellokitty.bff.config;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.mall.BffMallFavoriteService;
import com.example.hellokitty.bff.miniprogram.MiniProgramIdentityClient;
import com.example.hellokitty.bff.controller.crm.BffCrmController;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * 显式注册 CRM 控制器，避免组件扫描差异导致路由丢失。
 */
@Configuration(proxyBeanMethods = false)
public class CrmWebConfiguration {

    @Bean
    public BffCrmController bffCrmController(
            MemberClient memberClient,
            BffMallFavoriteService bffMallFavoriteService,
            MiniProgramIdentityClient miniProgramIdentityClient,
            ObjectMapper objectMapper
    ) {
        return new BffCrmController(
                memberClient,
                bffMallFavoriteService,
                miniProgramIdentityClient,
                objectMapper
        );
    }
}
