package com.example.hellokitty.pay;

import com.example.hellokitty.pay.config.PayProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 支付服务独立启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@EnableConfigurationProperties(PayProperties.class)
@MapperScan("com.example.hellokitty.pay.mapper")
public class PayApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayApplication.class, args);
    }
}
