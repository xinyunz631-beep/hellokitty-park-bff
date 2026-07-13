package com.example.hellokitty.thirdparty;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 三方外部系统对接服务启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@EnableFeignClients(basePackages = "com.example.hellokitty.thirdparty.client")
@EnableScheduling
public class ThirdPartyApplication {

    public static void main(String[] args) {
        SpringApplication.run(ThirdPartyApplication.class, args);
    }
}
