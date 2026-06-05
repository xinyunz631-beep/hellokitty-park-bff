package com.example.hellokitty.thirdparty;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 三方外部系统对接服务启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
public class ThirdPartyApplication {

    public static void main(String[] args) {
        SpringApplication.run(ThirdPartyApplication.class, args);
    }
}
