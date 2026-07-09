package com.example.hellokitty.bff;

import com.example.hellokitty.bff.storage.BffFileStorageProperties;
import com.example.hellokitty.bff.verifier.VerifierAppConfigProperties;
import com.example.hellokitty.bff.verifier.VerifierAuthProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 整个后端唯一的可启动应用入口。
 *
 * <p>BFF 不连接业务数据库，只通过 Feign + Nacos 服务发现调用内部服务，
 * 同时保留 Redis、RabbitMQ、Swagger、链路日志等网关聚合能力。</p>
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@EnableFeignClients(basePackages = "com.example.hellokitty")
@EnableConfigurationProperties({
        BffFileStorageProperties.class,
        VerifierAppConfigProperties.class,
        VerifierAuthProperties.class
})
public class BffApplication {

    public static void main(String[] args) {
        SpringApplication.run(BffApplication.class, args);
    }
}
