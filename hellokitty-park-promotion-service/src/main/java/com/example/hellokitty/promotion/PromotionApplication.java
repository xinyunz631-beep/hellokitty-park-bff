package com.example.hellokitty.promotion;

import com.example.hellokitty.promotion.runtime.storage.PromotionRuntimeFileStorageProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 营销促销服务独立启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@MapperScan("com.example.hellokitty.promotion.mapper")
@EnableConfigurationProperties(PromotionRuntimeFileStorageProperties.class)
public class PromotionApplication {

    public static void main(String[] args) {
        SpringApplication.run(PromotionApplication.class, args);
    }
}
