package com.example.hellokitty.adminconfig;

import com.example.hellokitty.adminconfig.client.kimi.KimiApiProperties;
import com.example.hellokitty.adminconfig.storage.AdminFileStorageProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 后台配置服务的独立启动入口。
 *
 * <p>该服务单独打包、单独部署，对外暴露后台配置 HTTP 接口，
 * 不再作为 BFF 的本地 jar 依赖被注入。</p>
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@EnableFeignClients(basePackages = "com.example.hellokitty.adminconfig.client")
@MapperScan("com.example.hellokitty.adminconfig.mapper")
@EnableScheduling
@EnableConfigurationProperties({AdminFileStorageProperties.class, KimiApiProperties.class})
public class AdminConfigApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminConfigApplication.class, args);
    }
}
