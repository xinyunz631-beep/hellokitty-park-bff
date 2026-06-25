package com.example.hellokitty.order;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 订单服务独立启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@EnableFeignClients(basePackages = "com.example.hellokitty")
@MapperScan("com.example.hellokitty.order.mapper")
public class OrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
